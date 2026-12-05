package ru.nikzarch.firstService.service;

import jakarta.ejb.Remote;
import ru.nikzarch.firstService.dto.*;
import java.util.List;

@Remote
public interface CityBusinessRemote {
    CityPageDto findCities(String page, String pageSize, List<String> filters, List<String> orderedBy);
    CityResponseDto create(CityCreateRequestDto request);
    CityResponseDto get(String id);
    CityResponseDto update(String id, CityPatchRequestDto request);
    void delete(String id);
    CityResponseDto findByParameter(String parameter, String value, String type);
}
