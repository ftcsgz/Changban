package com.changban.schedule.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ImportantDateView {
    private Long id;
    private Long userId;
    private String title;
    private Integer eventMonth;
    private Integer eventDay;
    private Integer eventYear;
    /** 是否每年重复 */
    private boolean annual;
    /** 距离下一次还有多少天（0=今天） */
    private int daysUntilNext;
    /** 展示用，如「3月8日」 */
    private String dateLabel;
}
