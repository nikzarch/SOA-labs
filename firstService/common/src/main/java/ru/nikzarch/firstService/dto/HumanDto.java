package ru.nikzarch.firstService.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

@Getter
@Setter
public class HumanDto implements Serializable {
    private static final long serialVersionUID = 1L;
    @NotNull(message = "{validation.governor_age.required}")
    @Positive(message = "{validation.governor_age.positive}")
    private Integer age;
}
