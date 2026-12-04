package ru.nikzarch.firstService.dto;

import jakarta.validation.constraints.DecimalMin;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CoordinatesPatchDto implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    private Integer x;

    @DecimalMin(value = "-594", inclusive = false, message = "{validation.coordinate_y.minimum}")
    private Double y;
}
