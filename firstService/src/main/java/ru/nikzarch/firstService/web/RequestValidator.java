package ru.nikzarch.firstService.web;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.*;

import ru.nikzarch.firstService.dto.CityCreateRequestDto;
import ru.nikzarch.firstService.error.ApiException;
import ru.nikzarch.firstService.error.ErrorCode;
import ru.nikzarch.firstService.service.CityMapper;

import java.time.LocalDateTime;
import java.util.*;

@ApplicationScoped
public class RequestValidator {
    @Inject
    Validator validator;

    @Inject
    CityMapper cityMapper;

    public int validateAndParsePositiveInteger(String raw, int defaultValue, String field, boolean required) {
        if (raw == null) {
            if (required) {
                throw ApiException.badRequest(ErrorCode.PARAM_REQUIRED, field);
            }
            return defaultValue;
        }
        try {
            int value = Integer.parseInt(raw);
            if (value < 1) {
                throw ApiException.badRequest(ErrorCode.PARAM_POSITIVE, field);
            }
            return value;
        } catch (NumberFormatException exception) {
            throw ApiException.badRequest(ErrorCode.PARAM_INTEGER, field);
        }
    }

    public void validate(Object request) {
        if (request == null) {
            throw ApiException.badRequest(ErrorCode.REQUEST_BODY_REQUIRED);
        }
        var violations = validator.validate(request);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
        }
    }

    public void validate(CityCreateRequestDto request, HttpHeaders headers) {
        if (request == null) {
            throw ApiException.badRequest(ErrorCode.REQUEST_BODY_REQUIRED);
        }

        Locale locale = headers.getAcceptableLanguages().stream()
                .findFirst()
                .orElse(Locale.forLanguageTag("ru"));

        ResourceBundle bundle = ResourceBundle.getBundle("messages", locale);

        List<Map<String, String>> details = new ArrayList<>();

        for (var violation : validator.validate(request)) {
            String template = violation.getMessageTemplate();
            String key = template.replaceAll("^\\{|\\}$", "");

            String message = bundle.containsKey(key)
                    ? bundle.getString(key)
                    : violation.getMessage();

            details.add(Map.of(
                    "field", violation.getPropertyPath().toString(),
                    "message", message
            ));
        }

        for (var error : cityMapper.validateEnums(request)) {
            details.add(Map.of(
                    "field", error.field(),
                    "message", bundle.getString(error.message())
            ));
        }

        if (!details.isEmpty()) {
            details.sort(Comparator.comparing(item -> item.get("field")));

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("message", bundle.getString("error.request.invalid"));
            body.put("details", details);
            body.put("timestamp", LocalDateTime.now().toString());

            throw new WebApplicationException(
                    Response.status(Response.Status.BAD_REQUEST)
                            .type(MediaType.APPLICATION_JSON)
                            .entity(body)
                            .build()
            );
        }
    }

    public void validateSpecialParam(String parameterName, String value) {
        if (!"area".equals(parameterName)) {
            return;
        }

        int area;

        try {
            area = Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw ApiException.invalidField(
                    "area",
                    "validation.special.area.integer"
            );
        }

        if (area <= 0) {
            throw ApiException.invalidField(
                    "area",
                    "validation.special.area.positive"
            );
        }
    }
}
