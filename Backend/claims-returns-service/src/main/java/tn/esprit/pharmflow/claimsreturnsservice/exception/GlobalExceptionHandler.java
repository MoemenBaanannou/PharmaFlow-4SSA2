package tn.esprit.pharmflow.claimsreturnsservice.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

/** Maps every exception to an RFC 7807 ProblemDetail. */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler({RessourceIntrouvableException.class, RessourceDistanteIntrouvableException.class})
    public ProblemDetail notFound(RuntimeException e) {
        return problem(HttpStatus.NOT_FOUND, "Resource not found", e.getMessage());
    }

    @ExceptionHandler(AccesRefuseException.class)
    public ProblemDetail forbidden(AccesRefuseException e) {
        return problem(HttpStatus.FORBIDDEN, "Access denied", e.getMessage());
    }

    @ExceptionHandler({RegleMetierException.class, ConflitDistantException.class})
    public ProblemDetail conflict(RuntimeException e) {
        return problem(HttpStatus.CONFLICT, "Business rule violated", e.getMessage());
    }

    @ExceptionHandler(ServiceIndisponibleException.class)
    public ProblemDetail unavailable(ServiceIndisponibleException e) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "Dependency unavailable", e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail validation(MethodArgumentNotValidException e) {
        String details = e.getBindingResult().getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return problem(HttpStatus.BAD_REQUEST, "Validation failed", details);
    }

    private ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setTitle(title);
        return pd;
    }
}
