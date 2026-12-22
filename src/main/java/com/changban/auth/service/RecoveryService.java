package com.changban.auth.service;

import com.changban.auth.entity.AccountRecovery;
import com.changban.auth.repository.AccountRecoveryRepository;
import com.changban.common.exception.BadRequestException;
import com.changban.notification.service.InboxService;
import com.changban.realtime.service.FamilyEventStream;
import com.changban.user.entity.User;
import com.changban.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

@Service
@Transactional
public class RecoveryService {
    private static final String BACKUP = "BACKUP", BIND = "BIND", REGISTER = "REGISTER",
            EMAIL = "EMAIL", RESET = "RESET";
    private static final String ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final Pattern ADDRESS = Pattern.compile(
            "[a-z0-9_+-]+(?:[.][a-z0-9_+-]+)*@[a-z0-9-]+(?:[.][a-z0-9-]+)+");
    private static final SecureRandom RANDOM = new SecureRandom();
    private final UserRepository users;
    private final AccountRecoveryRepository credentials;
    private final RecoveryLimits limits;
    private final PasswordEncoder passwords;
    private final ApplicationEventPublisher events;
    private final InboxService inbox;
    private final FamilyEventStream stream;
    private final RecoveryMail mail;
    private final SecretKeySpec key;

    public RecoveryService(UserRepository users, AccountRecoveryRepository credentials,
                           RecoveryLimits limits, PasswordEncoder passwords, ApplicationEventPublisher events,
                           InboxService inbox, FamilyEventStream stream, RecoveryMail mail,
                           @Value("${jwt.secret}") String secret) {
        this.users = users;
        this.credentials = credentials;
        this.limits = limits;
        this.passwords = passwords;
        this.events = events;
        this.inbox = inbox;
        this.stream = stream;
        this.mail = mail;
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    public record Settings(String email, LocalDateTime backupExpiresAt, boolean mailAvailable) {}
    public record Verified(String username, String ticket) {}
    public record Backup(String code, LocalDateTime expiresAt) {}
    private record ResetDone(Long userId) {}

    @Transactional(readOnly = true)
    public Settings settings(Long id) {
        User user = users.findById(id).orElseThrow(this::invalid);
        LocalDateTime expiry = credentials.findById(slot(BACKUP, id))
                .map(AccountRecovery::getExpiresAt).filter(t -> t.isAfter(LocalDateTime.now())).orElse(null);
        String email = user.getRecoveryEmail();
        return new Settings(email == null ? null : email.charAt(0) + "***" + email.substring(email.indexOf('@')),
                expiry, mail.available());
    }

    private User authenticate(Long id, String password) {
        limits.check("confirm:" + id, 12, 600);
        User user = users.findForUpdateById(id).orElseThrow(this::invalid);
        if (password == null || password.length() > 128 || !passwords.matches(password, user.getPassword())) {
            throw new BadRequestException("当前密码不正确，请重试。");
        }
        return user;
    }

    public Backup createBackup(Long id, String password) {
        authenticate(id, password);
        // 28 independent base32 characters, with grouping for printing or writing down.
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < 28; i++) {
            code.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        LocalDateTime expiry = LocalDateTime.now().plusDays(365);
        credentials.save(new AccountRecovery(slot(BACKUP, id), id, BACKUP, digest(BACKUP + code), expiry));
        inbox.security(id, "你生成了新的备用恢复码，原备用码已失效。");
        return new Backup(code.toString().replaceAll("(.{4})(?!$)", "$1-"), expiry);
    }

    public void sendPublic(String ip, String raw, boolean signup) {
        String address = prepareSend(ip, raw, signup ? REGISTER : EMAIL);
        String purpose = signup ? REGISTER : EMAIL;
        var owner = users.findByRecoveryEmail(address);
        // Identical response and database write for unknown addresses. SMTP happens only after commit.
        issueCode(purpose, slot(purpose, address), address, owner.map(User::getId).orElse(null),
                signup ? owner.isEmpty() : owner.isPresent());
    }

    public void sendBind(Long id, String password, String raw, String ip) {
        authenticate(id, password);
        String address = prepareSend(ip, raw, BIND);
        issueCode(BIND, slot(BIND, id), address, id, users.findByRecoveryEmail(address).isEmpty());
    }

    private String prepareSend(String ip, String raw, String purpose) {
        if (!mail.available()) throw new BadRequestException("本站未启用邮件服务，请使用备用恢复码。");
        String address = address(raw);
        limits.check("send-ip:" + ip, 15, 600);
        limits.check("send:" + purpose + digest(address), 1, 60);
        limits.check("volume:" + digest(address), 6, 3600);
        return address;
    }

    private void issueCode(String purpose, String slot, String address, Long id, boolean deliver) {
        String code = String.format(Locale.ROOT, "%08d", RANDOM.nextInt(100_000_000));
        credentials.save(new AccountRecovery(slot, id, purpose, mailProof(slot, address, code),
                LocalDateTime.now().plusMinutes(10)));
        if (deliver) {
            String action = switch (purpose) {
                case REGISTER -> "注册账号";
                case BIND -> "验证新邮箱";
                default -> "找回账号或重置密码";
            };
            events.publishEvent(new RecoveryMail.Letter(address, "常伴 · " + action,
                    "你的验证码是 " + code + "，用于" + action + "，10 分钟内有效。请勿转发给他人。若非本人操作，请忽略此邮件。"));
        }
    }

    public String register(String raw, String code, String ip) {
        String address = address(raw);
        checkCode(REGISTER, slot(REGISTER, address), address, code, null, ip);
        if (users.findByRecoveryEmail(address).isPresent()) throw invalid();
        return address;
    }

    public void bind(Long id, String raw, String code, String password, String ip) {
        String address = address(raw);
        User user = authenticate(id, password);
        checkCode(BIND, slot(BIND, id), address, code, id, ip);
        if (users.findByRecoveryEmail(address).isPresent()) throw invalid();
        String old = user.getRecoveryEmail();
        user.setRecoveryEmail(address);
        // Changing the mailbox also invalidates an outstanding reset ticket or code sent to the old one.
        credentials.deleteById(slot(RESET, id));
        if (old != null) {
            credentials.deleteById(slot(EMAIL, old));
            notifyByEmail(old, "你的常伴账号已更换找回邮箱。若非本人操作，请检查账号安全。");
        }
        inbox.security(id, "你验证了找回邮箱。若非本人操作，请尽快检查账号安全。");
    }

    private void checkCode(String purpose, String key, String address, String code, Long id, String ip) {
        limits.check("verify-ip:" + ip, 40, 600);
        limits.check("verify:" + key, 5, 600);
        if (code == null || !code.matches("[0-9]{8}")) throw invalid();
        consume(key, purpose, id, mailProof(key, address, code));
    }

    public Verified verify(String raw, String code, String backup, String ip) {
        User user;
        if (backup != null && !backup.isBlank()) {
            limits.check("backup-ip:" + ip, 20, 600);
            if (backup.length() > 64) throw invalid();
            String normalized = backup.replace("-", "").replace(" ", "").toUpperCase(Locale.ROOT);
            user = redeem(BACKUP, digest(BACKUP + normalized));
        } else {
            String address = address(raw);
            Long id = users.findByRecoveryEmail(address).map(User::getId).orElse(null);
            user = id == null ? null : users.findForUpdateById(id).orElseThrow(this::invalid);
            checkCode(EMAIL, slot(EMAIL, address), address, code, id, ip);
            if (user == null || !address.equals(user.getRecoveryEmail())) throw invalid();
        }
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String ticket = HexFormat.of().formatHex(bytes);
        credentials.save(new AccountRecovery(slot(RESET, user.getId()), user.getId(), RESET,
                digest(RESET + ticket), LocalDateTime.now().plusMinutes(5)));
        inbox.security(user.getId(), "已使用找回凭证查看用户名。若非本人操作，请尽快检查账号安全。");
        return new Verified(user.getUsername(), ticket);
    }

    public void reset(String ticket, String password, String ip) {
        limits.check("reset-ip:" + ip, 20, 600);
        if (ticket == null || ticket.length() != 64) throw invalid();
        if (password == null || password.isBlank() || password.length() < 6 || password.length() > 20) {
            throw new BadRequestException("新密码需为 6 至 20 个字符，不能全是空格。");
        }
        User user = redeem(RESET, digest(RESET + ticket));
        if (passwords.matches(password, user.getPassword())) {
            throw new BadRequestException("请设置与当前密码不同的新密码。");
        }
        user.setPassword(passwords.encode(password));
        user.setSessionVersion(user.getSessionVersion() + 1);
        credentials.invalidateAll(user.getId());
        inbox.security(user.getId(), "登录密码已重置，原登录和备用恢复码已失效。请重新生成备用码。");
        events.publishEvent(new ResetDone(user.getId()));
        notifyByEmail(user.getRecoveryEmail(), "你的常伴密码已重置，原登录和备用恢复码已失效。若非本人操作，请及时找回账号。");
    }

    private void notifyByEmail(String address, String body) {
        if (address != null && mail.available()) {
            events.publishEvent(new RecoveryMail.Letter(address, "常伴 · 账号安全提醒", body));
        }
    }

    @TransactionalEventListener
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public void revokeSessions(ResetDone event) {
        stream.revoke(event.userId());
    }

    private User redeem(String purpose, String proof) {
        Long id = credentials.owner(proof, purpose).orElseThrow(this::invalid);
        User user = users.findForUpdateById(id).orElseThrow(this::invalid);
        consume(slot(purpose, id), purpose, id, proof);
        return user;
    }

    private void consume(String key, String purpose, Long id, String proof) {
        var entry = credentials.findForUpdateBySlot(key).orElseThrow(this::invalid);
        if (!purpose.equals(entry.getPurpose()) || !Objects.equals(id, entry.getUserId())
                || !entry.getExpiresAt().isAfter(LocalDateTime.now())
                || !MessageDigest.isEqual(entry.getProof().getBytes(StandardCharsets.US_ASCII),
                proof.getBytes(StandardCharsets.US_ASCII))) throw invalid();
        credentials.delete(entry);
    }

    private String address(String value) {
        if (value == null || value.length() > 254) throw new BadRequestException("请填写有效邮箱。");
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if (!ADDRESS.matcher(normalized).matches()) throw new BadRequestException("请填写有效邮箱。");
        return normalized;
    }

    private static String slot(String purpose, Object subject) {
        return digest(purpose + ":" + subject);
    }

    // Short codes need a secret key. High-entropy backup codes must survive a local JWT secret rotation.
    private String mailProof(String slot, String email, String code) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            return HexFormat.of().formatHex(mac.doFinal(
                    ("recovery:" + slot + ":" + email + ":" + code).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String digest(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private BadRequestException invalid() {
        return new BadRequestException("凭证无效、已过期或已使用，请重新验证。");
    }

    @Scheduled(fixedDelay = 3_600_000, initialDelay = 3_600_000)
    public void removeExpired() { credentials.purge(LocalDateTime.now()); }
}
