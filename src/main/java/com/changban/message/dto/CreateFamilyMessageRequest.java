package com.changban.message.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateFamilyMessageRequest {

    @NotNull(message = "长辈不能为空")
    private Long elderId;

    @NotBlank(message = "内容不能为空")
    @Size(max = 512, message = "内容过长")
    private String content;
}
