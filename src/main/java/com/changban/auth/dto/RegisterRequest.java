package com.changban.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 公开注册可选择「长辈」或「子女」；服务端校验为 ROLE_ELDER / ROLE_FAMILY 之一。
 */
public class RegisterRequest {

    @NotBlank(message = "用户名不能为空")
    @Size(min = 3, max = 20, message = "用户名长度应为 3～20 位")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 20, message = "密码长度应为 6～20 位")
    private String password;

    @NotBlank(message = "姓名不能为空")
    @Size(max = 20, message = "姓名过长")
    private String name;

    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^\\d{11}$", message = "手机号必须为 11 位数字")
    private String phone;

    @Size(max = 254, message = "邮箱地址过长")
    private String email;

    @Size(max = 8, message = "验证码格式有误")
    private String emailCode;

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getEmailCode() { return emailCode; }
    public void setEmailCode(String emailCode) { this.emailCode = emailCode; }

    /** 兼容旧客户端，可选；未填写时不推断性别。 */
    @Pattern(regexp = "MALE|FEMALE", message = "性别字段无效")
    private String gender;

    /** ROLE_ELDER 或 ROLE_FAMILY，缺省按长辈处理 */
    private String role;

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }
}
