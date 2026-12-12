package com.bluemoon.util;

import com.bluemoon.exception.BadRequestException;
import java.math.BigDecimal;

public final class BillingAmounts {

    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999.99");

    private BillingAmounts() {
    }

    public static BigDecimal requireStorable(BigDecimal amount) {
        if (amount.signum() < 0 || amount.compareTo(MAX_AMOUNT) > 0) {
            throw new BadRequestException("Số tiền nằm ngoài giới hạn lưu trữ của khoản thu.");
        }
        return amount;
    }
}
