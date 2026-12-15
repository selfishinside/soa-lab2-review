package ru.itmo.soa.hr.resource;

import jakarta.validation.constraints.Positive;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.DecimalMax;
import ru.itmo.soa.hr.dto.WorkerDto;
import ru.itmo.soa.hr.service.WorkerIndexService;

import java.math.BigDecimal;

@RestController
public final class WorkerIndexController {

    private final WorkerIndexService service;

    public WorkerIndexController(WorkerIndexService service) {
        this.service = service;
    }

    @PostMapping("/index/{worker-id}/{coeff}")
    public ResponseEntity<WorkerDto> index(
            @PathVariable("worker-id") int workerId,
            @PathVariable("coeff") BigDecimal coefficient
    ) {
        return ResponseEntity.ok(service.index(workerId, coefficient));
    }
}
