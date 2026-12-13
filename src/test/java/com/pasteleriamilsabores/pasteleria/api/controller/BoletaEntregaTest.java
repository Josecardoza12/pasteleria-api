package com.pasteleriamilsabores.pasteleria.api.controller;

import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import com.pasteleriamilsabores.pasteleria.api.repository.BoletaRepository;
import com.pasteleriamilsabores.pasteleria.api.repository.ProductoRepository;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class BoletaEntregaTest {
    @Autowired MockMvc mvc;
    @Autowired EntityManager em;
    @Autowired BoletaRepository boletas;
    @Autowired ProductoRepository productos;

    private String token() throws Exception {
        String json = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {"correo":"cliente@gmail.com","contrasena":"cliente123"}
                        """))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.accessToken");
    }

    private static final String COMPRA = """
        {"lineas":[{"codigo":"TC001","cantidad":1}],"cupon":null,"resultadoPago":"APROBADO",
        "entrega":{"destinatario":"Ana Pérez","direccion":"Av. Los Aromos 123",
        "region":"Región Metropolitana de Santiago","comuna":"Melipilla","telefono":"+56912345678"}}
        """;

    @Test
    @Transactional
    void entregaPersisteYNoDependeDelPerfil() throws Exception {
        String token = token();
        String json = mvc.perform(post("/api/v1/boletas").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(COMPRA))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.entrega.comuna").value("Melipilla"))
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(json, "$.id");
        em.flush(); em.clear();
        var boleta = boletas.findById(id.longValue()).orElseThrow();
        assertEquals("Av. Los Aromos 123", boleta.getEntrega().getDireccion());
        boleta.getUsuario().setDireccion("Otra dirección 456");
        em.flush(); em.clear();
        mvc.perform(get("/api/v1/boletas/" + id).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entrega.direccion").value("Av. Los Aromos 123"))
                .andExpect(jsonPath("$.entrega.telefono").value("+56912345678"));
        mvc.perform(get("/api/v1/boletas/mias").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].entrega.destinatario").value("Ana Pérez"));
    }

    @Test
    void entregaInvalidaNoModificaInventarioNiBoletas() throws Exception {
        String token = token();
        long antes = boletas.count();
        int stock = productos.findByCodigo("TC001").orElseThrow().getStock();
        for (String invalida : new String[] {
                "{\"lineas\":[{\"codigo\":\"TC001\",\"cantidad\":1}]}",
                COMPRA.replace("Ana Pérez", ""),
                COMPRA.replace("+56912345678", "abc"),
                COMPRA.replace("Melipilla", "Concepción")
        }) {
            mvc.perform(post("/api/v1/boletas").header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON).content(invalida))
                    .andExpect(status().isBadRequest());
        }
        assertEquals(antes, boletas.count());
        assertEquals(stock, productos.findByCodigo("TC001").orElseThrow().getStock());
    }
}
