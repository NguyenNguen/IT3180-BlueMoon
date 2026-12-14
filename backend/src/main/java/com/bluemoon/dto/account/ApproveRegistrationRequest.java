package com.bluemoon.dto.account;

import jakarta.validation.constraints.NotNull;

public record ApproveRegistrationRequest(@NotNull AccountRole role) {
}
