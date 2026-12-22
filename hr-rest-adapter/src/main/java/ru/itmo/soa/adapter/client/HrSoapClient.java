package ru.itmo.soa.adapter.client;

import org.springframework.oxm.XmlMappingException;
import org.springframework.stereotype.Component;
import org.springframework.ws.client.WebServiceClientException;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.soap.client.core.SoapActionCallback;
import ru.itmo.soa.adapter.exception.ApiException;
import ru.itmo.soa.contracts.common.Worker;
import ru.itmo.soa.contracts.hr.IndexOrganizationSalaryRequest;
import ru.itmo.soa.contracts.hr.IndexOrganizationSalaryResponse;
import ru.itmo.soa.contracts.hr.IndexWorkerSalaryRequest;
import ru.itmo.soa.contracts.hr.IndexWorkerSalaryResponse;

import java.math.BigDecimal;

@Component
public final class HrSoapClient {

    private static final String NAMESPACE = "urn:soa:hr:v1:";

    private final WebServiceTemplate template;

    public HrSoapClient(WebServiceTemplate template) {
        this.template = template;
    }

    public Worker indexWorkerSalary(int workerId, BigDecimal coefficient) {
        var request = new IndexWorkerSalaryRequest();

        request.setWorkerId(workerId);
        request.setCoefficient(coefficient);

        var response = send(request, "indexWorkerSalary", IndexWorkerSalaryResponse.class);

        if (response.getWorker() == null) {
            throw unavailable();
        }

        return response.getWorker();
    }

    public IndexOrganizationSalaryResponse indexOrganizationSalary(
            long organizationId, BigDecimal coefficient
    ) {
        var request = new IndexOrganizationSalaryRequest();

        request.setOrganizationId(organizationId);
        request.setCoefficient(coefficient);

        return send(
                request,
                "indexOrganizationSalary",
                IndexOrganizationSalaryResponse.class
        );
    }

    private <T> T send(Object request, String operation, Class<T> responseType) {
        try {
            Object response = template.marshalSendAndReceive(request, new SoapActionCallback(NAMESPACE + operation));

            if (!responseType.isInstance(response)) {
                throw unavailable();
            }

            return responseType.cast(response);
        } catch (WebServiceClientException | XmlMappingException exception) {
            throw unavailable();
        }
    }

    private static ApiException unavailable() {
        return new ApiException(503, "HR service unavailable");
    }
}
