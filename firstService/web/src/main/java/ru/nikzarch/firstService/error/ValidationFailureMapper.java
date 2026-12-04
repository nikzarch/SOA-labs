package ru.nikzarch.firstService.error;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.*;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import ru.nikzarch.firstService.dto.ErrorResponse;
import ru.nikzarch.firstService.i18n.Messages;
import java.util.Map;

@Provider
@RequestScoped
public class ValidationFailureMapper implements ExceptionMapper<ValidationFailure> {
    @Inject Messages messages;
    @Context HttpHeaders headers;

    @Override
    public Response toResponse(ValidationFailure exception) {
        var locale = messages.locale(headers);
        var details = exception.getDetails().stream().map(detail -> {
            String template = detail.template();
            String message = template != null && template.startsWith("{error.") && template.endsWith("}")
                    ? messages.text(locale, template.substring(1, template.length() - 1), "")
                    : messages.validationText(locale, template, detail.fallback());
            return Map.of("field", detail.field(), "message", message);
        }).toList();
        return Response.status(400).type(MediaType.APPLICATION_JSON_TYPE)
                .language(locale).header("Vary", "Accept-Language")
                .entity(new ErrorResponse(messages.text(locale, ErrorCode.REQUEST_INVALID.key()), details)).build();
    }
}
