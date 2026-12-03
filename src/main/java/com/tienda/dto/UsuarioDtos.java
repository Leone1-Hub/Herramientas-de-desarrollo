package com.tienda.dto;

import com.tienda.model.Usuario;

public interface UsuarioDtos {

    record UsuarioRequest(String username, String password, String nombre, String telefono, String email, String rol, Boolean estado) {
        public Usuario aEntidad() { return new Usuario(username, password, nombre, telefono, email, rol); }
    }

    record CambioPasswordRequest(String passwordActual, String passwordNueva) {
    }

    record UsuarioResponse(Long id, String username, String nombre, String telefono, String email, String rol, Boolean estado) {
        public static UsuarioResponse desde(Usuario u) {
            return new UsuarioResponse(u.getIdUsuario(), u.getUsername(), u.getNombre(), u.getTelefono(), u.getEmail(), u.getRol(), u.getEstado());
        }
    }
}
