package ru.itmo.soa.workers.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.util.List;
import ru.itmo.soa.workers.dto.OrganizationResponseDto;
import ru.itmo.soa.workers.dto.PageResponseDto;
import ru.itmo.soa.workers.dto.WorkerResponseDto;
import ru.itmo.soa.workers.dto.WorkerSearchRequestDto;
import ru.itmo.soa.workers.exception.ApiException;
import ru.itmo.soa.workers.service.search.WorkerSearchEngine;
import ru.itmo.soa.workers.repository.OrganizationRepository;
import ru.itmo.soa.workers.mapper.WorkerMapper;

@ApplicationScoped
public class OrganizationService {

    @Inject
    private OrganizationRepository repository;

    @Inject
    private WorkerSearchEngine searchEngine;

    @Transactional(Transactional.TxType.SUPPORTS)
    public List<OrganizationResponseDto> list() {
        return repository.findAll().stream()
                .map(organization -> new OrganizationResponseDto(
                        organization.getId(),
                        List.copyOf(repository.workerIds(organization.getId()))
                ))
                .toList();
    }

    @Transactional(Transactional.TxType.SUPPORTS)
    public PageResponseDto<WorkerResponseDto> workers(
            long organizationId,
            WorkerSearchRequestDto filter
    ) {
        if (organizationId <= 0) {
            throw new ApiException(400, "Invalid organization ID");
        }

        return searchEngine.search(filter, () -> {
            requireOrganization(organizationId);

            return repository
                    .findWorkers(repository.workerIds(organizationId))
                    .stream()
                    .map(WorkerMapper::toDto)
                    .toList();
        });
    }

    @Transactional(Transactional.TxType.REQUIRED)
    public void assign(long organizationId, long workerId) {
        if (organizationId <= 0) {
            throw new ApiException(400, "Invalid organization ID");
        }

        if (workerId <= 0 || workerId > Integer.MAX_VALUE) {
            throw new ApiException(400, "Invalid worker ID");
        }

        repository.getOrCreate(organizationId);

        if (repository.findWorkerForUpdate(workerId) == null) {
            throw new ApiException(404, "Worker not found");
        }

        repository.assign(workerId, organizationId);
    }

    private void requireOrganization(long organizationId) {
        if (repository.find(organizationId) == null) {
            throw new ApiException(404, "Organization not found");
        }
    }
}
