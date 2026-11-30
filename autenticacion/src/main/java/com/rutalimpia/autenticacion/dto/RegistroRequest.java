package com.rutalimpia.autenticacion.dto;

// Campos que puede enviar el cliente. El id y el rol los fija el servicio (siempre VECINO).
public record RegistroRequest(
        String nombre,
        String email,
        String password
) {}
