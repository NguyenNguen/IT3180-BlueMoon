package com.bluemoon.dto.fee;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

@Data
public class FeeCampaignRequest {

    @NotNull(message = "Loại phí không được để trống")
    private Long feeTypeId;

    @NotBlank(message = "Tiêu đề đợt thu không được để trống")
    @Size(max = 200, message = "Tiêu đề tối đa 200 ký tự")
    private String title;

    @Min(value = 1, message = "Tháng phải từ 1 đến 12")
    @Max(value = 12, message = "Tháng phải từ 1 đến 12")
    private Integer billingMonth;

    @NotNull(message = "Năm thu không được để trống")
    @Min(value = 2020, message = "Năm không hợp lệ")
    private Integer billingYear;

    @NotNull(message = "Ngày bắt đầu không được để trống")
    private LocalDate startDate;

    private LocalDate dueDate;
}