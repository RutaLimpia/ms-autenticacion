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

// Lambda authorizer de API Gateway (respuesta simple). Valida el JWT, comprueba que el rol pueda usar
// la ruta pedida y expone uid y rol a los microservicios. API Gateway responde 403 si se deniega.
// La decisión depende de la ruta: el caché del authorizer debe estar en 0 s.
public class AuthorizerHandler implements RequestHandler<Map<String, Object>, Map<String, Object>> {

    // Rol que exige cada grupo de rutas. Lo que no figure aquí se deniega.
    private static final Map<String, String> ROL_POR_RUTA = Map.of(
            "/v1/solicitudes", "VECINO",
            "/v1/rutas", "CONDUCTOR");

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
        Optional<String> rolExigido = rolExigido(event.get("routeKey"));
        return verificar(authorization)
                .filter(c -> rolExigido.map(rol -> rol.equals(c.get("rol"))).orElse(false))
                .map(c -> Map.<String, Object>of(
                        "isAuthorized", true,
                        "context", Map.<String, Object>of(
                                "usuarioId", String.valueOf(c.get("uid")),
                                "rol", String.valueOf(c.get("rol")))))
                .orElseGet(() -> Map.<String, Object>of("isAuthorized", false));
    }

    // routeKey del evento 2.0: "MÉTODO /ruta", por ejemplo "GET /v1/solicitudes/{id}".
    // Vacío si falta o la ruta no está en la tabla.
    static Optional<String> rolExigido(Object routeKey) {
        if (!(routeKey instanceof String clave) || clave.indexOf(' ') < 0) {
            return Optional.empty();
        }
        String ruta = clave.substring(clave.indexOf(' ') + 1);
        return ROL_POR_RUTA.entrySet().stream()
                // La ruta exacta o algo bajo ella: "/v1/solicitudesX" no cuenta
                .filter(e -> ruta.equals(e.getKey()) || ruta.startsWith(e.getKey() + "/"))
                .map(Map.Entry::getValue)
                .findFirst();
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
