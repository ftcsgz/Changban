package com.changban.schedule.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateImportantDateRequest {

    @Size(max = 100, message = "标题过长")
    private String title;

    @Min(1)
    @Max(12)
    private Integer eventMonth;

    @Min(1)
    @Max(31)
    private Integer eventDay;

    private Integer eventYear;

    /** 为 true 时改为「每年重复」（清空年份） */
    private Boolean clearYear;
}
