package ch.diamondh3art.blogui.control;

import java.util.List;

/**
 * Error body of the backend ({@code ErrorResponse} there).
 *
 * @param violations only for validation errors, e.g. field {@code title}
 */
public record ApiError(int status, String error, String message, List<Violation> violations) {

    public record Violation(String field, String message) {
    }
}
