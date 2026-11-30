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

    private Map<String, Object> evento(String authorization) {
        return Map.of("headers", Map.of("authorization", authorization));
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
