package com.tienda.dto;

import com.tienda.model.Producto;

import java.math.BigDecimal;

/*
 * Se conserva "categoria" como nombre para reducir el impacto en clientes
 * existentes y se añade "categoriaId" para exponer la relación persistida.
 */
public record ProductoResponse(
        Long id,
        String nombre,
        Long categoriaId,
        String categoria,
        BigDecimal precio,
        int stock
) {

    public static ProductoResponse desde(Producto producto) {
        return new ProductoResponse(
                producto.getId(),
                producto.getNombre(),
                producto.getCategoria().getId(),
                producto.getCategoria().getNombre(),
                producto.getPrecio(),
                producto.getStock()
        );
    }
}
