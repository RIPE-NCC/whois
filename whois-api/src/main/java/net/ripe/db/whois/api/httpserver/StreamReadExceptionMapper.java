package net.ripe.db.whois.api.httpserver;

import jakarta.annotation.Priority;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import org.springframework.stereotype.Component;
import tools.jackson.core.exc.StreamReadException;

@Provider
@Component
@Priority(1)   // jakarta.annotation.Priority: lower value wins over Jersey's built-in mappers
public class StreamReadExceptionMapper implements ExceptionMapper<StreamReadException> {

    private final DefaultExceptionMapper defaultExceptionMapper;

    public StreamReadExceptionMapper(final DefaultExceptionMapper defaultExceptionMapper) {
        this.defaultExceptionMapper = defaultExceptionMapper;
    }

    @Override
    public Response toResponse(final StreamReadException e) {
        return defaultExceptionMapper.toResponse(e);
    }
}