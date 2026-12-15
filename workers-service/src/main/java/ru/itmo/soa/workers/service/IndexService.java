package ru.itmo.soa.workers.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import ru.itmo.soa.workers.dto.SalaryChangeDto;
import ru.itmo.soa.workers.dto.WorkerResponseDto;
import ru.itmo.soa.workers.exception.ApiException;
import ru.itmo.soa.workers.mapper.WorkerMapper;
import ru.itmo.soa.workers.model.WorkerEntity;
import ru.itmo.soa.workers.repository.OrganizationRepository;
import ru.itmo.soa.workers.repository.WorkerRepository;

@ApplicationScoped
public class IndexService {

    @Inject
    private OrganizationRepository repository;

    @Inject
    private WorkerRepository workerRepository;

    @Transactional(Transactional.TxType.REQUIRED)
    public WorkerResponseDto updateSalary(
            long workerId,
            long expectedSalary,
            long newSalary
    ) {
        validateWorkerId(workerId);
        validateSalary(expectedSalary);
        validateSalary(newSalary);

        var worker = workerRepository.findForUpdate(workerId);

        if (worker == null) {
            throw new ApiException(404, "Worker not found");
        }

        if (worker.getSalary() != expectedSalary) {
            throw new ApiException(409, "Salary has changed");
        }

        worker.setSalary(newSalary);

        return WorkerMapper.toDto(worker);
    }

    @Transactional(Transactional.TxType.REQUIRED)
    public Map<Long, Long> getOrganizationSalaries(
            long organizationId
    ) {
        var workers = lockOrganizationWorkers(organizationId);

        Map<Long, Long> salaries = new LinkedHashMap<>();

        for (var worker : workers) {
            salaries.put(worker.getId(), worker.getSalary());
        }

        return salaries;
    }

    @Transactional(Transactional.TxType.REQUIRED)
    public long updateOrganizationSalaries(
            long organizationId,
            List<SalaryChangeDto> changes
    ) {
        if (changes == null) {
            throw new ApiException(422, "Missing salary changes");
        }

        Map<Long, SalaryChangeDto> requested = new HashMap<>();

        for (var change : changes) {
            if (change == null) {
                throw new ApiException(422, "Invalid salary change");
            }

            validateWorkerId(change.workerId());
            validateSalary(change.expectedSalary());
            validateSalary(change.newSalary());

            if (requested.putIfAbsent(
                    change.workerId(),
                    change
            ) != null) {
                throw new ApiException(
                        422,
                        "Repeated worker ID"
                );
            }
        }

        var workers = lockOrganizationWorkers(organizationId);

        if (workers.size() != requested.size()) {
            throw new ApiException(
                    409,
                    "Organization membership has changed"
            );
        }

        for (var worker : workers) {
            var change = requested.get(worker.getId());

            if (change == null) {
                throw new ApiException(
                        409,
                        "Organization membership has changed"
                );
            }

            if (!Objects.equals(
                    worker.getSalary(),
                    change.expectedSalary()
            )) {
                throw new ApiException(
                        409,
                        "Salary has changed"
                );
            }
        }

        for (var worker : workers) {
            worker.setSalary(
                    requested.get(worker.getId()).newSalary()
            );
        }

        return workers.size();
    }

    private List<WorkerEntity> lockOrganizationWorkers(
            long organizationId
    ) {
        if (organizationId <= 0) {
            throw new ApiException(
                    400,
                    "Invalid organization ID"
            );
        }

        if (repository.findForUpdate(organizationId) == null) {
            throw new ApiException(
                    404,
                    "Organization not found"
            );
        }

        repository.workerIdsForUpdate(organizationId);

        var workerIds = repository.workerIds(organizationId);

        var workers = repository.findWorkersForUpdate(workerIds);

        if (workers.size() != workerIds.size()) {
            throw new ApiException(
                    503,
                    "Invalid organization membership"
            );
        }

        return workers;
    }

    private static void validateWorkerId(Long workerId) {
        if (workerId == null
                || workerId <= 0
                || workerId > Integer.MAX_VALUE) {
            throw new ApiException(400, "Invalid worker ID");
        }
    }

    private static void validateSalary(Long salary) {
        if (salary == null
                || salary <= 0
                || salary > Integer.MAX_VALUE) {
            throw new ApiException(
                    422,
                    "Salary must be between 1 and 2147483647"
            );
        }
    }
}