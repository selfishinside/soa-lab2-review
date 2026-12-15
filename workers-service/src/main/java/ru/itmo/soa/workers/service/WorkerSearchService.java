package ru.itmo.soa.workers.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import ru.itmo.soa.workers.dto.PageResponseDto;
import ru.itmo.soa.workers.dto.WorkerResponseDto;
import ru.itmo.soa.workers.dto.WorkerSearchRequestDto;
import ru.itmo.soa.workers.repository.WorkerRepository;
import ru.itmo.soa.workers.service.search.WorkerSearchEngine;
import ru.itmo.soa.workers.mapper.WorkerMapper;

@ApplicationScoped
@Transactional(Transactional.TxType.SUPPORTS)
public class WorkerSearchService {

    @Inject
    private WorkerRepository repository;

    @Inject
    private WorkerSearchEngine searchEngine;

    public PageResponseDto<WorkerResponseDto> search(
            WorkerSearchRequestDto criteria
    ) {
        return searchEngine.search(
                criteria,
                () -> repository.findAll()
                        .stream()
                        .map(WorkerMapper::toDto)
                        .toList()
        );
    }
}