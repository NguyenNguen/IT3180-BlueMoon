package com.bluemoon.dto.residency;

import com.bluemoon.exception.BadRequestException;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ResidentDetailsUpdateRequest(
        @Pattern(regexp = "(?sU).*\\S.*") @Size(max = 100) String fullName,
        @PastOrPresent LocalDate dateOfBirth,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) @Size(max = 20) String cccd,
        @Pattern(regexp = "NAM|NU|KHAC|") String gender,
        @Size(max = 20) String phone,
        @Size(max = 50) String relationshipToOwner
) {
    @JsonAnySetter
    public void rejectUnknownField(String field, Object value) {
        throw new BadRequestException("Chỉ được gửi các trường thông tin cá nhân khi sửa hồ sơ.");
    }

    @Override
    public String toString() {
        return "ResidentDetailsUpdateRequest";
    }
}
