package ru.itmo.soa.adapter.resource;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.soa.adapter.client.HrSoapClient;
import ru.itmo.soa.adapter.dto.WorkerDto;
import ru.itmo.soa.adapter.mapper.WorkerMapper;

import java.math.BigDecimal;

@RestController
public final class WorkerIndexController {

    private final HrSoapClient client;
    private final WorkerMapper mapper;

    public WorkerIndexController(HrSoapClient client, WorkerMapper mapper) {
        this.client = client;
        this.mapper = mapper;
    }

    @PostMapping("/index/{worker-id}/{coeff}")
    public ResponseEntity<WorkerDto> index(@PathVariable("worker-id") int workerId, @PathVariable("coeff") BigDecimal coefficient) {
        var worker = client.indexWorkerSalary(workerId, coefficient);

        return ResponseEntity.ok(mapper.toDto(worker));
    }
}
