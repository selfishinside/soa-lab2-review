package ru.itmo.soa.hr.service;

import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import ru.itmo.soa.hr.client.WorkersClient;
import ru.itmo.soa.hr.dto.IndexResultDto;
import ru.itmo.soa.hr.exception.ApiException;

@Service
public final class OrganizationIndexService {

    private final WorkersClient workersClient;

    public OrganizationIndexService(WorkersClient workersClient) {
        this.workersClient = workersClient;
    }

    public IndexResultDto index(long organizationId, BigDecimal coefficient) {

        if (organizationId <= 0) {
            throw new ApiException(400, "Invalid organization ID");
        }

        if (coefficient == null
                || coefficient.signum() <= 0
                || !Double.isFinite(coefficient.doubleValue())
                || coefficient.doubleValue() <= 0) {
            throw new ApiException(400, "Invalid coefficient");
        }

        return workersClient.indexOrganization(
                organizationId,
                coefficient
        );
    }
}