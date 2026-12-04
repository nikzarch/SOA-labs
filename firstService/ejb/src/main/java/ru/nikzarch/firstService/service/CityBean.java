package ru.nikzarch.firstService.service;

import jakarta.annotation.security.PermitAll;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.inject.Inject;
import ru.nikzarch.firstService.dto.*;
import ru.nikzarch.firstService.error.ApiException;
import ru.nikzarch.firstService.error.ErrorCode;
import ru.nikzarch.firstService.repository.CityRepository;

import java.util.List;

@Stateless(name = "CityBean")
@TransactionAttribute(TransactionAttributeType.REQUIRED)
@PermitAll
public class CityBean implements CityRemote {
    @Inject CityRepository repository;
    @Inject CityMapper mapper;
    @Inject CityQueryService queryService;
    @Inject RequestValidator requestValidator;

    @Override
    public CityPageDto findCities(String page, String pageSize, List<String> filters, List<String> orderedBy) {
        return queryService.findCities(
                requestValidator.validateAndParsePositiveInteger(page, 1, "page", false),
                requestValidator.validateAndParsePositiveInteger(pageSize, 20, "pageSize", false),
                filters, orderedBy);
    }

    @Override
    public CityResponseDto create(CityCreateRequestDto request) {
        requestValidator.validate(request);
        return mapper.toResponse(repository.insert(mapper.toEntity(request)));
    }

    @Override
    public CityResponseDto get(String rawId) {
        int id = requestValidator.validateAndParsePositiveInteger(rawId, 0, "id", true);
        return repository.findById(id).map(mapper::toResponse)
                .orElseThrow(() -> ApiException.notFound(ErrorCode.OBJECT_NOT_FOUND));
    }

    @Override
    public CityResponseDto update(String rawId, CityPatchRequestDto request) {
        int id = requestValidator.validateAndParsePositiveInteger(rawId, 0, "id", true);
        requestValidator.validate(request);
        var entity = repository.findById(id)
                .orElseThrow(() -> ApiException.notFound(ErrorCode.OBJECT_NOT_FOUND));
        mapper.updateEntity(request, entity);
        return mapper.toResponse(repository.update(entity));
    }

    @Override
    public void delete(String rawId) {
        int id = requestValidator.validateAndParsePositiveInteger(rawId, 0, "id", true);
        repository.deleteById(id);
    }

    @Override
    public CityResponseDto findByParameter(String parameter, String value, String type) {
        requestValidator.validateSpecialParam(parameter, value);
        return mapper.toResponse(queryService.findByParameterSpecial(parameter, value, type));
    }
}
