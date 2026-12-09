package com.bluemoon.dto.utility;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class UtilityBillRequest {

    @NotNull(message = "ID căn hộ không được để trống")
    private Long apartmentId;

    @NotBlank(message = "Loại tiện ích không được để trống")
    private String utilityType;

    @NotNull(message = "Tháng thanh toán không được để trống")
    @Min(value = 1, message = "Tháng phải từ 1 đến 12")
    @Max(value = 12, message = "Tháng phải từ 1 đến 12")
    private Integer billingMonth;

    @NotNull(message = "Năm thanh toán không được để trống")
    @Min(value = 2000, message = "Năm không hợp lệ")
    @Max(value = 2100, message = "Năm không hợp lệ")
    private Integer billingYear;

    @NotNull(message = "Số tiền không được để trống")
    @DecimalMin(value = "0.01", message = "Số tiền phải lớn hơn 0")
    @Digits(integer = 10, fraction = 2, message = "Số tiền có tối đa 10 chữ số nguyên và 2 chữ số thập phân")
    private BigDecimal amount;

    private String status;

    private LocalDateTime paymentDate;
}
