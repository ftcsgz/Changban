package com.changban.auth.controller;

import com.changban.common.exception.GlobalExceptionHandler;
import com.changban.common.security.CustomUserDetailsService;
import com.changban.common.security.JwtUtil;
import com.changban.user.entity.User;
import com.changban.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private AuthenticationManager authenticationManager;

    @MockitoBean
    private JwtUtil jwtUtil;

    @MockitoBean
    private com.changban.auth.service.RecoveryService recovery;

    /** 满足 JwtAuthenticationFilter 依赖，避免 WebMvcTest 拉起不完整安全链 */
    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @Test
    void loginReturnsTokenWhenCredentialsOk() throws Exception {
        UserDetails principal = org.springframework.security.core.userdetails.User
                .withUsername("zhangsan")
                .password("encoded")
                .roles("ELDER")
                .build();
        Authentication auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(auth);

        User user = new User();
        user.setId(1L);
        user.setUsername("zhangsan");
        user.setName("张三");
        when(userRepository.findByUsername("zhangsan")).thenReturn(Optional.of(user));
        when(jwtUtil.generateToken(1L, "zhangsan", "ROLE_ELDER", 0L)).thenReturn("mock-jwt-token");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"zhangsan\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("mock-jwt-token"))
                .andExpect(jsonPath("$.role").value("ROLE_ELDER"))
                .andExpect(jsonPath("$.name").value("张三"))
                .andExpect(jsonPath("$.id").value("1"));
    }

    @Test
    void loginReturns400WhenAuthFails() throws Exception {
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new org.springframework.security.authentication.BadCredentialsException("bad"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"x\",\"password\":\"y\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("用户名或密码错误"));
    }

    @Test
    void registerCreatesElderUser() throws Exception {
        when(userRepository.findByUsername("newuser")).thenReturn(Optional.empty());
        when(passwordEncoder.encode(eq("secret12"))).thenReturn("hashed-secret");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(100L);
            return u;
        });

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"newuser\",\"password\":\"secret12\",\"name\":\"新用户\","
                                + "\"phone\":\"13900000001\",\"gender\":\"MALE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("注册成功"));

        verify(userRepository).save(any(User.class));
    }

    @Test
    void registerDoesNotInferGenderWhenOmitted() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"newfamily","password":"secret12","name":"家人",
                                 "phone":"13900000003","role":"ROLE_FAMILY"}
                                """))
                .andExpect(status().isOk());

        verify(userRepository).save(argThat(user -> user.getGender() == null && "ROLE_FAMILY".equals(user.getRole())));
    }

    @Test
    void registerRejectsDuplicatePhoneBeforeSaving() throws Exception {
        when(userRepository.findByPhone("13900000004")).thenReturn(Optional.of(new User()));
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"newfamily","password":"secret12","name":"家人","phone":"13900000004"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("手机号已注册，请直接登录"));
    }

    @Test
    void registerReturns400WhenUsernameExists() throws Exception {
        when(userRepository.findByUsername("taken")).thenReturn(Optional.of(new User()));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"taken\",\"password\":\"secret12\",\"name\":\"A\","
                                + "\"phone\":\"13900000002\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("用户名已存在"));
    }

    @Test
    void registerReturns400WhenValidationFails() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ab\",\"password\":\"short\",\"name\":\"\","
                                + "\"phone\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("message")));
    }
}
