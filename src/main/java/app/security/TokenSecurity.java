package app.security;

import app.dto.user.UserDTOResponse;
import app.enums.UserRole;
import app.exceptions.SecurityValidationException;
import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTCreator;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import java.time.Instant;

public class TokenSecurity {
    public String createToken(UserDTOResponse user, String organizerName, String issuer, long expirationTime, String secret) {
        if (issuer == null || issuer.isBlank() || expirationTime <= 0) {
            throw new IllegalArgumentException("Issuer and positive expiration are required");
        }
        Instant now = Instant.now();
        JWTCreator.Builder builder = JWT.create()
                .withIssuer(issuer)
                .withSubject(String.valueOf(user.id()))
                .withClaim("name", user.name())
                .withClaim("role", user.userRole().name())
                .withIssuedAt(now)
                .withExpiresAt(now.plusMillis(expirationTime));

        if (organizerName != null) {
            builder.withClaim("organizerName", organizerName);
        }
        return builder.sign(signingAlgorithm(secret));
    }

    // Keeps the old calls working (no organizer name)
    public String createToken(UserDTOResponse user, String issuer, long expirationTime, String secret) {
        return createToken(user, null, issuer, expirationTime, secret);
    }

    public UserDTOResponse verifyAndGetUser(String token, String issuer, String secret) {
        try {
            DecodedJWT jwt = JWT.require(signingAlgorithm(secret))
                    .withIssuer(issuer)
                    .withClaimPresence("exp")
                    .withClaimPresence("role")
                    .build()
                    .verify(token);

            int id = Integer.parseInt(jwt.getSubject());
            UserRole role = UserRole.valueOf(jwt.getClaim("role").asString());

            return new UserDTOResponse(
                    id,
                    jwt.getClaim("name").asString(),
                    null,
                    null,
                    role);

        } catch (JWTVerificationException | IllegalArgumentException | NullPointerException e) {
            throw new SecurityValidationException(401, "Invalid or expired token");
        }
    }

    private Algorithm signingAlgorithm(String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("SECRET_KEY must be configured");
        }
        return Algorithm.HMAC256(secret);
    }
}
