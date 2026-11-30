package com.rutalimpia.autenticacion.service;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private JwtService con(String secreto) {
        JwtService jwt = new JwtService();
        ReflectionTestUtils.setField(jwt, "secret", secreto);
        return jwt;
    }

    @Test
    void secretoCortoNoArranca() {
        assertThatThrownBy(() -> con("corta").validarSecreto())
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void secretoDe32BytesOArranca() {
        assertThatCode(() -> con("x".repeat(32)).validarSecreto()).doesNotThrowAnyException();
    }
}
