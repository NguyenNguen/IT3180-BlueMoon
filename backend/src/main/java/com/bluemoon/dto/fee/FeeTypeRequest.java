package com.bluemoon.dto.fee;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class FeeTypeRequest {

    @NotBlank(message = "Tên loại phí không được để trống")
    @Size(max = 150, message = "Tên loại phí tối đa 150 ký tự")
    private String name;

    @NotBlank(message = "Nhóm phí không được để trống")
    private String category;

    @Pattern(regexp = "XE_MAY|O_TO", message = "Loại xe tính phí phải là XE_MAY hoặc O_TO")
    private String parkingVehicleType;

    @NotNull(message = "Đơn giá không được để trống")
    @DecimalMin(value = "0.0", message = "Đơn giá không được âm")
    @Digits(integer = 10, fraction = 2, message = "Đơn giá có tối đa 10 chữ số nguyên và 2 chữ số thập phân")
    private BigDecimal unitPrice;

    @Size(max = 50, message = "Đơn vị tính tối đa 50 ký tự")
    private String unit;

    private String description;

    private Boolean isActive;
}
