package ru.itmo.soa.hr.client;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.oxm.XmlMappingException;
import org.springframework.stereotype.Component;
import org.springframework.ws.client.WebServiceClientException;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.soap.client.core.SoapActionCallback;

import ru.itmo.soa.contracts.common.SalaryChange;
import ru.itmo.soa.contracts.mule.*;
import ru.itmo.soa.hr.dto.SalaryChangeDto;
import ru.itmo.soa.hr.dto.WorkerDto;
import ru.itmo.soa.hr.exception.ApiException;
import ru.itmo.soa.hr.mapper.SoapWorkerMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public final class WorkersClient {

    private static final String NAMESPACE =
            "urn:soa:workers:mule:v1:";

    private final WebServiceTemplate template;
    private final SoapWorkerMapper mapper;

    public WorkersClient(
            @Qualifier("workersWebServiceTemplate")
            WebServiceTemplate template,
            SoapWorkerMapper mapper
    ) {
        this.template = template;
        this.mapper = mapper;
    }

    public WorkerDto getWorker(long workerId) {

        var request = new GetWorkerRequest();
        request.setWorkerId(workerId);

        var response = send(
                request,
                "getWorker",
                GetWorkerResponse.class
        );

        if (response.getWorker() == null) {
            throw unavailable();
        }

        return mapper.fromSoap(response.getWorker());
    }

    public Optional<WorkerDto> updateSalary(
            long workerId,
            long expectedSalary,
            long newSalary
    ) {
        var request = new UpdateSalaryRequest();

        request.setWorkerId(workerId);
        request.setExpectedSalary(expectedSalary);
        request.setNewSalary(newSalary);

        try {
            var response = send(
                    request,
                    "updateSalary",
                    UpdateSalaryResponse.class
            );

            if (response.getWorker() == null) {
                throw unavailable();
            }

            return Optional.of(
                    mapper.fromSoap(response.getWorker())
            );

        } catch (ApiException exception) {
            if (exception.getStatus() == 409) {
                return Optional.empty();
            }

            throw exception;
        }
    }

    public Map<Long, Long> getOrganizationSalaries(
            long organizationId
    ) {
        var request = new GetOrganizationSalariesRequest();
        request.setOrganizationId(organizationId);

        var response = send(
                request,
                "getOrganizationSalaries",
                GetOrganizationSalariesResponse.class
        );

        Map<Long, Long> salaries = new LinkedHashMap<>();

        for (var entry : response.getSalary()) {
            if (salaries.putIfAbsent(
                    entry.getWorkerId(),
                    entry.getSalary()
            ) != null) {
                throw unavailable();
            }
        }

        return salaries;
    }

    public Optional<Long> updateOrganizationSalaries(
            long organizationId,
            List<SalaryChangeDto> changes
    ) {
        var request = new UpdateOrganizationSalariesRequest();
        request.setOrganizationId(organizationId);

        for (SalaryChangeDto dto : changes) {

            var change = new SalaryChange();

            change.setWorkerId(dto.workerId());
            change.setExpectedSalary(dto.expectedSalary());
            change.setNewSalary(dto.newSalary());

            request.getChange().add(change);
        }

        try {
            var response = send(
                    request,
                    "updateOrganizationSalaries",
                    UpdateOrganizationSalariesResponse.class
            );

            long updatedCount = response.getUpdatedCount();

            if (updatedCount != changes.size()) {
                throw unavailable();
            }

            return Optional.of(updatedCount);

        } catch (ApiException exception) {
            if (exception.getStatus() == 409) {
                return Optional.empty();
            }

            throw exception;
        }
    }

    private <T> T send(
            Object request,
            String operation,
            Class<T> responseType
    ) {
        try {
            Object response = template.marshalSendAndReceive(
                    request,
                    new SoapActionCallback(NAMESPACE + operation)
            );

            if (!responseType.isInstance(response)) {
                throw unavailable();
            }

            return responseType.cast(response);

        } catch (ApiException exception) {
            int status = exception.getStatus();

            if (status == 404 || status == 409 || status == 422) {
                throw exception;
            }

            throw unavailable();

        } catch (WebServiceClientException | XmlMappingException exception) {
            throw unavailable();
        }
    }

    private static ApiException unavailable() {
        return new ApiException(
                503,
                "Workers service unavailable or returned an invalid response"
        );
    }
}