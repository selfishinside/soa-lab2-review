package ru.itmo.soa.workers.controller;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import ru.itmo.soa.workers.dto.IndexResultDto;
import ru.itmo.soa.workers.exception.ApiException;
import ru.itmo.soa.workers.service.IndexService;

@Path("/internal/organizations")
@Produces(MediaType.APPLICATION_JSON)
@RequestScoped
public class IndexController {

    @Inject
    private IndexService service;

    @POST
    @Path("/{organizationId}/index/{coefficient}")
    public Response index(
            @PathParam("organizationId") String organizationId,
            @PathParam("coefficient") String coefficient
    ) {
        long id;
        BigDecimal value;

        try {
            id = Long.parseLong(organizationId);
            value = new BigDecimal(coefficient);
        } catch (NumberFormatException exception) {
            throw new ApiException(400, "Invalid request parameters");
        }

        IndexResultDto result = service.index(id, value);

        if (result.updatedCount() == 0) {
            return Response.noContent().build();
        }

        return Response.ok(result).build();    }
}