package ru.itmo.soa.adapter.dto;

import java.math.BigDecimal;

public record IndexResultDto(
        Long orgId,
        BigDecimal coeff,
        long updatedCount
) {
}
