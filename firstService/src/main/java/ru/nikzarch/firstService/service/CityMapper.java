package ru.nikzarch.firstService.service;

import jakarta.ws.rs.BadRequestException;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import ru.nikzarch.firstService.dto.CityCreateRequestDto;
import ru.nikzarch.firstService.dto.CityPatchRequestDto;
import ru.nikzarch.firstService.dto.CityResponseDto;
import ru.nikzarch.firstService.error.ApiException;
import ru.nikzarch.firstService.model.CityEntity;
import ru.nikzarch.firstService.model.Climate;
import ru.nikzarch.firstService.model.Government;
import ru.nikzarch.firstService.model.StandardOfLiving;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Mapper(componentModel = MappingConstants.ComponentModel.JAKARTA_CDI)
public interface CityMapper {
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "creationDate", ignore = true)
    @Mapping(target = "coordinateX", source = "coordinates.x")
    @Mapping(target = "coordinateY", source = "coordinates.y")
    @Mapping(target = "governorAge", source = "governor.age")
    CityEntity toEntity(CityCreateRequestDto request);

    @Mapping(target = "coordinates.x", source = "coordinateX")
    @Mapping(target = "coordinates.y", source = "coordinateY")
    @Mapping(target = "governor.age", source = "governorAge")
    CityResponseDto toResponse(CityEntity entity);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "creationDate", ignore = true)
    @Mapping(target = "coordinateX", source = "coordinates.x")
    @Mapping(target = "coordinateY", source = "coordinates.y")
    @Mapping(target = "governorAge", source = "governor.age")
    void updateEntity(CityPatchRequestDto request, @MappingTarget CityEntity entity);

    record FieldError(String field, String message) {}

    default List<FieldError> validateEnums(CityCreateRequestDto dto) {
        List<FieldError> errors = new ArrayList<>();

        checkEnum(Climate.class, dto.getClimate(), "climate", errors);
        checkEnum(Government.class, dto.getGovernment(), "government", errors);
        checkEnum(StandardOfLiving.class,
                dto.getStandardOfLiving(), "standardOfLiving", errors);
        try{
            map(dto.getCoordinates().getY());
        }catch (ApiException exc){
            errors.add(new FieldError(exc.getFieldErrors().getFirst().field(),exc.getFieldErrors().getFirst().message()));
        }
        return errors;
    }

    private static <E extends Enum<E>> void checkEnum(
            Class<E> enumClass,
            String value,
            String field,
            List<FieldError> errors
    ) {
        if (value == null) {
            return;
        }

        try {
            Enum.valueOf(enumClass, value);
        } catch (IllegalArgumentException e) {
            errors.add(new FieldError(
                    field,
                    "error.json.invalid_enum"
            ));
        }
    }

    default Climate mapClimate(String value) {
        return value == null ? null : Climate.valueOf(value);
    }

    default Government mapGovernment(String value) {
        return value == null ? null : Government.valueOf(value);
    }

    default StandardOfLiving mapStandardOfLiving(String value) {
        return value == null ? null : StandardOfLiving.valueOf(value);
    }


    default Double map(BigDecimal value) {
        if (value == null) {
            return null;
        }

        double result = value.doubleValue();

        if (!Double.isFinite(result)
                || BigDecimal.valueOf(result).compareTo(value) != 0) {
            throw ApiException.invalidField("coordinate.y","validation.coordinate_y.valid");
        }

        return result;
    }
}
