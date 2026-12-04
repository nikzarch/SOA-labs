package ru.nikzarch.firstService.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class CoordinatesDto implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    private Integer x;

    @NotNull(message = "{validation.coordinate_y.required}")
    @DecimalMin(value = "-594", inclusive = false, message = "{validation.coordinate_y.minimum}")
    private BigDecimal y;
}
