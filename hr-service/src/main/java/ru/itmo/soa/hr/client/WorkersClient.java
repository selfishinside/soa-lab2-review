package ru.itmo.soa.hr.client;

import java.net.URI;
import java.util.function.Supplier;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import ru.itmo.soa.hr.dto.WorkerDto;
import ru.itmo.soa.hr.exception.ApiException;
import java.util.Optional;
import java.util.List;
import java.util.Map;
import org.springframework.core.ParameterizedTypeReference;
import ru.itmo.soa.hr.dto.SalaryChangeDto;

@Component
public final class WorkersClient {

    private final RestClient client;
    private final String baseUrl;

    public WorkersClient(
            @Qualifier("workersRestClient") RestClient client,
            @Qualifier("workersBaseUri") URI baseUri
    ) {
        this.client = client;
        this.baseUrl = baseUri.toString().replaceAll("/+$", "");
    }

    public WorkerDto getWorker(long workerId) {
        WorkerDto worker = call(() -> client
                .get()
                .uri(baseUrl + "/workers/" + workerId)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(WorkerDto.class));

        if (worker == null) {
            throw unavailable();
        }

        return worker;
    }

    public Optional<WorkerDto> updateSalary(
            long workerId,
            long expectedSalary,
            long newSalary
    ) {
        return call(() -> {
            try {
                WorkerDto worker = client
                        .put()
                        .uri(
                                baseUrl
                                        + "/internal/workers/{id}/salary"
                                        + "?expected={expected}&value={value}",
                                workerId,
                                expectedSalary,
                                newSalary
                        )
                        .accept(MediaType.APPLICATION_JSON)
                        .retrieve()
                        .body(WorkerDto.class);

                if (worker == null) {
                    throw unavailable();
                }

                return Optional.of(worker);

            } catch (RestClientResponseException exception) {
                if (exception.getStatusCode().value() == 409) {
                    return Optional.empty();
                }

                throw exception;
            }
        });
    }


    public Map<Long, Long> getOrganizationSalaries(
            long organizationId
    ) {
        Map<Long, Long> salaries = call(() -> client
                .get()
                .uri(
                        baseUrl + "/internal/organizations/{id}/salaries",
                        organizationId
                )
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(new ParameterizedTypeReference<Map<Long, Long>>() {}));

        if (salaries == null) {
            throw unavailable();
        }

        return salaries;
    }

    public Optional<Long> updateOrganizationSalaries(
            long organizationId,
            List<SalaryChangeDto> changes
    ) {
        return call(() -> {
            try {
                Long updatedCount = client
                        .put()
                        .uri(
                                baseUrl + "/internal/organizations/{id}/salaries",
                                organizationId
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .body(changes)
                        .retrieve()
                        .body(Long.class);

                if (updatedCount == null
                        || updatedCount.longValue() != changes.size()) {
                    throw unavailable();
                }

                return Optional.of(updatedCount);

            } catch (RestClientResponseException exception) {
                if (exception.getStatusCode().value() == 409) {
                    return Optional.empty();
                }

                throw exception;
            }
        });
    }

    private static <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (RestClientResponseException exception) {
            int status = exception.getStatusCode().value();
            if (status == 404 || status == 422) {
                throw new ApiException(status, errorMessage(exception, status));
            }
            throw unavailable();
        } catch (RestClientException exception) {
            throw unavailable();
        }
    }

    private static String errorMessage(
            RestClientResponseException exception,
            int status
    ) {
        try {
            ErrorBody error = exception.getResponseBodyAs(ErrorBody.class);
            if (error != null && error.message() != null && !error.message().isBlank()) {
                return error.message();
            }
        } catch (Exception ignored) {
        }
        return status == 404
                ? "Worker or organization not found"
                : "Indexed salary violates constraints";
    }

    private static ApiException unavailable() {
        return new ApiException(
                503,
                "Workers service unavailable or returned an invalid response"
        );
    }

    private record ErrorBody(int status, String message) {
    }
}
