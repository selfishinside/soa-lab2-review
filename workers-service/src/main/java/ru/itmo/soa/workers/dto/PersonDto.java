package ru.itmo.soa.workers.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ru.itmo.soa.workers.model.Color;
import ru.itmo.soa.workers.model.Country;

public record PersonDto(
        @NotNull
        @Size(max = 255)
        String passportID,

        Color eyeColor,

        Country nationality
) {
}