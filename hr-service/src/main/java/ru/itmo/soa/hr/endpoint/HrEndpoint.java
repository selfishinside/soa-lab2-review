package ru.itmo.soa.hr.endpoint;


import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;
import ru.itmo.soa.contracts.hr.IndexOrganizationSalaryRequest;
import ru.itmo.soa.contracts.hr.IndexOrganizationSalaryResponse;
import ru.itmo.soa.contracts.hr.IndexWorkerSalaryRequest;
import ru.itmo.soa.contracts.hr.IndexWorkerSalaryResponse;
import ru.itmo.soa.hr.dto.IndexResultDto;
import ru.itmo.soa.hr.mapper.SoapWorkerMapper;
import ru.itmo.soa.hr.service.OrganizationIndexService;
import ru.itmo.soa.hr.service.WorkerIndexService;

@Endpoint
public final class HrEndpoint {

    private static final String NAMESPACE = "urn:soa:hr:v1";

    private final WorkerIndexService workerIndexService;
    private final OrganizationIndexService organizationIndexService;
    private final SoapWorkerMapper mapper;

    public HrEndpoint(WorkerIndexService workerIndexService, OrganizationIndexService organizationIndexService, SoapWorkerMapper mapper) {
        this.workerIndexService = workerIndexService;
        this.organizationIndexService = organizationIndexService;
        this.mapper = mapper;
    }

    @PayloadRoot(namespace = NAMESPACE, localPart = "IndexWorkerSalaryRequest")
    @ResponsePayload
    public IndexWorkerSalaryResponse indexWorkerSalary(@RequestPayload IndexWorkerSalaryRequest request) {
        var result = workerIndexService.index(request.getWorkerId(), request.getCoefficient());

        var response = new IndexWorkerSalaryResponse();
        response.setWorker(mapper.toSoap(result));

        return response;
    }

    @PayloadRoot(
            namespace = NAMESPACE,
            localPart = "IndexOrganizationSalaryRequest"
    )
    @ResponsePayload
    public IndexOrganizationSalaryResponse indexOrganizationSalary(
            @RequestPayload IndexOrganizationSalaryRequest request
    ) {
        IndexResultDto result = organizationIndexService.index(
                request.getOrganizationId(),
                request.getCoefficient()
        );

        var response = new IndexOrganizationSalaryResponse();

        response.setOrgId(request.getOrganizationId());
        response.setCoeff(request.getCoefficient());
        response.setUpdatedCount(
                result == null ? 0 : result.updatedCount()
        );

        return response;
    }
}
