package com.tienda.controller;

import com.tienda.Service.ProductoService;
import com.tienda.dto.Peticiones.ProductoRequest;
import com.tienda.dto.ProductoResponse;
import com.tienda.model.Producto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping({"/api/productos", "/api/v1/productos"})
@RequiredArgsConstructor
public class ProductoController {

    private final ProductoService productoService;

    @GetMapping
    public ResponseEntity<List<ProductoResponse>> listarProductos() {
        List<ProductoResponse> respuesta = productoService.listarProductos().stream()
                .map(ProductoResponse::desde)
                .toList();
        return ResponseEntity.ok(respuesta);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductoResponse> obtenerProducto(@PathVariable("id") Long id) {
        return ResponseEntity.ok(ProductoResponse.desde(productoService.obtenerProductoPorId(id)));
    }

    @PostMapping
    public ResponseEntity<ProductoResponse> crearProducto(@RequestBody ProductoRequest request) {
        Producto nuevoProducto = productoService.crearProducto(request.aEntidad(), request.categoriaId());
        return ResponseEntity.created(URI.create("/api/v1/productos/" + nuevoProducto.getId()))
                .body(ProductoResponse.desde(nuevoProducto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProductoResponse> actualizarProducto(
            @PathVariable("id") Long id,
            @RequestBody ProductoRequest request) {
        Producto actualizado = productoService.actualizarProducto(
                id, request.aEntidad(), request.categoriaId()
        );
        return ResponseEntity.ok(ProductoResponse.desde(actualizado));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminarProducto(@PathVariable("id") Long id) {
        productoService.eliminarProducto(id);
        return ResponseEntity.noContent().build();
    }
}
