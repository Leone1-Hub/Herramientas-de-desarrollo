package com.tienda.Service;

import com.tienda.dto.UsuarioDtos.UsuarioRequest;
import com.tienda.model.Usuario;
import com.tienda.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class UsuarioService {

    private static final String FORMATO_EMAIL = "^[\\w.+-]++@[\\w-]++(?:\\.[\\w-]++)++$";
    private static final String ADMINISTRADOR = "ADMINISTRADOR";
    private static final String CAJERO = "CAJERO";

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public Usuario registrar(Usuario usuario) {
        return crear(usuario, CAJERO);
    }

    public Usuario crear(Usuario usuario, String rol) {
        usuario.setIdUsuario(null);
        validarDatos(usuario);

        if (usuarioRepository.existsByUsername(usuario.getUsername())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El nombre de usuario ya está registrado.");
        }
        if (usuarioRepository.existsByEmail(usuario.getEmail())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El correo electrónico ya está registrado.");
        }

        usuario.setRol(validarRol(rol));
        usuario.setPassword(passwordEncoder.encode(usuario.getPassword()));
        usuario.setEstado(true);

        return usuarioRepository.save(usuario);
    }

    public List<Usuario> listar() {
        return usuarioRepository.findAll();
    }

    public Usuario buscar(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario con id " + id + " no existe"));
    }

    public Usuario actualizar(Long id, UsuarioRequest datos) {
        Usuario usuario = buscar(id);
        if (esVacio(datos.nombre())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El nombre es obligatorio.");
        }
        validarEmail(datos.email());
        String email = datos.email().trim();
        if (usuarioRepository.existsByEmailAndIdUsuarioNot(email, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El correo electrónico ya está registrado.");
        }
        String rol = datos.rol() == null ? usuario.getRol() : validarRol(datos.rol());
        if (!esVacio(datos.password())) {
            validarPassword(datos.password());
        }
        if (!rol.equals(usuario.getRol()) || Boolean.FALSE.equals(datos.estado())) {
            protegerUnicoAdministrador(usuario);
        }
        usuario.setRol(rol);
        if (datos.estado() != null) {
            usuario.setEstado(datos.estado());
        }
        if (!esVacio(datos.password())) {
            usuario.setPassword(passwordEncoder.encode(datos.password()));
        }
        usuario.setNombre(datos.nombre().trim());
        usuario.setTelefono(datos.telefono());
        usuario.setEmail(email);
        return usuarioRepository.save(usuario);
    }

    public void eliminar(Long id) {
        protegerUnicoAdministrador(buscar(id));
        usuarioRepository.deleteById(id);
    }

    public Usuario perfil(String username) {
        return usuarioRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El usuario no existe."));
    }

    public void cambiarPassword(String username, String actual, String nueva) {
        Usuario usuario = perfil(username);
        if (esVacio(actual) || !passwordEncoder.matches(actual, usuario.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña actual es incorrecta.");
        }
        validarPassword(nueva);
        if (passwordEncoder.matches(nueva, usuario.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La nueva contraseña debe ser distinta de la actual.");
        }
        usuario.setPassword(passwordEncoder.encode(nueva));
        usuarioRepository.save(usuario);
    }

    private void protegerUnicoAdministrador(Usuario usuario) {
        if (ADMINISTRADOR.equals(usuario.getRol()) && Boolean.TRUE.equals(usuario.getEstado())
                && usuarioRepository.countByRolAndEstado(ADMINISTRADOR, true) <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No se puede dejar el sistema sin un administrador activo.");
        }
    }

    private static String validarRol(String rol) {
        String limpio = esVacio(rol) ? CAJERO : rol.trim().toUpperCase();
        if (!limpio.equals(ADMINISTRADOR) && !limpio.equals(CAJERO)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rol inválido. Solo se permite ADMINISTRADOR o CAJERO.");
        }
        return limpio;
    }

    private void validarDatos(Usuario usuario) {
        if (esVacio(usuario.getUsername())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El nombre de usuario es obligatorio.");
        }
        usuario.setUsername(usuario.getUsername().trim());
        if (usuario.getUsername().length() < 3 || usuario.getUsername().length() > 50) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El nombre de usuario debe tener entre 3 y 50 caracteres.");
        }
        validarPassword(usuario.getPassword());
        if (esVacio(usuario.getNombre())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El nombre es obligatorio.");
        }
        validarEmail(usuario.getEmail());
        usuario.setEmail(usuario.getEmail().trim());
    }

    private static void validarPassword(String password) {
        if (esVacio(password) || password.length() < 6) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña es obligatoria y debe tener al menos 6 caracteres.");
        }
    }

    private static void validarEmail(String email) {
        if (esVacio(email) || !email.trim().matches(FORMATO_EMAIL)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El correo electrónico no tiene un formato válido.");
        }
    }

    private static boolean esVacio(String valor) {
        return valor == null || valor.isBlank();
    }

    public Optional<Usuario> autenticar(String username, String rawPassword) {
        Optional<Usuario> usuarioOpt = usuarioRepository.findByUsername(username);

        if (usuarioOpt.isPresent()) {
            Usuario usuario = usuarioOpt.get();
            if (Boolean.TRUE.equals(usuario.getEstado()) && passwordEncoder.matches(rawPassword, usuario.getPassword())) {
                return Optional.of(usuario);
            }
        }
        return Optional.empty();
    }
}
