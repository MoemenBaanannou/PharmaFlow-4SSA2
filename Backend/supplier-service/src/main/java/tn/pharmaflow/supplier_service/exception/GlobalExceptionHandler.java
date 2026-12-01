package tn.pharmaflow.supplier_service.exception;

import java.time.Clock;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import tn.pharmaflow.supplier_service.dto.erreur.ApiErrorDTO;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private final Clock horloge;

    public GlobalExceptionHandler(Clock horloge) {
        this.horloge = horloge;
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiErrorDTO> introuvable(ResourceNotFoundException exception, HttpServletRequest requete) {
        return repondre(HttpStatus.NOT_FOUND, exception.getMessage(), requete);
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiErrorDTO> metier(BusinessException exception, HttpServletRequest requete) {
        HttpStatus statut = switch (exception.getCode()) {
            case "DONNEES_INVALIDES", "EXPIRATION_INVALIDE" -> HttpStatus.BAD_REQUEST;
            case "ACCES_INTERDIT" -> HttpStatus.FORBIDDEN;
            default -> HttpStatus.CONFLICT;
        };
        return repondre(statut, exception.getMessage(), requete);
    }

    @ExceptionHandler(InventoryException.class)
    public ResponseEntity<ApiErrorDTO> inventory(InventoryException exception, HttpServletRequest requete) {
        return repondre(HttpStatus.valueOf(exception.getStatutHttp()), exception.getMessage(), requete);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorDTO> validation(MethodArgumentNotValidException exception, HttpServletRequest requete) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .map(erreur -> erreur.getField() + " : " + erreur.getDefaultMessage())
                .sorted().collect(Collectors.joining("; "));
        return repondre(HttpStatus.BAD_REQUEST, message, requete);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorDTO> jsonInvalide(HttpServletRequest requete) {
        return repondre(HttpStatus.BAD_REQUEST, "Corps JSON invalide ou champ non autorise.", requete);
    }

    @ExceptionHandler({ServletRequestBindingException.class, MethodArgumentTypeMismatchException.class,
            HandlerMethodValidationException.class, ConstraintViolationException.class})
    public ResponseEntity<ApiErrorDTO> parametresInvalides(HttpServletRequest requete) {
        return repondre(HttpStatus.BAD_REQUEST, "Parametre, identifiant ou en-tete invalide ou manquant.", requete);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiErrorDTO> http(ResponseStatusException exception, HttpServletRequest requete) {
        HttpStatus statut = HttpStatus.valueOf(exception.getStatusCode().value());
        return repondre(statut, exception.getReason() == null ? statut.getReasonPhrase() : exception.getReason(), requete);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorDTO> technique(Exception exception, HttpServletRequest requete) {
        if (exception instanceof ErrorResponse erreur && erreur.getStatusCode().is4xxClientError()) {
            HttpStatus statut = HttpStatus.valueOf(erreur.getStatusCode().value());
            return ResponseEntity.status(statut).headers(erreur.getHeaders())
                    .body(repondre(statut, statut.getReasonPhrase(), requete).getBody());
        }
        LOGGER.error("Erreur interne pour {} ({})", requete.getRequestURI(), exception.getClass().getSimpleName());
        return repondre(HttpStatus.INTERNAL_SERVER_ERROR, "Une erreur technique interne est survenue.", requete);
    }

    private ResponseEntity<ApiErrorDTO> repondre(HttpStatus statut, String message, HttpServletRequest requete) {
        return ResponseEntity.status(statut).body(new ApiErrorDTO(horloge.instant(), statut.value(),
                statut.getReasonPhrase(), message, requete.getRequestURI()));
    }
}
