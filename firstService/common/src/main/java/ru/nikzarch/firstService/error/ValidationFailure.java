package ru.nikzarch.firstService.error;

import jakarta.ejb.ApplicationException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

@ApplicationException(rollback = true)
public class ValidationFailure extends RuntimeException {
    private static final long serialVersionUID = 1L;
    public record Detail(String field, String template, String fallback) implements Serializable {}
    private final List<Detail> details;
    public ValidationFailure(List<Detail> details) {
        super("Invalid request");
        this.details = new ArrayList<>(details);
    }
    public List<Detail> getDetails() { return List.copyOf(details); }
}
