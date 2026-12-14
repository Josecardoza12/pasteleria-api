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
class BoletaPagoTest {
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
    void pagoRechazadoNoPersisteCambios() throws Exception {
        String token = token();
        long antes = boletas.count();
        int stock = productos.findByCodigo("TC001").orElseThrow().getStock();
        mvc.perform(post("/api/v1/boletas").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(COMPRA.replace("APROBADO", "RECHAZADO")))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.codigo").value("PAGO_RECHAZADO"));
        assertEquals(antes, boletas.count());
        assertEquals(stock, productos.findByCodigo("TC001").orElseThrow().getStock());
    }

    @Test
    @Transactional
    void pagoAprobadoUsaPrecioDeBaseDeDatosYDescuentaStock() throws Exception {
        String token = token();
        long antes = boletas.count();
        var producto = productos.findByCodigo("TC001").orElseThrow();
        int stock = producto.getStock();
        int precio = producto.getPrecio();
        mvc.perform(post("/api/v1/boletas").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(COMPRA.replace("\"cantidad\":1", "\"cantidad\":1,\"precioUnitario\":1")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(precio));
        em.flush(); em.clear();
        assertEquals(antes + 1, boletas.count());
        assertEquals(stock - 1, productos.findByCodigo("TC001").orElseThrow().getStock());
    }

    @Test
    void resultadoAusenteOInvalidoDevuelve400() throws Exception {
        String token = token();
        for (String cuerpo : new String[]{COMPRA.replace("\"resultadoPago\":\"APROBADO\",", ""),
                COMPRA.replace("APROBADO", "OTRO")}) {
            mvc.perform(post("/api/v1/boletas").header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                    .andExpect(status().isBadRequest());
        }
    }
    @Test
    void j405RechazoYFallaDeStockNoDejanCambiosPersistidos() throws Exception {
        String jwt = token();
        long boletasAntes = boletas.count();
        long detallesAntes = em.createQuery("select count(d) from DetalleBoleta d", Long.class).getSingleResult();
        int stockAntes = productos.findByCodigo("TC001").orElseThrow().getStock();

        mvc.perform(post("/api/v1/boletas")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(COMPRA.replace("APROBADO", "RECHAZADO")))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.codigo").value("PAGO_RECHAZADO"));

        // El primer producto tiene stock, pero el segundo no existe.
        // La petición completa debe fallar sin guardar ninguna de sus líneas.
        String compraInvalida = COMPRA.replace(
                "{\"codigo\":\"TC001\",\"cantidad\":1}",
                "{\"codigo\":\"TC001\",\"cantidad\":1},{\"codigo\":\"NO_EXISTE_J405\",\"cantidad\":1}");
        mvc.perform(post("/api/v1/boletas")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(compraInvalida))
                .andExpect(status().isNotFound());

        assertEquals(boletasAntes, boletas.count(), "No deben crearse boletas ante errores");
        long detallesDespues = em.createQuery("select count(d) from DetalleBoleta d", Long.class).getSingleResult();
        assertEquals(detallesAntes, detallesDespues, "No deben persistirse líneas parciales");
        assertEquals(stockAntes, productos.findByCodigo("TC001").orElseThrow().getStock(),
                "No debe cambiar el inventario ante un rechazo o error posterior");
    }

}
