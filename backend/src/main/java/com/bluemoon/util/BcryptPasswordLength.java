package com.bluemoon.util;

import java.nio.charset.StandardCharsets;

public final class BcryptPasswordLength {

    private static final int MAX_BYTES = 72;

    private BcryptPasswordLength() {
    }

    public static boolean exceedsLimit(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES;
    }
}
