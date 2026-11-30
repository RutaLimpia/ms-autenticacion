package com.rutalimpia.autenticacion;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;

// Lambda authorizer de API Gateway (respuesta simple). Valida el JWT y expone uid y rol a los microservicios.
public class AuthorizerHandler implements RequestHandler<Map<String, Object>, Map<String, Object>> {

    private final String secret;

    public AuthorizerHandler() {
        this(System.getenv("JWT_SECRET"));
    }

    public AuthorizerHandler(String secret) {
        this.secret = secret;
    }

    @Override
    public Map<String, Object> handleRequest(Map<String, Object> event, Context context) {
        String authorization = null;
        if (event.get("headers") instanceof Map<?, ?> headers && headers.get("authorization") != null) {
            authorization = headers.get("authorization").toString();
        }
        return verificar(authorization)
                .map(c -> Map.<String, Object>of(
                        "isAuthorized", true,
                        "context", Map.<String, Object>of(
                                "usuarioId", String.valueOf(c.get("uid")),
                                "rol", String.valueOf(c.get("rol")))))
                .orElseGet(() -> Map.<String, Object>of("isAuthorized", false));
    }

    Optional<Claims> verificar(String authorization) {
        if (secret == null || authorization == null || !authorization.startsWith("Bearer ")) {
            return Optional.empty();
        }
        try {
            SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
            return Optional.of(Jwts.parser().verifyWith(key).build()
                    .parseSignedClaims(authorization.substring(7))
                    .getPayload());
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
