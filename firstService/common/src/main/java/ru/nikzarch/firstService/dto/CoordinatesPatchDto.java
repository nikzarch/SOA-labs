package ru.nikzarch.firstService.dto;

import jakarta.validation.constraints.DecimalMin;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

@Getter
@Setter
public class CoordinatesPatchDto implements Serializable {
    private static final long serialVersionUID = 1L;
    private Integer x;

    @DecimalMin(value = "-594", inclusive = false, message = "{validation.coordinate_y.minimum}")
    private Double y;
}
