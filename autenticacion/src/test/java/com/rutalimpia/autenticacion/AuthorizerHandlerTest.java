package com.rutalimpia.autenticacion;

import com.rutalimpia.autenticacion.model.Usuario;
import com.rutalimpia.autenticacion.service.JwtService;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AuthorizerHandlerTest {

    private static final String SECRET = "secreto-de-prueba-de-al-menos-32-bytes!!";

    private String tokenPara(String secret, Long id, String rol) {
        JwtService jwt = new JwtService();
        ReflectionTestUtils.setField(jwt, "secret", secret);
        Usuario u = new Usuario();
        u.setId(id);
        u.setEmail("u@b.cl");
        u.setRol(rol);
        return jwt.generarToken(u);
    }

    // Evento 2.0 de una ruta de conductor, salvo que se indique otra.
    private Map<String, Object> evento(String authorization) {
        return evento("GET /v1/rutas/hojas/{hojaRutaId}/paradas", authorization);
    }

    private Map<String, Object> evento(String routeKey, String authorization) {
        return Map.of("routeKey", routeKey, "headers", Map.of("authorization", authorization));
    }

    private Object decision(String routeKey, String rol) {
        return new AuthorizerHandler(SECRET)
                .handleRequest(evento(routeKey, "Bearer " + tokenPara(SECRET, 3L, rol)), null)
                .get("isAuthorized");
    }

    @Test
    void vecinoPuedeUsarSolicitudes() {
        assertThat(decision("POST /v1/solicitudes", "VECINO")).isEqualTo(true);
        assertThat(decision("GET /v1/solicitudes", "VECINO")).isEqualTo(true);
        assertThat(decision("GET /v1/solicitudes/{id}", "VECINO")).isEqualTo(true);
    }

    @Test
    void conductorNoPuedeUsarSolicitudes() {
        assertThat(decision("POST /v1/solicitudes", "CONDUCTOR")).isEqualTo(false);
        assertThat(decision("GET /v1/solicitudes/{id}", "CONDUCTOR")).isEqualTo(false);
    }

    @Test
    void conductorPuedeUsarRutas() {
        assertThat(decision("GET /v1/rutas/conductor/{conductorId}/hojas", "CONDUCTOR")).isEqualTo(true);
        assertThat(decision("PUT /v1/rutas/paradas/{id}/resultado", "CONDUCTOR")).isEqualTo(true);
    }

    @Test
    void vecinoNoPuedeUsarRutas() {
        assertThat(decision("GET /v1/rutas/conductor/{conductorId}/hojas", "VECINO")).isEqualTo(false);
        assertThat(decision("PUT /v1/rutas/paradas/{id}/resultado", "VECINO")).isEqualTo(false);
    }

    @Test
    void cualquierOtraRutaSeDeniegaAAmbosRoles() {
        for (String ruta : new String[] {"GET /v1/flota/camiones", "GET /v1/solicitudesX", "GET /v1/rutasX",
                "GET /v1", "$default", "ANY /{proxy+}", ""}) {
            assertThat(decision(ruta, "VECINO")).as(ruta).isEqualTo(false);
            assertThat(decision(ruta, "CONDUCTOR")).as(ruta).isEqualTo(false);
        }
    }

    @Test
    void sinRouteKeySeDeniega() {
        AuthorizerHandler h = new AuthorizerHandler(SECRET);
        Map<String, Object> evento = Map.of("headers",
                Map.of("authorization", "Bearer " + tokenPara(SECRET, 3L, "VECINO")));

        assertThat(h.handleRequest(evento, null).get("isAuthorized")).isEqualTo(false);
    }

    @Test
    void tokenValidoAutorizaConUidYRol() {
        AuthorizerHandler h = new AuthorizerHandler(SECRET);
        String token = tokenPara(SECRET, 3L, "CONDUCTOR");

        Map<String, Object> r = h.handleRequest(evento("Bearer " + token), null);

        assertThat(r.get("isAuthorized")).isEqualTo(true);
        @SuppressWarnings("unchecked")
        Map<String, Object> ctx = (Map<String, Object>) r.get("context");
        assertThat(ctx.get("usuarioId")).isEqualTo("3");
        assertThat(ctx.get("rol")).isEqualTo("CONDUCTOR");
    }

    @Test
    void tokenFirmadoConOtraClaveNiega() {
        AuthorizerHandler h = new AuthorizerHandler(SECRET);
        String token = tokenPara("otra-clave-distinta-tambien-de-32-bytes!!", 3L, "VECINO");

        assertThat(h.handleRequest(evento("Bearer " + token), null).get("isAuthorized")).isEqualTo(false);
    }

    @Test
    void sinBearerNiega() {
        AuthorizerHandler h = new AuthorizerHandler(SECRET);
        String token = tokenPara(SECRET, 3L, "VECINO");

        assertThat(h.handleRequest(evento(token), null).get("isAuthorized")).isEqualTo(false);
    }

    @Test
    void sinHeaderNiega() {
        AuthorizerHandler h = new AuthorizerHandler(SECRET);

        assertThat(h.handleRequest(Map.of(), null).get("isAuthorized")).isEqualTo(false);
    }

    @Test
    void tokenBasuraNiega() {
        AuthorizerHandler h = new AuthorizerHandler(SECRET);

        assertThat(h.handleRequest(evento("Bearer no.es.jwt"), null).get("isAuthorized")).isEqualTo(false);
    }
}
