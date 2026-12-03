package com.tienda.controller;

import com.tienda.Service.UsuarioService;
import com.tienda.dto.UsuarioDtos.UsuarioRequest;
import com.tienda.dto.UsuarioDtos.UsuarioResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping({"/api/usuarios", "/api/v1/usuarios"})
@RequiredArgsConstructor
public class UsuarioAdminController {

    private final UsuarioService usuarioService;

    @GetMapping
    public List<UsuarioResponse> listar() {
        return usuarioService.listar().stream().map(UsuarioResponse::desde).toList();
    }

    @GetMapping("/{id}")
    public UsuarioResponse buscar(@PathVariable Long id) {
        return UsuarioResponse.desde(usuarioService.buscar(id));
    }

    @PostMapping
    public ResponseEntity<UsuarioResponse> crear(@RequestBody UsuarioRequest peticion) {
        UsuarioResponse nuevo = UsuarioResponse.desde(usuarioService.crear(peticion.aEntidad(), peticion.rol()));
        return ResponseEntity.created(URI.create("/api/v1/usuarios/" + nuevo.id())).body(nuevo);
    }

    @PutMapping("/{id}")
    public UsuarioResponse actualizar(@PathVariable Long id, @RequestBody UsuarioRequest peticion) {
        return UsuarioResponse.desde(usuarioService.actualizar(id, peticion));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) {
        usuarioService.eliminar(id);
    }
}
