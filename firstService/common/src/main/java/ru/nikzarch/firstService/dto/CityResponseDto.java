package ru.nikzarch.firstService.dto;

import jakarta.json.bind.annotation.JsonbDateFormat;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import ru.nikzarch.firstService.model.Climate;
import ru.nikzarch.firstService.model.Government;
import ru.nikzarch.firstService.model.StandardOfLiving;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Setter
@Getter
public class CityResponseDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer id;

    @Size(min = 1)
    private String name;

    @Valid
    private CoordinatesDto coordinates;

    @Positive
    private Long area;

    @Positive
    private Long population;

    private Double metersAboveSeaLevel;

    private Climate climate;

    private Government government;

    private StandardOfLiving standardOfLiving;

    @Valid
    private HumanDto governor;

    @JsonbDateFormat("yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime creationDate;


}
