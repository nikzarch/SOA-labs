package ru.nikzarch.firstService.web;

import jakarta.enterprise.context.RequestScoped;
import jakarta.ejb.EJB;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import ru.nikzarch.firstService.dto.CityCreateRequestDto;
import ru.nikzarch.firstService.dto.CityPatchRequestDto;

import ru.nikzarch.firstService.service.CityBusinessRemote;
import java.util.ArrayList;
import java.util.List;

@Path("/cities")
@Produces(MediaType.APPLICATION_JSON)
@RequestScoped
public class CityResource {
    @EJB(lookup = "java:app/city-ejb/CityBusinessBean!ru.nikzarch.firstService.service.CityBusinessRemote")
    private CityBusinessRemote business;

    @GET
    public Response getCities(@QueryParam("page") String pageRaw,
                              @QueryParam("pageSize") String pageSizeRaw,
                              @QueryParam("filters") List<String> filters,
                              @QueryParam("orderedBy") List<String> orderedBy) {
        return Response.ok(business.findCities(pageRaw, pageSizeRaw,
                filters == null ? null : new ArrayList<>(filters),
                orderedBy == null ? null : new ArrayList<>(orderedBy))).build();
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    public Response createCity(CityCreateRequestDto request) {
        return Response.status(Response.Status.CREATED).entity(business.create(request)).build();
    }

    @Path("/{id}")
    @GET
    public Response getCityById(@PathParam("id") String rawId) {
        return Response.ok(business.get(rawId)).build();
    }

    @Path("/{id}")
    @PATCH
    @Consumes(MediaType.APPLICATION_JSON)
    public Response updateCity(@PathParam("id") String rawId,
                               CityPatchRequestDto request) {
        return Response.ok(business.update(rawId, request)).build();
    }

    @Path("/{id}")
    @DELETE
    public Response deleteCity(@PathParam("id") String rawId) {
        business.delete(rawId);
        return Response.noContent().build();
    }

    @Path("/{parameter}/{value}")
    @POST
    public Response findByParameter(@PathParam("parameter") String parameter,
                                    @PathParam("value") String value,
                                    @QueryParam("type") String type) {
        return Response.ok(business.findByParameter(parameter, value, type)).build();
    }


}
