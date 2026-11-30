package com.rutalimpia.autenticacion.service;

import com.rutalimpia.autenticacion.dto.LoginResponse;
import com.rutalimpia.autenticacion.dto.RegistroRequest;
import com.rutalimpia.autenticacion.model.Usuario;
import com.rutalimpia.autenticacion.repository.UsuarioRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class AuthService {

    private final UsuarioRepository repository;
    private final JwtService jwtService;
    private final PasswordEncoder encoder = new BCryptPasswordEncoder();

    public AuthService(UsuarioRepository repository, JwtService jwtService) {
        this.repository = repository;
        this.jwtService = jwtService;
    }

    // Vacío si el email ya está registrado. Lanza IllegalArgumentException si falta la contraseña.
    public Optional<Usuario> registrar(RegistroRequest request) {
        if (request.password() == null) {
            throw new IllegalArgumentException("Contraseña requerida");
        }
        if (repository.findByEmail(request.email()).isPresent()) {
            return Optional.empty();
        }
        Usuario usuario = new Usuario();
        usuario.setNombre(request.nombre());
        usuario.setEmail(request.email());
        usuario.setPassword(encoder.encode(request.password()));
        usuario.setRol("VECINO"); // el registro público nunca crea conductores
        Usuario guardado;
        try {
            guardado = repository.save(usuario);
        } catch (DataIntegrityViolationException e) {
            // Dos registros con el mismo email a la vez: la BD rechaza el segundo.
            return Optional.empty();
        }
        guardado.setPassword(null);
        return Optional.of(guardado);
    }

    // Vacío si el email no existe o la contraseña no coincide (o no hay contraseña guardada).
    public Optional<LoginResponse> login(String email, String password) {
        return repository.findByEmail(email)
                .filter(u -> password != null && u.getPassword() != null && encoder.matches(password, u.getPassword()))
                .map(u -> new LoginResponse(
                        jwtService.generarToken(u),
                        u.getRol(),
                        u.getNombre(),
                        u.getId()));
    }
}
