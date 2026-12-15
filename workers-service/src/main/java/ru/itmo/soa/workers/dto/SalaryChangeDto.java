package ru.itmo.soa.workers.dto;

public record SalaryChangeDto(
        Long workerId,
        Long expectedSalary,
        Long newSalary
) {
}