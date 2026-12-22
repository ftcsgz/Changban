package com.changban.user.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import jakarta.persistence.*;
import jakarta.validation.constraints.Size;  // 用于手机号校验

@Entity
@Data
@Table(name = "user")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String username;

    @Column(nullable = false)
    @JsonIgnore
    private String password;

    private String name;

    @Column(unique = true)
    @Size(min = 11, max = 11, message = "手机号必须为11位")
    private String phone;

    /** 仅在一次性验证码校验通过后写入；家庭接口不可见。 */
    @JsonIgnore
    @Column(name = "recovery_email", unique = true, length = 254)
    private String recoveryEmail;

    @JsonIgnore
    @Column(name = "session_version", nullable = false)
    private long sessionVersion;

    private String role;      // ROLE_ELDER, ROLE_FAMILY

    @Column(name = "avatar_url")
    private String avatarUrl;

    // 新增性别字段
    private String gender;    // "MALE" 或 "FEMALE"

    /** 最近一次主动上报心跳的时间，缺失不代表离线。 */
    @Column(name = "last_activity_at")
    private java.time.LocalDateTime lastActivityAt;
}
