package com.changban.family.controller;

import com.changban.common.exception.GlobalExceptionHandler;
import com.changban.common.security.CustomUserDetailsService;
import com.changban.common.security.JwtUtil;
import com.changban.common.service.AccessControlService;
import com.changban.common.util.SecurityUtil;
import com.changban.family.entity.FamilyBind;
import com.changban.family.repository.FamilyBindRepository;
import com.changban.family.service.FamilyBindService;
import com.changban.user.entity.User;
import com.changban.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = FamilyBindController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, AccessControlService.class, FamilyBindService.class})
class FamilyBindControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FamilyBindRepository familyBindRepository;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private SecurityUtil securityUtil;

    @MockitoBean
    private JwtUtil jwtUtil;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @MockitoBean
    private PlatformTransactionManager transactionManager;

    @BeforeEach
    void setUpTransactionManager() {
        when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    }

    @Test
    void familyCanRequestBindingWithElder() throws Exception {
        asUser(10L, "ROLE_FAMILY");
        when(userRepository.findByPhone("13800000020")).thenReturn(Optional.of(user(20L, "ROLE_ELDER")));
        when(familyBindRepository.findByFamilyIdAndElderIdAndStatusIn(eq(10L), eq(20L), any()))
                .thenReturn(List.of());

        mockMvc.perform(post("/api/family/bind/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"elderPhone\":\"13800000020\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("绑定请求已发送"));

        verify(familyBindRepository).save(org.mockito.ArgumentMatchers.argThat(bind ->
                bind.getFamilyId().equals(10L)
                        && bind.getElderId().equals(20L)
                        && "PENDING".equals(bind.getStatus())
                        && "ROLE_FAMILY".equals(bind.getInitiatorRole())));
    }

    @Test
    void elderCannotCallFamilyInitiatedEndpoint() throws Exception {
        asUser(20L, "ROLE_ELDER");

        mockMvc.perform(post("/api/family/bind/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"elderPhone\":\"13800000020\"}"))
                .andExpect(status().isForbidden());

        verify(userRepository, never()).findByPhone(any());
    }

    @Test
    void unauthenticatedCallerGets401ForBindingRequest() throws Exception {
        when(securityUtil.getCurrentUserId()).thenReturn(null);
        when(securityUtil.getCurrentUserRole()).thenReturn(null);

        mockMvc.perform(post("/api/family/bind/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"elderPhone\":\"13800000020\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void elderCanRequestBindingWithFamily() throws Exception {
        asUser(20L, "ROLE_ELDER");
        when(userRepository.findByPhone("13800000010")).thenReturn(Optional.of(user(10L, "ROLE_FAMILY")));
        when(familyBindRepository.findByFamilyIdAndElderIdAndStatusIn(eq(10L), eq(20L), any()))
                .thenReturn(List.of());

        mockMvc.perform(post("/api/family/bind/request-by-elder")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"familyPhone\":\"13800000010\"}"))
                .andExpect(status().isOk());

        verify(familyBindRepository).save(org.mockito.ArgumentMatchers.argThat(bind ->
                "ROLE_ELDER".equals(bind.getInitiatorRole())));
    }

    @Test
    void familyCannotCallElderInitiatedEndpoint() throws Exception {
        asUser(10L, "ROLE_FAMILY");

        mockMvc.perform(post("/api/family/bind/request-by-elder")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"familyPhone\":\"13800000010\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void initiatorCannotAcceptOwnBindingRequest() throws Exception {
        asUser(10L, "ROLE_FAMILY");
        when(familyBindRepository.findById(1L)).thenReturn(Optional.of(pending(1L, 10L, 20L, "ROLE_FAMILY")));

        mockMvc.perform(handle(1L, "accept"))
                .andExpect(status().isForbidden());

        verify(familyBindRepository, never()).save(any(FamilyBind.class));
    }

    @Test
    void recipientCanAcceptBindingRequest() throws Exception {
        asUser(20L, "ROLE_ELDER");
        FamilyBind bind = pending(1L, 10L, 20L, "ROLE_FAMILY");
        when(familyBindRepository.findById(1L)).thenReturn(Optional.of(bind));

        mockMvc.perform(handle(1L, "accept"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("处理成功"));

        verify(familyBindRepository).save(bind);
        org.junit.jupiter.api.Assertions.assertEquals("BOUND", bind.getStatus());
    }

    @Test
    void missingBindingRequestReturns404() throws Exception {
        asUser(20L, "ROLE_ELDER");
        when(familyBindRepository.findById(404L)).thenReturn(Optional.empty());

        mockMvc.perform(handle(404L, "accept"))
                .andExpect(status().isNotFound());
    }

    @Test
    void unrelatedUserCannotAcceptBindingRequest() throws Exception {
        asUser(30L, "ROLE_ELDER");
        when(familyBindRepository.findById(1L)).thenReturn(Optional.of(pending(1L, 10L, 20L, "ROLE_FAMILY")));

        mockMvc.perform(handle(1L, "accept"))
                .andExpect(status().isForbidden());
    }

    @Test
    void unrelatedUserCannotRejectBindingRequest() throws Exception {
        asUser(99L, "ROLE_FAMILY");
        when(familyBindRepository.findById(1L)).thenReturn(Optional.of(pending(1L, 10L, 20L, "ROLE_FAMILY")));

        mockMvc.perform(handle(1L, "reject"))
                .andExpect(status().isForbidden());
    }

    @Test
    void boundPairCannotCreateDuplicateBinding() throws Exception {
        asUser(10L, "ROLE_FAMILY");
        when(userRepository.findByPhone("13800000020")).thenReturn(Optional.of(user(20L, "ROLE_ELDER")));
        FamilyBind bound = pending(1L, 10L, 20L, "ROLE_FAMILY");
        bound.setStatus("BOUND");
        when(familyBindRepository.findByFamilyIdAndElderIdAndStatusIn(eq(10L), eq(20L), any()))
                .thenReturn(List.of(bound));

        mockMvc.perform(post("/api/family/bind/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"elderPhone\":\"13800000020\"}"))
                .andExpect(status().isBadRequest());

        verify(familyBindRepository, never()).save(any(FamilyBind.class));
    }

    private void asUser(Long id, String role) {
        when(securityUtil.getCurrentUserId()).thenReturn(id);
        when(securityUtil.getCurrentUserRole()).thenReturn(role);
    }

    private User user(Long id, String role) {
        User user = new User();
        user.setId(id);
        user.setRole(role);
        return user;
    }

    private FamilyBind pending(Long id, Long familyId, Long elderId, String initiatorRole) {
        FamilyBind bind = new FamilyBind();
        bind.setId(id);
        bind.setFamilyId(familyId);
        bind.setElderId(elderId);
        bind.setInitiatorRole(initiatorRole);
        bind.setStatus("PENDING");
        return bind;
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder handle(Long id, String action) {
        return post("/api/family/bind/handle/{id}", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\":\"" + action + "\"}");
    }
}
