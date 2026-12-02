package com.tienda.Service;

import com.tienda.model.Categoria;
import com.tienda.model.Producto;
import com.tienda.repository.CategoriaRepository;
import com.tienda.repository.ProductoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductoServiceTest {

    @Mock private ProductoRepository productoRepository;
    @Mock private CategoriaRepository categoriaRepository;
    @InjectMocks private ProductoService service;

    private static HttpStatus estado(Throwable e) {
        return (HttpStatus) ((ResponseStatusException) e).getStatusCode();
    }

    private static Categoria categoria(long id, String nombre) {
        Categoria categoria = new Categoria(nombre, null);
        categoria.setId(id);
        return categoria;
    }

    @Test
    void listar_devuelveLosProductos() {
        Categoria abarrotes = categoria(1L, "Abarrotes");
        when(productoRepository.findAll()).thenReturn(
                List.of(new Producto("Arroz", abarrotes, new BigDecimal("4.5"), 10))
        );

        assertThat(service.listarProductos()).hasSize(1);
    }

    @Test
    void obtener_inexistente_404() {
        when(productoRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.obtenerProductoPorId(9L))
                .satisfies(e -> assertThat(estado(e)).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void crear_ignoraElIdEnviadoYGuardaConCategoria() {
        Categoria abarrotes = categoria(1L, "Abarrotes");
        Producto producto = new Producto("Pan", null, new BigDecimal("8.9"), 25);
        producto.setId(99L);

        when(categoriaRepository.findById(1L)).thenReturn(Optional.of(abarrotes));
        when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));

        Producto guardado = service.crearProducto(producto, 1L);

        assertThat(guardado.getId()).isNull();
        assertThat(guardado.getCategoria()).isSameAs(abarrotes);
    }

    @Test
    void crear_categoriaInexistente_404() {
        when(categoriaRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.crearProducto(
                new Producto("Pan", null, new BigDecimal("8.9"), 25), 99L
        ))
                .satisfies(e -> assertThat(estado(e)).isEqualTo(HttpStatus.NOT_FOUND))
                .hasMessageContaining("categoría con ID 99");
        verify(productoRepository, never()).save(any());
    }

    @Test
    void crear_sinCategoriaId_400() {
        assertThatThrownBy(() -> service.crearProducto(
                new Producto("Pan", null, new BigDecimal("8.9"), 25), null
        ))
                .satisfies(e -> assertThat(estado(e)).isEqualTo(HttpStatus.BAD_REQUEST))
                .hasMessageContaining("categoría");
    }

    @Test
    void crear_sinNombre_400() {
        assertThatThrownBy(() -> service.crearProducto(new Producto(" ", null, BigDecimal.ONE, 1), 1L))
                .satisfies(e -> assertThat(estado(e)).isEqualTo(HttpStatus.BAD_REQUEST))
                .hasMessageContaining("nombre");
        verify(categoriaRepository, never()).findById(any());
    }

    @Test
    void crear_precioNegativo_400() {
        assertThatThrownBy(() -> service.crearProducto(
                new Producto("Pan", null, new BigDecimal("-1"), 1), 1L
        )).hasMessageContaining("precio");
    }

    @Test
    void crear_sinPrecio_400() {
        assertThatThrownBy(() -> service.crearProducto(new Producto("Pan", null, null, 1), 1L))
                .hasMessageContaining("precio");
    }

    @Test
    void crear_stockNegativo_400() {
        assertThatThrownBy(() -> service.crearProducto(
                new Producto("Pan", null, BigDecimal.ONE, -5), 1L
        )).hasMessageContaining("stock");
        verify(productoRepository, never()).save(any());
    }

    @Test
    void crear_nulo_400() {
        assertThatThrownBy(() -> service.crearProducto(null, 1L))
                .satisfies(e -> assertThat(estado(e)).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void actualizar_modificaLosDatosYLaCategoria() {
        Categoria categoriaAnterior = categoria(1L, "Abarrotes");
        Categoria nuevaCategoria = categoria(2L, "Panadería");
        Producto actual = new Producto("Pan", categoriaAnterior, new BigDecimal("8.9"), 25);

        when(productoRepository.findById(1L)).thenReturn(Optional.of(actual));
        when(categoriaRepository.findById(2L)).thenReturn(Optional.of(nuevaCategoria));
        when(productoRepository.save(actual)).thenReturn(actual);

        Producto actualizado = service.actualizarProducto(
                1L, new Producto("Pan integral", null, new BigDecimal("9.5"), 30), 2L
        );

        assertThat(actualizado.getNombre()).isEqualTo("Pan integral");
        assertThat(actualizado.getCategoria()).isSameAs(nuevaCategoria);
        assertThat(actualizado.getPrecio()).isEqualByComparingTo("9.5");
        assertThat(actualizado.getStock()).isEqualTo(30);
    }

    @Test
    void actualizar_categoriaInexistente_404() {
        Producto actual = new Producto(
                "Pan", categoria(1L, "Abarrotes"), new BigDecimal("8.9"), 25
        );
        when(productoRepository.findById(1L)).thenReturn(Optional.of(actual));
        when(categoriaRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.actualizarProducto(
                1L, new Producto("Pan integral", null, new BigDecimal("9.5"), 30), 99L
        ))
                .satisfies(e -> assertThat(estado(e)).isEqualTo(HttpStatus.NOT_FOUND));
        verify(productoRepository, never()).save(any());
    }

    @Test
    void actualizar_inexistente_404() {
        when(productoRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.actualizarProducto(
                9L, new Producto("Pan", null, BigDecimal.ONE, 1), null
        ))
                .satisfies(e -> assertThat(estado(e)).isEqualTo(HttpStatus.NOT_FOUND));
        verifyNoInteractions(categoriaRepository);
    }

    @Test
    void eliminar_inexistente_404YExistenteBorra() {
        when(productoRepository.existsById(9L)).thenReturn(false);
        when(productoRepository.existsById(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.eliminarProducto(9L))
                .satisfies(e -> assertThat(estado(e)).isEqualTo(HttpStatus.NOT_FOUND));
        service.eliminarProducto(1L);
        verify(productoRepository).deleteById(1L);
    }
}
