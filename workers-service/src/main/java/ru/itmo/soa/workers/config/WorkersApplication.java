package ru.itmo.soa.workers.config;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;

@ApplicationPath("/api/v1")
public final class WorkersApplication extends Application {
}