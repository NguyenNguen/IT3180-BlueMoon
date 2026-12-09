package com.bluemoon.dto.payment;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class PaymentRequest {

    @NotNull(message = "ID căn hộ không được để trống")
    private Long apartmentId;

    @NotNull(message = "ID đợt thu không được để trống")
    private Long campaignId;

    @NotNull(message = "Số tiền nộp không được để trống")
    @DecimalMin(value = "0.01", message = "Số tiền nộp phải lớn hơn 0")
    @Digits(integer = 10, fraction = 2, message = "Số tiền nộp có tối đa 10 chữ số nguyên và 2 chữ số thập phân")
    private BigDecimal amountPaid;

    @NotBlank(message = "Tên người nộp không được để trống")
    @Size(max = 100, message = "Tên người nộp tối đa 100 ký tự")
    private String payerName;

    private String note;
}
