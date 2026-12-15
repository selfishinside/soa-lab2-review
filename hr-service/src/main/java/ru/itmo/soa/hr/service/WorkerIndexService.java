package ru.itmo.soa.hr.service;

import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import ru.itmo.soa.hr.client.WorkersClient;
import ru.itmo.soa.hr.dto.WorkerDto;
import ru.itmo.soa.hr.exception.ApiException;

@Service
public final class WorkerIndexService {

    private final WorkersClient workersClient;

    public WorkerIndexService(WorkersClient workersClient) {
        this.workersClient = workersClient;
    }

    public WorkerDto index(int workerId, BigDecimal coefficient) {

        if (workerId <= 0) {
            throw new ApiException(400, "Invalid worker ID");
        }

        if (coefficient == null
                || coefficient.signum() <= 0
                || !Double.isFinite(coefficient.doubleValue())
                || coefficient.doubleValue() <= 0) {
            throw new ApiException(400, "Invalid coefficient");
        }

        return workersClient.indexWorker(workerId, coefficient);
    }
}