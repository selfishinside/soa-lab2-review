package ru.itmo.soa.workers.controller;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import ru.itmo.soa.workers.service.WorkerStatisticsService;
import ru.itmo.soa.workers.exception.ApiException;

@Path("/workers")
@Produces(MediaType.APPLICATION_JSON)
@RequestScoped
public class WorkerStatisticsController {

    @Inject
    private WorkerStatisticsService service;

    @GET
    @Path("/salary/average")
    public Response averageSalary() {
        BigDecimal average = service.averageSalary();
        if (average == null) {
            return Response.noContent().build();
        }
        return Response.ok(average).build();    }

    @GET
    @Path("/position/max")
    public Response workerWithMaxPosition() {
        return Response.ok(service.workerWithMaxPosition()).build();
    }

    @GET
    @Path("/salary/below/{salary}/number")
    public Response countWithSalaryBelow(@PathParam("salary") String salary) {
        int value;

        try {
            value = Integer.parseInt(salary);
        } catch (NumberFormatException exception) {
            throw new ApiException(400, "Invalid salary");
        }

        return Response.ok(service.countWithSalaryBelow(value)).build();
    }
}
