package ru.itmo.soa.workers.controller;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;
import ru.itmo.soa.workers.dto.SalaryChangeDto;
import ru.itmo.soa.workers.exception.ApiException;
import ru.itmo.soa.workers.service.IndexService;
import ru.itmo.soa.workers.security.InternalApi;

@Path("/internal")
@Produces(MediaType.APPLICATION_JSON)
@RequestScoped
@InternalApi
public class IndexController {

    @Inject
    private IndexService service;

    @PUT
    @Path("/workers/{workerId}/salary")
    public Response updateSalary(
            @PathParam("workerId") String workerId,
            @QueryParam("expected") String expected,
            @QueryParam("value") String value
    ) {
        long id;
        long expectedSalary;
        long newSalary;

        try {
            id = Long.parseLong(workerId);
            expectedSalary = Long.parseLong(expected);
            newSalary = Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw new ApiException(
                    400,
                    "Invalid request parameters"
            );
        }

        return Response.ok(
                service.updateSalary(id, expectedSalary, newSalary)
        ).build();
    }

    @GET
    @Path("/organizations/{organizationId}/salaries")
    public Response getOrganizationSalaries(
            @PathParam("organizationId") String organizationId
    ) {
        long id = parseOrganizationId(organizationId);

        return Response.ok(
                service.getOrganizationSalaries(id)
        ).build();
    }

    @PUT
    @Path("/organizations/{organizationId}/salaries")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response updateOrganizationSalaries(
            @PathParam("organizationId") String organizationId,
            List<SalaryChangeDto> changes
    ) {
        long id = parseOrganizationId(organizationId);

        return Response.ok(
                service.updateOrganizationSalaries(id, changes)
        ).build();
    }

    private static long parseOrganizationId(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw new ApiException(
                    400,
                    "Invalid organization ID"
            );
        }
    }
}