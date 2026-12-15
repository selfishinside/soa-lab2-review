package ru.itmo.soa.hr.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import ru.itmo.soa.hr.exception.ApiException;

final class SalaryIndexation {

    private SalaryIndexation() {
    }

    static long calculate(
            long salary,
            BigDecimal coefficient
    ) {
        BigDecimal result = BigDecimal.valueOf(salary)
                .multiply(coefficient);

        if (result.compareTo(new BigDecimal("0.5")) < 0
                || result.compareTo(
                new BigDecimal("2147483647.5")
        ) >= 0) {
            throw new ApiException(
                    422,
                    "Indexed salary must be between 1 and 2147483647"
            );
        }

        return result.setScale(0, RoundingMode.HALF_UP)
                .longValueExact();
    }
}