package ru.nikzarch.firstService.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class CoordinatesDto {
    private Integer x;

    @DecimalMin(value = "-594", inclusive = false, message = "{validation.coordinate_y.minimum}")
    private BigDecimal y;
}
