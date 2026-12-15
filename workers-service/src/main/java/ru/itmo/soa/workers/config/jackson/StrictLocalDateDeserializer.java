package ru.itmo.soa.workers.config.jackson;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

public class StrictLocalDateDeserializer
        extends JsonDeserializer<LocalDate> {

    @Override
    public LocalDate deserialize(
            JsonParser parser,
            DeserializationContext context
    ) throws IOException {

        if (!parser.hasToken(JsonToken.VALUE_STRING)) {
            return context.reportInputMismatch(
                    LocalDate.class,
                    "Date must be a string in YYYY-MM-DD format"
            );
        }

        String value = parser.getText();

        if (!value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
            throw context.weirdStringException(
                    value,
                    LocalDate.class,
                    "Expected YYYY-MM-DD format"
            );
        }

        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException exception) {
            throw context.weirdStringException(
                    value,
                    LocalDate.class,
                    "Invalid calendar date"
            );
        }
    }
}