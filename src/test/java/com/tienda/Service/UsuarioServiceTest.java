package com.tienda.Service;

import com.tienda.dto.UsuarioDtos.UsuarioRequest;
import com.tienda.model.Usuario;
import com.tienda.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock private UsuarioRepository repository;
    @Mock private PasswordEncoder passwordEncoder;
    @InjectMocks private UsuarioService service;

    private static Usuario usuario(String username, String password, String email) {
        return new Usuario(username, password, "Ana", null, email, null);
    }

    private static HttpStatus estado(Throwable e) {
        return (HttpStatus) ((ResponseStatusException) e).getStatusCode();
    }

    @Test
    void registrar_ignoraIdYRolEnviadosYCifraLaClave() {
        Usuario u = usuario("cajero1", "Clave123", "c@t.pe");
        u.setIdUsuario(1L);
        u.setRol("ADMINISTRADOR");
        when(passwordEncoder.encode("Clave123")).thenReturn("$hash");
        when(repository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        Usuario r = service.registrar(u);

        assertThat(r.getIdUsuario()).as("no puede sobrescribir otra cuenta").isNull();
        assertThat(r.getRol()).isEqualTo("CAJERO");
        assertThat(r.getPassword()).isEqualTo("$hash");
        assertThat(r.getEstado()).isTrue();
    }

    @Test
    void registrar_usernameRepetido_409() {
        when(repository.existsByUsername("admin")).thenReturn(true);

        assertThatThrownBy(() -> service.registrar(usuario("admin", "Clave123", "a@t.pe")))
                .satisfies(e -> assertThat(estado(e)).isEqualTo(HttpStatus.CONFLICT));
        verify(repository, never()).save(any());
    }

    @Test
    void registrar_emailRepetido_409() {
        when(repository.existsByUsername("nuevo")).thenReturn(false);
        when(repository.existsByEmail("a@t.pe")).thenReturn(true);

        assertThatThrownBy(() -> service.registrar(usuario("nuevo", "Clave123", "a@t.pe")))
                .satisfies(e -> assertThat(estado(e)).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void registrar_validaLosDatos() {
        assertThatThrownBy(() -> service.registrar(usuario(null, "Clave123", "a@t.pe"))).hasMessageContaining("usuario es obligatorio");
        assertThatThrownBy(() -> service.registrar(usuario("ab", "Clave123", "a@t.pe"))).hasMessageContaining("entre 3 y 50");
        assertThatThrownBy(() -> service.registrar(usuario("pepe", "123", "a@t.pe"))).hasMessageContaining("6 caracteres");
        assertThatThrownBy(() -> service.registrar(usuario("pepe", "Clave123", "hola"))).hasMessageContaining("correo");
        assertThatThrownBy(() -> service.registrar(new Usuario("pepe", "Clave123", " ", null, "a@t.pe", null))).hasMessageContaining("nombre");
        verifyNoInteractions(repository);
    }

    @Test
    void autenticar_credencialesCorrectas() {
        Usuario u = usuario("admin", "$hash", "a@t.pe");
        when(repository.findByUsername("admin")).thenReturn(Optional.of(u));
        when(passwordEncoder.matches("Admin123", "$hash")).thenReturn(true);

        assertThat(service.autenticar("admin", "Admin123")).contains(u);
    }

    @Test
    void autenticar_claveIncorrecta() {
        when(repository.findByUsername("admin")).thenReturn(Optional.of(usuario("admin", "$hash", "a@t.pe")));
        when(passwordEncoder.matches("mala", "$hash")).thenReturn(false);

        assertThat(service.autenticar("admin", "mala")).isEmpty();
    }

    @Test
    void autenticar_cuentaInactiva() {
        Usuario u = usuario("admin", "$hash", "a@t.pe");
        u.setEstado(false);
        when(repository.findByUsername("admin")).thenReturn(Optional.of(u));

        assertThat(service.autenticar("admin", "Admin123")).isEmpty();
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void autenticar_usuarioInexistente() {
        when(repository.findByUsername("nadie")).thenReturn(Optional.empty());

        assertThat(service.autenticar("nadie", "x")).isEmpty();
    }

    private static Usuario conRol(String username, String rol) {
        Usuario u = usuario(username, "$hash", username + "@t.pe");
        u.setRol(rol);
        return u;
    }

    private static UsuarioRequest datos(String rol, Boolean estado, String password) {
        return new UsuarioRequest(null, password, "Ana Díaz", "999", "nuevo@t.pe", rol, estado);
    }

    @Test
    void crear_elAdminElige_elRol_yPorDefectoEsCajero() {
        when(passwordEncoder.encode(any())).thenReturn("$hash");
        when(repository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service.crear(usuario("jefe", "Clave123", "j@t.pe"), " administrador ").getRol()).isEqualTo("ADMINISTRADOR");
        assertThat(service.crear(usuario("caja", "Clave123", "c@t.pe"), null).getRol()).isEqualTo("CAJERO");
    }

    @Test
    void crear_rolInvalido_400() {
        assertThatThrownBy(() -> service.crear(usuario("jefe", "Clave123", "j@t.pe"), "DUEÑO"))
                .satisfies(e -> assertThat(estado(e)).isEqualTo(HttpStatus.BAD_REQUEST))
                .hasMessageContaining("Rol inválido");
        verify(repository, never()).save(any());
    }

    @Test
    void buscar_yPerfil_inexistentes_404() {
        when(repository.findById(9L)).thenReturn(Optional.empty());
        when(repository.findByUsername("nadie")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.buscar(9L)).satisfies(e -> assertThat(estado(e)).isEqualTo(HttpStatus.NOT_FOUND));
        assertThatThrownBy(() -> service.perfil("nadie")).satisfies(e -> assertThat(estado(e)).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void actualizar_cambiaLosDatos_yLaClaveSoloSiSeEnvia() {
        Usuario u = conRol("pepe", "CAJERO");
        when(repository.findById(5L)).thenReturn(Optional.of(u));
        when(passwordEncoder.encode("NuevaClave1")).thenReturn("$nueva");
        when(repository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        Usuario r = service.actualizar(5L, datos("ADMINISTRADOR", false, "NuevaClave1"));

        assertThat(r.getNombre()).isEqualTo("Ana Díaz");
        assertThat(r.getEmail()).isEqualTo("nuevo@t.pe");
        assertThat(r.getRol()).isEqualTo("ADMINISTRADOR");
        assertThat(r.getEstado()).isFalse();
        assertThat(r.getPassword()).isEqualTo("$nueva");
        assertThat(r.getUsername()).as("el username no se cambia").isEqualTo("pepe");

        service.actualizar(5L, datos(null, null, null));
        assertThat(u.getPassword()).isEqualTo("$nueva");
    }

    @Test
    void actualizar_validaNombreEmailYClave() {
        when(repository.findById(5L)).thenReturn(Optional.of(conRol("pepe", "CAJERO")));

        assertThatThrownBy(() -> service.actualizar(5L, new UsuarioRequest(null, null, " ", null, "a@t.pe", null, null))).hasMessageContaining("nombre");
        assertThatThrownBy(() -> service.actualizar(5L, new UsuarioRequest(null, null, "Ana", null, "hola", null, null))).hasMessageContaining("correo");
        assertThatThrownBy(() -> service.actualizar(5L, datos(null, null, "123"))).hasMessageContaining("6 caracteres");
        assertThatThrownBy(() -> service.actualizar(5L, datos("DUEÑO", null, null))).hasMessageContaining("Rol inválido");
        verify(repository, never()).save(any());
    }

    @Test
    void actualizar_emailDeOtroUsuario_409() {
        when(repository.findById(5L)).thenReturn(Optional.of(conRol("pepe", "CAJERO")));
        when(repository.existsByEmailAndIdUsuarioNot("nuevo@t.pe", 5L)).thenReturn(true);

        assertThatThrownBy(() -> service.actualizar(5L, datos(null, null, null)))
                .satisfies(e -> assertThat(estado(e)).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void elUnicoAdministradorActivo_noSePuedeDegradarDesactivarNiEliminar() {
        when(repository.findById(1L)).thenAnswer(inv -> Optional.of(conRol("admin", "ADMINISTRADOR")));
        when(repository.countByRolAndEstado("ADMINISTRADOR", true)).thenReturn(1L);

        assertThatThrownBy(() -> service.actualizar(1L, datos("CAJERO", null, null))).hasMessageContaining("administrador activo");
        assertThatThrownBy(() -> service.actualizar(1L, datos(null, false, null))).hasMessageContaining("administrador activo");
        assertThatThrownBy(() -> service.eliminar(1L))
                .satisfies(e -> assertThat(estado(e)).isEqualTo(HttpStatus.CONFLICT));
        verify(repository, never()).save(any());
        verify(repository, never()).deleteById(any());
    }

    @Test
    void eliminar_cajero_oAdminConOtroAdmin_ok() {
        when(repository.findById(2L)).thenReturn(Optional.of(conRol("caja", "CAJERO")));
        when(repository.findById(3L)).thenReturn(Optional.of(conRol("jefe2", "ADMINISTRADOR")));
        when(repository.countByRolAndEstado("ADMINISTRADOR", true)).thenReturn(2L);

        service.eliminar(2L);
        service.eliminar(3L);

        verify(repository).deleteById(2L);
        verify(repository).deleteById(3L);
    }

    @Test
    void cambiarPassword_cifraLaNueva() {
        Usuario u = usuario("pepe", "$viejo", "p@t.pe");
        when(repository.findByUsername("pepe")).thenReturn(Optional.of(u));
        when(passwordEncoder.matches("Vieja123", "$viejo")).thenReturn(true);
        when(passwordEncoder.matches("Nueva456", "$viejo")).thenReturn(false);
        when(passwordEncoder.encode("Nueva456")).thenReturn("$nueva");

        service.cambiarPassword("pepe", "Vieja123", "Nueva456");

        assertThat(u.getPassword()).isEqualTo("$nueva");
        verify(repository).save(u);
    }

    @Test
    void cambiarPassword_rechazaActualIncorrectaNuevaCortaOIgual() {
        Usuario u = usuario("pepe", "$viejo", "p@t.pe");
        when(repository.findByUsername("pepe")).thenReturn(Optional.of(u));
        when(passwordEncoder.matches("mala", "$viejo")).thenReturn(false);
        when(passwordEncoder.matches("Vieja123", "$viejo")).thenReturn(true);

        assertThatThrownBy(() -> service.cambiarPassword("pepe", "mala", "Nueva456")).hasMessageContaining("actual es incorrecta");
        assertThatThrownBy(() -> service.cambiarPassword("pepe", null, "Nueva456")).hasMessageContaining("actual es incorrecta");
        assertThatThrownBy(() -> service.cambiarPassword("pepe", "Vieja123", "123")).hasMessageContaining("6 caracteres");
        assertThatThrownBy(() -> service.cambiarPassword("pepe", "Vieja123", "Vieja123")).hasMessageContaining("distinta");
        verify(repository, never()).save(any());
    }
}
