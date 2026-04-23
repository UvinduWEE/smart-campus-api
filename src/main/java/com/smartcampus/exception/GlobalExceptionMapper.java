package com.smartcampus.exception;

import javax.ws.rs.core.Response;
import javax.ws.rs.ext.ExceptionMapper;
import javax.ws.rs.ext.Provider;

@Provider
public class GlobalExceptionMapper implements ExceptionMapper<Throwable> {

    @Override
    public Response toResponse(Throwable ex) {
        ex.printStackTrace();
        return Response.status(500)
                .entity("{\"error\":\"INTERNAL_SERVER_ERROR\",\"message\":\"" 
                        + ex.getMessage() + "\"}")
                .type("application/json")
                .build();
    }
}