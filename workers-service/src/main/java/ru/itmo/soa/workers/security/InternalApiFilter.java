package ru.itmo.soa.workers.security;

import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.ext.Provider;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import ru.itmo.soa.workers.exception.ApiException;

@Provider
@InternalApi
public class InternalApiFilter implements ContainerRequestFilter {

    @Override
    public void filter(ContainerRequestContext request) {
        String expected = System.getenv("WORKERS_INTERNAL_TOKEN");
        String actual = request.getHeaderString("X-Internal-Token");

        if (expected == null || expected.isBlank()) {
            throw new ApiException(503, "Internal API is not configured");
        }

        if (actual == null || !MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8)
        )) {
            throw new ApiException(403, "Access denied");
        }
    }
}