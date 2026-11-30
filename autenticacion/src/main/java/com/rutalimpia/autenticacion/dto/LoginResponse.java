package com.rutalimpia.autenticacion.dto;

public record LoginResponse(
        String token,
        String rol,
        String nombre,
        Long id
) {}
