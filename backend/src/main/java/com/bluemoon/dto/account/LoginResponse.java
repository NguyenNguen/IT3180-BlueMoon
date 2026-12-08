package com.bluemoon.dto.account;

public record LoginResponse(String token) {
    @Override
    public String toString() {
        return "LoginResponse";
    }
}
