package ru.nikzarch.firstService.error;

import jakarta.ejb.ApplicationException;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.io.Serializable;
import java.util.List;

@ApplicationException(rollback = true)
@RequiredArgsConstructor
@Getter
public class ApiException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    private final int status;
    private final ErrorCode code;
    private final Object[] arguments;
    private final List<FieldError> fieldErrors;

    private ApiException(int status, ErrorCode code,
                         List<FieldError> fieldErrors, Object... arguments) {
        super(code.key());
        this.status = status;
        this.code = code;
        this.arguments = arguments.clone();
        this.fieldErrors = List.copyOf(fieldErrors);
    }

    public static ApiException badRequest(ErrorCode code, Object... args) {
        return new ApiException(400, code, List.of(), args);
    }

    public static ApiException notFound(ErrorCode code, Object... args) {
        return new ApiException(404, code, List.of(), args);
    }

    public static ApiException invalidField(String field, String message) {
        return new ApiException(
                400,
                ErrorCode.REQUEST_INVALID,
                List.of(new FieldError(field, message))
        );
    }

    public record FieldError(String field, String message) implements Serializable {}
}
