package ru.itmo.soa.workers.controller;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import ru.itmo.soa.workers.controller.query.SearchQueryParameters;
import ru.itmo.soa.workers.dto.WorkerSearchRequestDto;
import ru.itmo.soa.workers.service.WorkerSearchService;

@Path("/workers")
@Produces(MediaType.APPLICATION_JSON)
@RequestScoped
public class WorkerSearchController {

    @Inject
    private WorkerSearchService service;

    @Inject
    private SearchQueryParameters queryParameters;

    @GET
    public Response list(@Context UriInfo uri) {
        return Response.ok(
                service.search(
                        queryParameters.read(uri.getQueryParameters())
                )
        ).build();
    }

    @POST
    @Path("/search")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response search(WorkerSearchRequestDto criteria) {
        return Response.ok(service.search(criteria)).build();
    }
}