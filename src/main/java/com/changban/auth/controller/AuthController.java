package com.changban.auth.controller;

import com.changban.auth.dto.RegisterRequest;
import com.changban.auth.service.RecoveryService;
import com.changban.common.exception.BadRequestException;
import com.changban.common.security.CustomUserDetailsService.AccountDetails;
import com.changban.common.security.JwtUtil;
import com.changban.user.entity.User;
import com.changban.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.transaction.annotation.Transactional;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private RecoveryService recovery;

    @PostMapping("/login")
    public Map<String, String> login(@RequestBody Map<String, String> request) {
        String username = request.get("username");
        String password = request.get("password");
        if (username != null) {
            username = username.trim();
        }
        if (username == null || username.isEmpty() || password == null || password.isEmpty()) {
            throw new BadRequestException("请输入用户名和密码");
        }
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, password)
            );
            UserDetails userDetails = (UserDetails) authentication.getPrincipal();
            String canonicalName = userDetails.getUsername();
            User user = userRepository.findByUsername(canonicalName)
                    .orElseThrow(() -> new IllegalStateException("用户数据不一致，请重启后端或联系管理员"));
            String role = userDetails.getAuthorities().iterator().next().getAuthority();
            long version = userDetails instanceof AccountDetails details ? details.version() : 0;
            String token = jwtUtil.generateToken(user.getId(), canonicalName, role, version);
            Map<String, String> response = new HashMap<>();
            response.put("token", token);
            response.put("role", role);
            response.put("name", user.getName());
            response.put("id", user.getId().toString());
            return response;
        } catch (AuthenticationException e) {
            throw new BadRequestException("用户名或密码错误");
        } catch (Exception e) {
            log.error("登录失败（非密码错误）", e);
            throw new IllegalStateException("登录失败", e);
        }
    }

    /**
     * 公开注册：长辈或子女，服务端白名单校验角色，不允许其他权限。
     */
    @PostMapping("/register")
    @Transactional
    public Map<String, String> register(@Valid @RequestBody RegisterRequest req, HttpServletRequest request) {
        String regUser = req.getUsername() != null ? req.getUsername().trim() : "";
        if (regUser.length() < 3) {
            throw new BadRequestException("用户名长度应为 3～20 位");
        }
        if (userRepository.findByUsername(regUser).isPresent()) {
            throw new BadRequestException("用户名已存在");
        }
        if (userRepository.findByPhone(req.getPhone()).isPresent()) {
            throw new BadRequestException("手机号已注册，请直接登录");
        }
        String role = req.getRole();
        if (role == null || role.isBlank()) {
            role = "ROLE_ELDER";
        }
        if (!"ROLE_ELDER".equals(role) && !"ROLE_FAMILY".equals(role)) {
            throw new BadRequestException("账号类型无效");
        }
        User user = new User();
        if (req.getEmail() != null || req.getEmailCode() != null) {
            user.setRecoveryEmail(recovery.register(req.getEmail(), req.getEmailCode(), request.getRemoteAddr()));
        }
        user.setUsername(regUser);
        user.setPassword(passwordEncoder.encode(req.getPassword()));
        user.setName(req.getName().trim());
        user.setPhone(req.getPhone());
        user.setGender(req.getGender());
        user.setRole(role);
        userRepository.save(user);
        Map<String, String> response = new HashMap<>();
        response.put("message", "注册成功");
        return response;
    }
}
