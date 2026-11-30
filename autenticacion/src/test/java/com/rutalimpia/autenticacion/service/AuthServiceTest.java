package com.rutalimpia.autenticacion.service;

import com.rutalimpia.autenticacion.dto.RegistroRequest;
import com.rutalimpia.autenticacion.model.Usuario;
import com.rutalimpia.autenticacion.repository.UsuarioRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock UsuarioRepository repository;
    @Mock JwtService jwtService;
    @InjectMocks AuthService service;

    @Test
    void registrarEmailDuplicadoDevuelveVacio() {
        when(repository.findByEmail("a@b.cl")).thenReturn(Optional.of(new Usuario()));

        assertThat(service.registrar(new RegistroRequest("Ana", "a@b.cl", "x"))).isEmpty();
    }

    @Test
    void registrarOkDevuelveUsuarioSinPassword() {
        when(repository.findByEmail("a@b.cl")).thenReturn(Optional.empty());
        when(repository.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            u.setId(4L);
            return u;
        });

        Optional<Usuario> r = service.registrar(new RegistroRequest("Ana", "a@b.cl", "x"));

        assertThat(r).isPresent();
        assertThat(r.get().getId()).isEqualTo(4L);
        assertThat(r.get().getPassword()).isNull();
    }

    @Test
    void registrarSiempreCreaVecino() {
        String[] rolGuardado = new String[1];
        when(repository.findByEmail("a@b.cl")).thenReturn(Optional.empty());
        when(repository.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            rolGuardado[0] = u.getRol();
            return u;
        });

        service.registrar(new RegistroRequest("Ana", "a@b.cl", "x"));

        assertThat(rolGuardado[0]).isEqualTo("VECINO");
    }

    @Test
    void registrarGuardaPasswordHasheada() {
        // Se captura la contraseña en el momento del save: el servicio la borra después de guardar.
        String[] guardada = new String[1];
        when(repository.findByEmail("a@b.cl")).thenReturn(Optional.empty());
        when(repository.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            guardada[0] = u.getPassword();
            return u;
        });

        service.registrar(new RegistroRequest("Ana", "a@b.cl", "secreto"));

        assertThat(guardada[0]).isNotEqualTo("secreto").startsWith("$2");
    }

    @Test
    void emailRepetidoEnParaleloDevuelveVacio() {
        when(repository.findByEmail("a@b.cl")).thenReturn(Optional.empty());
        when(repository.save(any(Usuario.class)))
                .thenThrow(new org.springframework.dao.DataIntegrityViolationException("email unico"));

        assertThat(service.registrar(new RegistroRequest("Ana", "a@b.cl", "x"))).isEmpty();
    }

    @Test
    void loginCredencialesInvalidasDevuelveVacio() {
        Usuario u = new Usuario();
        u.setPassword(new BCryptPasswordEncoder().encode("correcta"));
        when(repository.findByEmail("a@b.cl")).thenReturn(Optional.of(u));

        assertThat(service.login("a@b.cl", "mala")).isEmpty();
    }

    @Test
    void loginSinPasswordGuardadaNoRevienta() {
        when(repository.findByEmail("a@b.cl")).thenReturn(Optional.of(new Usuario()));

        assertThat(service.login("a@b.cl", "x")).isEmpty();
    }

    @Test
    void loginOkDevuelveToken() {
        Usuario u = new Usuario();
        u.setId(2L);
        u.setNombre("Luis");
        u.setRol("CONDUCTOR");
        u.setPassword(new BCryptPasswordEncoder().encode("ok"));
        when(repository.findByEmail("l@b.cl")).thenReturn(Optional.of(u));
        when(jwtService.generarToken(u)).thenReturn("tok");

        var r = service.login("l@b.cl", "ok");

        assertThat(r).isPresent();
        assertThat(r.get().token()).isEqualTo("tok");
        assertThat(r.get().rol()).isEqualTo("CONDUCTOR");
        assertThat(r.get().id()).isEqualTo(2L);
    }
}
