package ru.itmo.soa.workers.exception;

import com.fasterxml.jackson.core.exc.StreamReadException;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import jakarta.ws.rs.ext.Provider;
import jakarta.ws.rs.ext.ReaderInterceptor;
import jakarta.ws.rs.ext.ReaderInterceptorContext;
import java.io.IOException;
import ru.itmo.soa.workers.dto.WorkerRequestDto;

@Provider
public class JsonRequestInterceptor implements ReaderInterceptor {

    @Override
    public Object aroundReadFrom(ReaderInterceptorContext context)
            throws IOException {

        try {
            return context.proceed();

        } catch (StreamReadException exception) {
            throw new ApiException(400, "Malformed JSON");

        } catch (MismatchedInputException exception) {
            int status = context.getType() == WorkerRequestDto.class
                    ? 422
                    : 400;

            throw new ApiException(status, "Invalid request body");
        }
    }
}