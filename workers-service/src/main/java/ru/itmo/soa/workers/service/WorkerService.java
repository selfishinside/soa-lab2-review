package ru.itmo.soa.workers.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.time.LocalDate;
import java.time.ZoneOffset;
import jakarta.validation.Validator;
import ru.itmo.soa.workers.dto.WorkerRequestDto;
import ru.itmo.soa.workers.dto.WorkerResponseDto;
import ru.itmo.soa.workers.exception.ApiException;
import ru.itmo.soa.workers.mapper.WorkerMapper;
import ru.itmo.soa.workers.model.WorkerEntity;
import ru.itmo.soa.workers.repository.OrganizationRepository;
import ru.itmo.soa.workers.repository.WorkerRepository;

@ApplicationScoped
public class WorkerService {

    @Inject
    private WorkerRepository repository;

    @Inject
    private Validator validator;

    @Inject
    private OrganizationRepository organizationRepository;

    @Transactional(Transactional.TxType.REQUIRED)
    public WorkerResponseDto create(WorkerRequestDto request) {
        validateRequest(request);

        WorkerEntity worker = WorkerMapper.toEntity(request);
        worker.setCreationDate(currentDate());

        organizationRepository.getOrCreate(1L);

        repository.save(worker);

        organizationRepository.assign(worker.getId(), 1L);

        return WorkerMapper.toDto(worker);
    }

    @Transactional(Transactional.TxType.SUPPORTS)
    public WorkerResponseDto get(long id) {
        return WorkerMapper.toDto(findRequired(id, false));
    }

    @Transactional(Transactional.TxType.REQUIRED)
    public WorkerResponseDto update(long id, WorkerRequestDto request) {
        validateRequest(request);

        WorkerEntity existingWorker = findRequired(id, true);
        WorkerEntity worker = WorkerMapper.toEntity(request);

        worker.setId(id);
        worker.setCreationDate(existingWorker.getCreationDate());

        return WorkerMapper.toDto(repository.save(worker));
    }

    @Transactional(Transactional.TxType.REQUIRED)
    public void delete(long id) {
        WorkerEntity worker = findRequired(id, true);
        repository.deleteMembership(id);
        repository.delete(worker);
    }

    private WorkerEntity findRequired(long id, boolean forUpdate) {
        if (id <= 0 || id > Integer.MAX_VALUE) {
            throw new ApiException(400, "Invalid worker ID");
        }
        WorkerEntity worker = forUpdate
                ? repository.findForUpdate(id)
                : repository.find(id);
        if (worker == null) {
            throw new ApiException(404, "Worker not found");
        }
        return worker;
    }

    private void validateRequest(WorkerRequestDto request) {
        if (request == null) {
            throw new ApiException(422, "Missing worker");
        }

        var violations = validator.validate(request);

        if (!violations.isEmpty()) {
            var violation = violations.iterator().next();

            throw new ApiException(
                    422,
                    violation.getPropertyPath() + ": "
                            + violation.getMessage()
            );
        }

        if (!Double.isFinite(request.coordinates().y())) {
            throw new ApiException(
                    422,
                    "coordinates.y must be a finite double"
            );
        }
    }

    private static LocalDate currentDate() {
        return LocalDate.now(ZoneOffset.UTC);
    }
}
