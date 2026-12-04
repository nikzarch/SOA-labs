package ru.nikzarch.firstService.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.Validator;

import ru.nikzarch.firstService.dto.CityCreateRequestDto;
import ru.nikzarch.firstService.error.ApiException;
import ru.nikzarch.firstService.error.ErrorCode;
import ru.nikzarch.firstService.error.ValidationFailure;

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
        List<ValidationFailure.Detail> details = new ArrayList<>();
        for (var violation : validator.validate(request)) {
            details.add(new ValidationFailure.Detail(violation.getPropertyPath().toString(),
                    violation.getMessageTemplate(), violation.getMessage()));
        }
        if (request instanceof CityCreateRequestDto create) {
            for (var error : cityMapper.validateEnums(create)) {
                details.add(new ValidationFailure.Detail(error.field(),
                        "{" + error.message() + "}", error.message()));
            }
        }
        if (!details.isEmpty()) {
            details.sort(Comparator.comparing(ValidationFailure.Detail::field));
            throw new ValidationFailure(details);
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
