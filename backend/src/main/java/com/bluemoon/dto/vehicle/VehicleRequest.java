package com.bluemoon.dto.vehicle;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

@Data
public class VehicleRequest {

    @NotNull(message = "ID căn hộ không được để trống")
    private Long apartmentId;

    @NotBlank(message = "Biển số xe không được để trống")
    @Size(max = 20, message = "Biển số tối đa 20 ký tự")
    @Pattern(
            regexp = "^[0-9A-Za-z.\\- ]+$",
            message = "Biển số chỉ gồm chữ, số, dấu chấm, gạch ngang và khoảng trắng"
    )
    private String licensePlate;

    @NotBlank(message = "Loại xe không được để trống")
    private String vehicleType;

    @Size(max = 100, message = "Tên chủ xe tối đa 100 ký tự")
    private String ownerName;

    private LocalDate registeredDate;

    private String status;
}
