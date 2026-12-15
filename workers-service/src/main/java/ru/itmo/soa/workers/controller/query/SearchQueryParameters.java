package ru.itmo.soa.workers.controller.query;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.MultivaluedMap;
import java.util.Set;
import ru.itmo.soa.workers.config.JacksonConfiguration;
import ru.itmo.soa.workers.dto.WorkerSearchRequestDto;
import ru.itmo.soa.workers.exception.ApiException;

@ApplicationScoped
public class SearchQueryParameters {

    @Inject
    private JacksonConfiguration jacksonConfiguration;

    public WorkerSearchRequestDto read(
            MultivaluedMap<String, String> parameters
    ) {
        ObjectMapper mapper =
                jacksonConfiguration.getContext(WorkerSearchRequestDto.class);

        parameters.forEach((key, values) -> {
            if (!Set.of("search", "page", "size").contains(key)) {
                throw new ApiException(
                        400, "Unknown query parameter: " + key
                );
            }

            if (values.size() != 1) {
                throw new ApiException(
                        400, "Repeated query parameter: " + key
                );
            }
        });

        try {
            ObjectNode criteria = mapper.createObjectNode();

            if (parameters.containsKey("search")) {
                JsonNode node = mapper.readTree(
                        parameters.getFirst("search")
                );

                if (node == null || !node.isObject()) {
                    throw new ApiException(
                            400, "search must be a JSON object"
                    );
                }

                criteria = (ObjectNode) node;
            }

            for (String field : Set.of("page", "size")) {
                if (parameters.containsKey(field)) {
                    criteria.put(
                            field,
                            Integer.parseInt(parameters.getFirst(field))
                    );
                }
            }

            return mapper.treeToValue(
                    criteria,
                    WorkerSearchRequestDto.class
            );

        } catch (JsonProcessingException | NumberFormatException exception) {
            throw new ApiException(400, "Invalid search parameters");
        }
    }
}