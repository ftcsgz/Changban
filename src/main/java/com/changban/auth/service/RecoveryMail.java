package com.changban.auth.service;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** SMTP is optional. Only the loopback test receiver may use a clear-text connection. */
@Component
public class RecoveryMail {
    private static final Logger LOG = LoggerFactory.getLogger(RecoveryMail.class);
    private final ThreadPoolExecutor sender = new ThreadPoolExecutor(1, 2, 30, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(80), task -> {
                var worker = new Thread(task, "recovery-mail");
                worker.setDaemon(true);
                return worker;
            });
    private final JavaMailSenderImpl smtp = new JavaMailSenderImpl();
    private final String from;

    public RecoveryMail(@Value("${spring.mail.host:}") String host,
                        @Value("${spring.mail.port:587}") int port,
                        @Value("${spring.mail.username:}") String username,
                        @Value("${spring.mail.password:}") String password,
                        @Value("${changban.mail.from:}") String from) {
        this.from = from.isBlank() ? username : from;
        smtp.setHost(host);
        smtp.setPort(port);
        smtp.setDefaultEncoding("UTF-8");
        if (!username.isBlank()) {
            smtp.setUsername(username);
            smtp.setPassword(password);
        }
        var options = smtp.getJavaMailProperties();
        options.setProperty("mail.smtp.auth", String.valueOf(!username.isBlank()));
        options.setProperty("mail.smtp.connectiontimeout", "5000");
        options.setProperty("mail.smtp.timeout", "8000");
        options.setProperty("mail.smtp.writetimeout", "8000");
        if (!Set.of("localhost", "127.0.0.1", "::1").contains(host) || !username.isBlank()) {
            options.setProperty("mail.smtp.ssl.checkserveridentity", "true");
            if (port == 465) {
                options.setProperty("mail.smtp.ssl.enable", "true");
            } else {
                options.setProperty("mail.smtp.starttls.enable", "true");
                options.setProperty("mail.smtp.starttls.required", "true");
            }
        }
    }

    public boolean available() {
        return smtp.getHost() != null && !smtp.getHost().isBlank() && !from.isBlank();
    }

    public record Letter(String recipient, String subject, String body) {
        @Override public String toString() { return "RecoveryMail.Letter[private]"; }
    }

    @TransactionalEventListener
    public void enqueue(Letter letter) {
        try {
            sender.execute(() -> {
                try {
                    var message = new SimpleMailMessage();
                    message.setFrom(from);
                    message.setTo(letter.recipient());
                    message.setSubject(letter.subject());
                    message.setText(letter.body());
                    smtp.send(message);
                } catch (RuntimeException error) {
                    // SMTP exceptions can contain the address, full message or server credentials.
                    LOG.warn("账号邮件发送失败，请核对 SMTP 配置与服务状态。");
                }
            });
        } catch (RejectedExecutionException busy) {
            LOG.warn("账号邮件队列已满，请稍后重新申请。");
        }
    }

    @PreDestroy
    public void close() { sender.shutdownNow(); }
}
