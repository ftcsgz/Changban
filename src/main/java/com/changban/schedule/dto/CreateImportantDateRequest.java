package com.changban.schedule.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateImportantDateRequest {

    @NotNull(message = "用户不能为空")
    private Long userId;

    @NotBlank(message = "标题不能为空")
    @Size(max = 100, message = "标题过长")
    private String title;

    @NotNull
    @Min(1)
    @Max(12)
    private Integer eventMonth;

    @NotNull
    @Min(1)
    @Max(31)
    private Integer eventDay;

    /** 可选；不传或空表示每年重复 */
    private Integer eventYear;
}
