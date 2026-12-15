package ru.itmo.soa.hr.service;

import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import ru.itmo.soa.hr.client.WorkersClient;
import ru.itmo.soa.hr.dto.WorkerDto;
import ru.itmo.soa.hr.exception.ApiException;

@Service
public final class WorkerIndexService {

    private static final int MAX_ATTEMPTS = 5;

    private final WorkersClient workersClient;

    public WorkerIndexService(WorkersClient workersClient) {
        this.workersClient = workersClient;
    }

    public WorkerDto index(
            int workerId,
            BigDecimal coefficient
    ) {
        if (workerId <= 0) {
            throw new ApiException(400, "Invalid worker ID");
        }

        if (coefficient == null
                || coefficient.signum() <= 0
                || !Double.isFinite(coefficient.doubleValue())
                || coefficient.doubleValue() <= 0) {
            throw new ApiException(400, "Invalid coefficient");
        }

        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {

            WorkerDto worker = workersClient.getWorker(workerId);

            if (worker.salary() == null
                    || worker.salary() <= 0) {
                throw new ApiException(
                        503,
                        "Workers service returned an invalid salary"
                );
            }

            long oldSalary = worker.salary();

            long newSalary = SalaryIndexation.calculate(
                    oldSalary,
                    coefficient
            );

            var updatedWorker = workersClient.updateSalary(
                    workerId,
                    oldSalary,
                    newSalary
            );

            if (updatedWorker.isPresent()) {
                return updatedWorker.get();
            }
        }

        throw new ApiException(
                409,
                "Salary was modified concurrently. Try again."
        );
    }
}