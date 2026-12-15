package ru.itmo.soa.workers.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import ru.itmo.soa.workers.model.Position;
import ru.itmo.soa.workers.model.Status;

@JsonIgnoreProperties({"id", "creationDate"})
public record WorkerRequestDto(
        @NotBlank
        @Size(max = 255)
        String name,

        @NotNull
        @Valid
        CoordinatesDto coordinates,

        @NotNull
        @Positive
        @Max(Integer.MAX_VALUE)
        Long salary,

        Position position,

        Status status,

        @Valid
        PersonDto person
) {
}