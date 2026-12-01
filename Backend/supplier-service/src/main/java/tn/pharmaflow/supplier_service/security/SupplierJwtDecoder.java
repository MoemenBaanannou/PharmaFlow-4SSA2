package tn.pharmaflow.supplier_service.security;

import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

public final class SupplierJwtDecoder implements JwtDecoder {
    private final JwtDecoder decodeur;
    public SupplierJwtDecoder(JwtDecoder decodeur) { this.decodeur = decodeur; }

    @Override public Jwt decode(String token) throws JwtException {
        try { return decodeur.decode(token); }
        catch (JwtException exception) {
            // Meme refus ferme pour une signature invalide ou impossible a verifier.
            // Ne pas propager une reponse distante/URL dans les erreurs d'authentification.
            throw new BadJwtException("Le JWT ne peut pas etre valide.");
        }
    }
}
