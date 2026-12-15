package ru.itmo.soa.workers.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;

public record CoordinatesDto(
        @NotNull
        @Max(225)
        Integer x,

        @NotNull
        Double y
) {
}