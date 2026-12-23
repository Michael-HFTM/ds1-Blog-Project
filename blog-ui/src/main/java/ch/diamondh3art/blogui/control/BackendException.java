package ch.diamondh3art.blogui.control;

import org.springframework.http.HttpStatusCode;

import java.util.List;

/**
 * The backend answered with an error status. Carries what the backend said, so a controller can
 * show the message or attach the violations to the form fields.
 */
public class BackendException extends RuntimeException {

    private final HttpStatusCode status;
    private final List<ApiError.Violation> violations;

    public BackendException(HttpStatusCode status, String message, List<ApiError.Violation> violations) {
        super(message);
        this.status = status;
        this.violations = violations == null ? List.of() : List.copyOf(violations);
    }

    public HttpStatusCode getStatus() {
        return status;
    }

    public List<ApiError.Violation> getViolations() {
        return violations;
    }

    public boolean isValidationError() {
        return !violations.isEmpty();
    }
}
