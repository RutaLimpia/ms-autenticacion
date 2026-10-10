package com.rutalimpia.autenticacion.controller;

import com.rutalimpia.autenticacion.model.Usuario;
import com.rutalimpia.autenticacion.repository.UsuarioRepository;
import com.rutalimpia.autenticacion.service.JwtService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final UsuarioRepository repository;
    private final JwtService jwtService;

    public AuthController(UsuarioRepository repository, JwtService jwtService) {
        this.repository = repository;
        this.jwtService = jwtService;
    }

    @PostMapping("/registro")
    public ResponseEntity<?> registro(@RequestBody Usuario usuario) {
        if (repository.findByEmail(usuario.getEmail()).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", "Email ya registrado"));
        }
        Usuario guardado = repository.save(usuario);
        guardado.setPassword(null);
        return ResponseEntity.status(HttpStatus.CREATED).body(guardado);
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> credenciales) {
        Usuario usuario = repository.findByEmail(credenciales.get("email")).orElse(null);
        if (usuario == null || !usuario.getPassword().equals(credenciales.get("password"))) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Credenciales inválidas"));
        }
        String token = jwtService.generarToken(usuario);
        return ResponseEntity.ok(Map.of(
                "token", token,
                "rol", usuario.getRol(),
                "nombre", usuario.getNombre(),
                "id", usuario.getId()
        ));
    }
}
