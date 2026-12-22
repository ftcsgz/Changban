package com.changban.message.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class FamilyMessageView {
    private Long id;
    private Long elderId;
    private Long senderUserId;
    private String senderName;
    private String senderRole;
    private String content;
    private LocalDateTime createdAt;
}
