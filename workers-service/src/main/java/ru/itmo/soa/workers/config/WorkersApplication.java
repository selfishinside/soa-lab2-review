package ru.itmo.soa.workers.config;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;
import java.util.Map;

@ApplicationPath("/api/v1")
public final class WorkersApplication extends Application {

    @Override
    public Map<String, Object> getProperties() {
        return Map.of(
                "jersey.config.jsonFeature", "JacksonFeature",
                "jersey.config.server.disableJsonBinding", true,
                "jersey.config.server.disableMoxyJson", true
        );
    }
}