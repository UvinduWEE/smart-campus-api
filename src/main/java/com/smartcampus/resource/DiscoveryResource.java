package com.smartcampus.resource;

import javax.ws.rs.GET;
import javax.ws.rs.Path;
import javax.ws.rs.Produces;
import javax.ws.rs.core.MediaType;

@Path("/")
@Produces(MediaType.APPLICATION_JSON)
public class DiscoveryResource {

    @GET
    public String discover() {
        return "{" +
            "\"api\": \"Smart Campus Sensor & Room Management API\"," +
            "\"version\": \"1.0\"," +
            "\"contact\": \"admin@smartcampus.ac.uk\"," +
            "\"resources\": {" +
                "\"rooms\": \"/api/v1/rooms\"," +
                "\"sensors\": \"/api/v1/sensors\"" +
            "}" +
        "}";
    }
}