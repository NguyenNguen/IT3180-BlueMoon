package com.bluemoon.service;

import java.nio.charset.StandardCharsets;

final class BcryptPasswordLength {

    private static final int MAX_BYTES = 72;

    private BcryptPasswordLength() {
    }

    static boolean exceedsLimit(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES;
    }
}
