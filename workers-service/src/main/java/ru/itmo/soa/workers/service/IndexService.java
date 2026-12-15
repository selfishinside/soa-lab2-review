package ru.itmo.soa.workers.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import ru.itmo.soa.workers.dto.IndexResultDto;
import ru.itmo.soa.workers.exception.ApiException;
import ru.itmo.soa.workers.repository.OrganizationRepository;

@ApplicationScoped
public class IndexService {

    @Inject
    private OrganizationRepository repository;

    @Transactional(Transactional.TxType.REQUIRED)
    public IndexResultDto index(
            long organizationId,
            BigDecimal coefficient
    ) {
        if (organizationId <= 0) {
            throw new ApiException(400, "Invalid organization ID");
        }

        if (coefficient == null
                || coefficient.signum() <= 0
                || !Double.isFinite(coefficient.doubleValue())
                || coefficient.doubleValue() <= 0) {
            throw new ApiException(400, "Invalid coefficient");
        }

        if (repository.find(organizationId) == null) {
            throw new ApiException(404, "Organization not found");
        }

        var workerIds = repository.workerIdsForUpdate(organizationId);
        var workers = repository.findWorkersForUpdate(workerIds);

        for (var worker : workers) {
            BigDecimal salary = BigDecimal.valueOf(worker.getSalary())
                    .multiply(coefficient)
                    .setScale(0, RoundingMode.HALF_UP);

            if (salary.signum() <= 0
                    || salary.compareTo(
                    BigDecimal.valueOf(Integer.MAX_VALUE)
            ) > 0) {
                throw new ApiException(
                        422,
                        "Indexed salary must be between 1 and 2147483647"
                );
            }

            worker.setSalary(salary.longValueExact());
        }

        return new IndexResultDto(
                organizationId,
                coefficient,
                workers.size()
        );
    }
}