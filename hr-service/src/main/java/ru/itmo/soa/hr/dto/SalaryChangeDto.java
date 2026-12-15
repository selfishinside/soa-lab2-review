package ru.itmo.soa.hr.dto;

public record SalaryChangeDto(
        Long workerId,
        Long expectedSalary,
        Long newSalary
) {
}