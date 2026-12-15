package ru.itmo.soa.hr.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import ru.itmo.soa.hr.client.WorkersClient;
import ru.itmo.soa.hr.dto.IndexResultDto;
import ru.itmo.soa.hr.dto.SalaryChangeDto;
import ru.itmo.soa.hr.exception.ApiException;

@Service
public final class OrganizationIndexService {

    private static final int MAX_ATTEMPTS = 5;

    private final WorkersClient workersClient;

    public OrganizationIndexService(WorkersClient workersClient) {
        this.workersClient = workersClient;
    }

    public IndexResultDto index(
            long organizationId,
            BigDecimal coefficient
    ) {
        if (organizationId <= 0) {
            throw new ApiException(
                    400,
                    "Invalid organization ID"
            );
        }

        if (coefficient == null
                || coefficient.signum() <= 0
                || !Double.isFinite(coefficient.doubleValue())
                || coefficient.doubleValue() <= 0) {
            throw new ApiException(
                    400,
                    "Invalid coefficient"
            );
        }

        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {

            var salaries = workersClient
                    .getOrganizationSalaries(organizationId);

            List<SalaryChangeDto> changes = new ArrayList<>();

            for (var entry : salaries.entrySet()) {
                Long workerId = entry.getKey();
                Long oldSalary = entry.getValue();

                if (workerId == null
                        || workerId <= 0
                        || workerId > Integer.MAX_VALUE
                        || oldSalary == null
                        || oldSalary <= 0
                        || oldSalary > Integer.MAX_VALUE) {
                    throw new ApiException(
                            503,
                            "Workers service returned invalid data"
                    );
                }

                long newSalary = SalaryIndexation.calculate(
                        oldSalary,
                        coefficient
                );

                changes.add(new SalaryChangeDto(
                        workerId,
                        oldSalary,
                        newSalary
                ));
            }

            var updatedCount = workersClient
                    .updateOrganizationSalaries(
                            organizationId,
                            changes
                    );

            if (updatedCount.isPresent()) {
                long count = updatedCount.get();

                if (count == 0) {
                    return null;
                }

                return new IndexResultDto(
                        organizationId,
                        coefficient,
                        count
                );
            }
        }

        throw new ApiException(
                409,
                "Organization was modified concurrently. Try again."
        );
    }
}