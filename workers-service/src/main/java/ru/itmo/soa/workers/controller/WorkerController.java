package ru.itmo.soa.workers.controller;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import ru.itmo.soa.workers.dto.WorkerRequestDto;
import ru.itmo.soa.workers.dto.WorkerResponseDto;
import ru.itmo.soa.workers.exception.ApiException;
import ru.itmo.soa.workers.service.WorkerService;

@Path("/workers")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequestScoped
public class WorkerController {

    @Inject
    private WorkerService service;

    @POST
    public Response create(
            WorkerRequestDto request,
            @Context UriInfo uri
    ) {
        WorkerResponseDto worker = service.create(request);

        return Response.created(
                uri.getAbsolutePathBuilder()
                        .path(worker.id().toString())
                        .build()
        ).entity(worker).build();
    }

    @GET
    @Path("/{id}")
    public Response get(@PathParam("id") String id) {
        return Response.ok(service.get(id(id))).build();
    }

    @PUT
    @Path("/{id}")
    public Response update(
            @PathParam("id") String id,
            WorkerRequestDto request
    ) {
        return Response.ok(
                service.update(id(id), request)
        ).build();
    }

    @DELETE
    @Path("/{id}")
    public Response delete(@PathParam("id") String id) {
        service.delete(id(id));
        return Response.noContent().build();
    }

    private static int id(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new ApiException(400, "Invalid worker ID");
        }
    }
}