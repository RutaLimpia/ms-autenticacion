package com.rutalimpia.autenticacion.controller;

import com.rutalimpia.autenticacion.model.Usuario;
import com.rutalimpia.autenticacion.service.AuthService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
class AuthControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean AuthService service;

    @Test
    void respuestaDelRegistroNoIncluyePassword() throws Exception {
        // El usuario trae el hash a propósito: ni así debe aparecer el campo en el JSON.
        Usuario usuario = new Usuario();
        usuario.setId(1L);
        usuario.setNombre("Ana");
        usuario.setEmail("a@b.cl");
        usuario.setPassword("$2a$10$hash-de-prueba");
        usuario.setRol("VECINO");
        when(service.registrar(any())).thenReturn(Optional.of(usuario));

        mvc.perform(post("/v1/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Ana\",\"email\":\"a@b.cl\",\"password\":\"clave123\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("a@b.cl"))
                .andExpect(jsonPath("$.password").doesNotHaveJsonPath());
    }
}
