package ru.itmo.soa.workers.controller;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import ru.itmo.soa.workers.controller.query.SearchQueryParameters;
import ru.itmo.soa.workers.service.OrganizationService;
import ru.itmo.soa.workers.dto.WorkerSearchRequestDto;
import ru.itmo.soa.workers.exception.ApiException;

@Path("/organizations")
@Produces(MediaType.APPLICATION_JSON)
@RequestScoped
public class OrganizationController {

    @Inject
    private OrganizationService service;

    @Inject
    private SearchQueryParameters queryParameters;

    @GET
    public Response list() {
        return Response.ok(service.list()).build();
    }

    @GET
    @Path("/{organizationId}/workers")
    public Response workers(
            @PathParam("organizationId") String organizationId,
            @Context UriInfo uri
    ) {
        long id;

        try {
            id = Long.parseLong(organizationId);
        } catch (NumberFormatException exception) {
            throw new ApiException(400, "Invalid organization ID");
        }

        WorkerSearchRequestDto filter =
                queryParameters.read(uri.getQueryParameters());

        return Response.ok(service.workers(id, filter)).build();
    }

    @PUT
    @Path("/{organizationId}/workers/{workerId}")
    public Response assign(
            @PathParam("organizationId") String organizationId,
            @PathParam("workerId") String workerId
    ) {
        long parsedOrganizationId;
        int parsedWorkerId;

        try {
            parsedOrganizationId = Long.parseLong(organizationId);
            parsedWorkerId = Integer.parseInt(workerId);
        } catch (NumberFormatException exception) {
            throw new ApiException(400, "Invalid request parameters");
        }

        service.assign(parsedOrganizationId, parsedWorkerId);
        return Response.noContent().build();
    }
}