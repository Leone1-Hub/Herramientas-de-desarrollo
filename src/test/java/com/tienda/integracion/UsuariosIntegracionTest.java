package com.tienda.integracion;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class UsuariosIntegracionTest {

    private static final String AUTH = "Authorization";
    private static final MediaType JSON = MediaType.APPLICATION_JSON;

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    private String credenciales(String username, String password) {
        return "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
    }

    private String token(String username, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(JSON).content(credenciales(username, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(body).get("accessToken").asText();
    }

    private long crear(String admin, String username, String rol) throws Exception {
        String body = mvc.perform(post("/api/usuarios").header(AUTH, admin).contentType(JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"Clave123\",\"nombre\":\"Usuario Prueba\","
                                + "\"email\":\"" + username + "@t.pe\",\"rol\":\"" + rol + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.rol").value(rol))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("id").asLong();
    }

    @Test
    void admin_crudCompleto_sinExponerLaClave() throws Exception {
        String admin = token("admin", "Admin123");
        long id = crear(admin, "crud_user", "CAJERO");

        mvc.perform(get("/api/usuarios").header(AUTH, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.username=='crud_user')]").exists())
                .andExpect(jsonPath("$[*].password").doesNotExist());
        mvc.perform(get("/api/usuarios/" + id).header(AUTH, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("crud_user"))
                .andExpect(jsonPath("$.password").doesNotExist());
        mvc.perform(put("/api/usuarios/" + id).header(AUTH, admin).contentType(JSON)
                        .content("{\"nombre\":\"Nombre Editado\",\"email\":\"crud_user@t.pe\",\"rol\":\"CAJERO\",\"estado\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Nombre Editado"))
                .andExpect(jsonPath("$.estado").value(false));
        mvc.perform(post("/api/auth/login").contentType(JSON).content(credenciales("crud_user", "Clave123")))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/usuarios/" + id).header(AUTH, admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/usuarios/" + id).header(AUTH, admin))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Usuario con id " + id + " no existe"));
    }

    @Test
    void admin_validaYRechazaDuplicados() throws Exception {
        String admin = token("admin", "Admin123");
        long id = crear(admin, "dup_user", "CAJERO");

        mvc.perform(post("/api/usuarios").header(AUTH, admin).contentType(JSON)
                        .content("{\"username\":\"dup_user\",\"password\":\"Clave123\",\"nombre\":\"X\",\"email\":\"otro@t.pe\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/usuarios").header(AUTH, admin).contentType(JSON)
                        .content("{\"username\":\"rol_malo\",\"password\":\"Clave123\",\"nombre\":\"X\",\"email\":\"rm@t.pe\",\"rol\":\"DUEÑO\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/usuarios/999999").header(AUTH, admin).contentType(JSON)
                        .content("{\"nombre\":\"X\",\"email\":\"x@t.pe\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/usuarios/" + id).header(AUTH, admin)).andExpect(status().isNoContent());
    }

    @Test
    void cajero_noAccedeAlCrudDeUsuarios() throws Exception {
        mvc.perform(post("/api/auth/registro").contentType(JSON)
                        .content("{\"username\":\"caja_403\",\"password\":\"Clave123\",\"nombre\":\"Ana\",\"email\":\"caja_403@t.pe\"}"))
                .andExpect(status().isCreated());
        String cajero = token("caja_403", "Clave123");

        mvc.perform(get("/api/usuarios").header(AUTH, cajero)).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/usuarios").header(AUTH, cajero)).andExpect(status().isForbidden());
        mvc.perform(post("/api/usuarios").header(AUTH, cajero).contentType(JSON).content("{}")).andExpect(status().isForbidden());
        mvc.perform(delete("/api/usuarios/1").header(AUTH, cajero)).andExpect(status().isForbidden());
        mvc.perform(get("/api/usuarios")).andExpect(status().isUnauthorized());
    }

    @Test
    void me_devuelveElPerfilDelTokenSinLaClave() throws Exception {
        String admin = token("admin", "Admin123");

        mvc.perform(get("/api/auth/me").header(AUTH, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("admin"))
                .andExpect(jsonPath("$.rol").value("ADMINISTRADOR"))
                .andExpect(jsonPath("$.password").doesNotExist());
        mvc.perform(get("/api/v1/auth/me").header(AUTH, admin)).andExpect(status().isOk());
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void cambiarPassword_flujoCompleto() throws Exception {
        String admin = token("admin", "Admin123");
        long id = crear(admin, "pass_user", "CAJERO");
        String propio = token("pass_user", "Clave123");

        mvc.perform(patch("/api/auth/password").header(AUTH, propio).contentType(JSON)
                        .content("{\"passwordActual\":\"incorrecta\",\"passwordNueva\":\"Nueva4567\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La contraseña actual es incorrecta."));
        mvc.perform(patch("/api/auth/password").header(AUTH, propio).contentType(JSON)
                        .content("{\"passwordActual\":\"Clave123\",\"passwordNueva\":\"123\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/auth/password").header(AUTH, propio).contentType(JSON)
                        .content("{\"passwordActual\":\"Clave123\",\"passwordNueva\":\"Nueva4567\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensaje").value("Contraseña actualizada correctamente"));

        mvc.perform(post("/api/auth/login").contentType(JSON).content(credenciales("pass_user", "Clave123")))
                .andExpect(status().isUnauthorized());
        String nuevo = token("pass_user", "Nueva4567");
        mvc.perform(patch("/api/v1/auth/password").header(AUTH, nuevo).contentType(JSON)
                        .content("{\"passwordActual\":\"Nueva4567\",\"passwordNueva\":\"Final12345\"}"))
                .andExpect(status().isOk());
        mvc.perform(patch("/api/auth/password").contentType(JSON).content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/usuarios/" + id).header(AUTH, admin)).andExpect(status().isNoContent());
    }

    @Test
    void elAdminPuedeCrearOtroAdmin_yElUnicoAdminNoSePuedeEliminar() throws Exception {
        String admin = token("admin", "Admin123");
        long idAdmin = json.readTree(mvc.perform(get("/api/auth/me").header(AUTH, admin))
                .andReturn().getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(delete("/api/usuarios/" + idAdmin).header(AUTH, admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("No se puede dejar el sistema sin un administrador activo."));

        long idExtra = crear(admin, "admin_extra", "ADMINISTRADOR");
        mvc.perform(get("/api/usuarios").header(AUTH, token("admin_extra", "Clave123"))).andExpect(status().isOk());
        mvc.perform(delete("/api/usuarios/" + idExtra).header(AUTH, admin)).andExpect(status().isNoContent());
        token("admin", "Admin123");
    }
}
