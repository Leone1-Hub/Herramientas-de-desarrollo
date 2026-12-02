package com.tienda.integracion;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class CatalogoIntegracionTest {

    private static final RequestPostProcessor ADMIN = jwt().authorities(
            new SimpleGrantedAuthority("ROLE_ADMINISTRADOR")
    );

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    private long crear(String ruta, String body) throws Exception {
        String respuesta = mvc.perform(post(ruta).with(ADMIN)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(respuesta).get("id").asLong();
    }

    @Test
    void productos_crudCompletoYRelacionConCategoria() throws Exception {
        long categoriaId = crear(
                "/api/categorias",
                "{\"nombre\":\"Panadería integración\",\"descripcion\":\"Panificados\"}"
        );

        long productoId = crear(
                "/api/productos",
                "{\"nombre\":\"Pan de molde\",\"categoriaId\":" + categoriaId
                        + ",\"precio\":8.90,\"stock\":25}"
        );

        mvc.perform(get("/api/productos").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        mvc.perform(get("/api/productos/" + productoId).with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Pan de molde"))
                .andExpect(jsonPath("$.categoriaId").value((int) categoriaId))
                .andExpect(jsonPath("$.categoria").value("Panadería integración"));

        mvc.perform(put("/api/productos/" + productoId).with(ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Pan de molde\",\"categoriaId\":" + categoriaId
                                + ",\"precio\":9.50,\"stock\":30}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.precio").value(9.5))
                .andExpect(jsonPath("$.categoriaId").value((int) categoriaId));

        mvc.perform(post("/api/productos").with(ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Producto inválido\",\"categoriaId\":999999,\"precio\":1,\"stock\":1}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("categoría")));

        mvc.perform(post("/api/productos").with(ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Producto sin categoría\",\"precio\":1,\"stock\":1}"))
                .andExpect(status().isBadRequest());

        // La categoría no se puede borrar mientras el producto siga asociado.
        mvc.perform(delete("/api/categorias/" + categoriaId).with(ADMIN))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("productos asociados")));

        mvc.perform(delete("/api/productos/" + productoId).with(ADMIN))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/productos/" + productoId).with(ADMIN))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/productos/" + productoId).with(ADMIN))
                .andExpect(status().isNotFound());

        // Una vez eliminado el producto, la categoría ya puede eliminarse.
        mvc.perform(delete("/api/categorias/" + categoriaId).with(ADMIN))
                .andExpect(status().isNoContent());
    }

    @Test
    void clientes_crudCompletoYDniDuplicado() throws Exception {
        long id = crear("/api/clientes", "{\"nombre\":\"Luis\",\"apellido\":\"Ramos\",\"dni\":\"70999888\"}");

        mvc.perform(get("/api/clientes").with(ADMIN)).andExpect(status().isOk());
        mvc.perform(get("/api/clientes/" + id).with(ADMIN)).andExpect(jsonPath("$.dni").value("70999888"));
        mvc.perform(post("/api/clientes").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Otro\",\"dni\":\"70999888\"}"))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/clientes/" + id).with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Luis\",\"apellido\":\"Ramos Díaz\",\"dni\":\"70999888\"}"))
                .andExpect(jsonPath("$.apellido").value("Ramos Díaz"));
        mvc.perform(delete("/api/clientes/" + id).with(ADMIN)).andExpect(status().isNoContent());
        mvc.perform(get("/api/clientes/" + id).with(ADMIN)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Cliente con id " + id + " no existe"));
    }

    @Test
    void categorias_crudCompletoYNombreDuplicado() throws Exception {
        long id = crear("/api/categorias", "{\"nombre\":\"Golosinas test\",\"descripcion\":\"Dulces\"}");

        mvc.perform(get("/api/categorias").with(ADMIN)).andExpect(status().isOk());
        mvc.perform(get("/api/categorias/" + id).with(ADMIN)).andExpect(status().isOk());
        mvc.perform(post("/api/categorias").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"golosinas TEST\"}"))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/categorias/" + id).with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Golosinas test\",\"descripcion\":\"Dulces y chocolates\"}"))
                .andExpect(jsonPath("$.descripcion").value("Dulces y chocolates"));
        mvc.perform(put("/api/categorias/999999").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Nada\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").exists());
        mvc.perform(get("/api/categorias/999999").with(ADMIN)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("La categoría con ID 999999 no existe."));
        mvc.perform(delete("/api/categorias/" + id).with(ADMIN)).andExpect(status().isNoContent());
        mvc.perform(delete("/api/categorias/" + id).with(ADMIN)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").exists());
    }
}
