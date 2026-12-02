package com.tienda.Service;

import com.tienda.model.Categoria;
import com.tienda.repository.CategoriaRepository;
import com.tienda.repository.ProductoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CategoriaServiceTest {

    @Mock private CategoriaRepository categoriaRepository;
    @Mock private ProductoRepository productoRepository;
    @InjectMocks private CategoriaService service;

    private static HttpStatus estado(Throwable e) {
        return (HttpStatus) ((ResponseStatusException) e).getStatusCode();
    }

    @Test
    void guardar_recortaEspaciosYGuarda() {
        when(categoriaRepository.existsByNombreIgnoreCase("Abarrotes")).thenReturn(false);
        when(categoriaRepository.save(any(Categoria.class))).thenAnswer(inv -> inv.getArgument(0));

        Categoria c = service.guardarCategoria(new Categoria("  Abarrotes  ", "Secos"));

        assertThat(c.getNombre()).isEqualTo("Abarrotes");
        assertThat(c.getId()).isNull();
    }

    @Test
    void guardar_nombreDuplicado_409() {
        when(categoriaRepository.existsByNombreIgnoreCase("Lácteos")).thenReturn(true);

        assertThatThrownBy(() -> service.guardarCategoria(new Categoria("Lácteos", null)))
                .satisfies(e -> assertThat(estado(e)).isEqualTo(HttpStatus.CONFLICT));
        verify(categoriaRepository, never()).save(any());
    }

    @Test
    void guardar_sinNombre_400() {
        assertThatThrownBy(() -> service.guardarCategoria(new Categoria(null, "x")))
                .satisfies(e -> assertThat(estado(e)).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void guardar_nombreDeMasDe50Caracteres_400() {
        assertThatThrownBy(() -> service.guardarCategoria(new Categoria("x".repeat(51), null)))
                .hasMessageContaining("50 caracteres");
    }

    @Test
    void guardar_descripcionDeMasDe150Caracteres_400() {
        assertThatThrownBy(() -> service.guardarCategoria(new Categoria("Bebidas", "x".repeat(151))))
                .hasMessageContaining("150 caracteres");
    }

    @Test
    void actualizar_inexistente_devuelveNull() {
        when(categoriaRepository.findById(9L)).thenReturn(Optional.empty());

        assertThat(service.actualizarCategoria(9L, new Categoria("Bebidas", null))).isNull();
    }

    @Test
    void actualizar_nombreDeOtraCategoria_409() {
        when(categoriaRepository.findById(1L)).thenReturn(Optional.of(new Categoria("Bebidas", null)));
        when(categoriaRepository.existsByNombreIgnoreCaseAndIdNot("Lácteos", 1L)).thenReturn(true);

        assertThatThrownBy(() -> service.actualizarCategoria(1L, new Categoria("Lácteos", null)))
                .satisfies(e -> assertThat(estado(e)).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void actualizar_modificaNombreYDescripcion() {
        Categoria actual = new Categoria("Bebidas", "Gaseosas");
        when(categoriaRepository.findById(1L)).thenReturn(Optional.of(actual));
        when(categoriaRepository.existsByNombreIgnoreCaseAndIdNot("Bebidas", 1L)).thenReturn(false);
        when(categoriaRepository.save(actual)).thenReturn(actual);

        Categoria r = service.actualizarCategoria(1L, new Categoria("Bebidas", "Gaseosas y jugos"));

        assertThat(r.getDescripcion()).isEqualTo("Gaseosas y jugos");
    }

    @Test
    void eliminar_categoriaConProductos_409YNoBorra() {
        when(categoriaRepository.existsById(1L)).thenReturn(true);
        when(productoRepository.existsByCategoria_Id(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.eliminarCategoria(1L))
                .satisfies(e -> assertThat(estado(e)).isEqualTo(HttpStatus.CONFLICT))
                .hasMessageContaining("productos asociados");

        verify(categoriaRepository, never()).deleteById(1L);
        verify(categoriaRepository, never()).flush();
    }

    @Test
    void eliminar_categoriaSinProductos_Borra() {
        when(categoriaRepository.existsById(1L)).thenReturn(true);
        when(productoRepository.existsByCategoria_Id(1L)).thenReturn(false);

        assertThat(service.eliminarCategoria(1L)).isTrue();

        verify(categoriaRepository).deleteById(1L);
        verify(categoriaRepository).flush();
    }

    @Test
    void eliminar_categoriaInexistente_NoBorra() {
        when(categoriaRepository.existsById(9L)).thenReturn(false);

        assertThat(service.eliminarCategoria(9L)).isFalse();

        verifyNoInteractions(productoRepository);
        verify(categoriaRepository, never()).deleteById(9L);
    }
}
