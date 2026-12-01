package tn.pharmaflow.supplier_service.web;

import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class VersionHttp {
    private static final Pattern ETAG = Pattern.compile("\"(0|[1-9][0-9]*)\"");

    private VersionHttp() {
    }

    public static long lire(String ifMatch) {
        var matcher = ETAG.matcher(ifMatch == null ? "" : ifMatch.trim());
        if (!matcher.matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "If-Match doit contenir un seul ETag fort retourne par l'API.");
        }
        try {
            return Long.parseLong(matcher.group(1));
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ETag invalide.");
        }
    }

    public static void verifier(Long courante, long attendue) {
        if (courante == null || courante.longValue() != attendue) {
            throw new ResponseStatusException(HttpStatus.PRECONDITION_FAILED,
                    "L'ETag est depasse; relire la ressource avant de la modifier.");
        }
    }

    public static String etag(Long version) {
        return "\"" + version + "\"";
    }
}
