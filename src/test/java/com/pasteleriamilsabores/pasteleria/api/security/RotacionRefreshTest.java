package com.pasteleriamilsabores.pasteleria.api.security;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * S4-05: pruebas de punta a punta de la rotación de refresh tokens (S4-02)
 * y del formato de errores y Swagger (S4-03).
 * Levanta la API completa con H2 y las cuentas de DatosIniciales, y hace peticiones HTTP con MockMvc.
 * Los tokens nunca se imprimen: solo se comparan.
 */
@SpringBootTest
@AutoConfigureMockMvc
class RotacionRefreshTest {

    private static final String CLIENTE = "{\"correo\":\"cliente@gmail.com\",\"contrasena\":\"cliente123\"}";

    @Autowired
    private MockMvc mockMvc;

    // ---------- Ayudantes ----------

    /** Inicia sesión como cliente y devuelve el JSON completo de la respuesta. */
    private String login() throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CLIENTE))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private static String refreshDe(String respuesta) {
        return JsonPath.read(respuesta, "$.refreshToken");
    }

    private static String cuerpo(String refreshToken) {
        return "{\"refreshToken\":\"" + refreshToken + "\"}";
    }

    private ResultActions renovar(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(refreshToken)));
    }

    private ResultActions cerrarSesion(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/logout")
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(refreshToken)));
    }

    // ---------- Rotación ----------

    @Test
    @DisplayName("Refresh válido: 200 con un refresh nuevo; el anterior ya no sirve (401) y el nuevo sí")
    void rotacionCompleta() throws Exception {
        String r1 = refreshDe(login());

        String respuesta = renovar(r1)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").exists())
                .andExpect(jsonPath("$.usuario.rol").value("CLIENTE"))
                .andReturn().getResponse().getContentAsString();
        String r2 = refreshDe(respuesta);
        assertNotEquals(r1, r2);

        // Reutilizar el anterior: 401 con el formato ErrorApi
        renovar(r1)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.mensaje").exists())
                .andExpect(jsonPath("$.campos").exists());

        // El nuevo sigue funcionando
        renovar(r2).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Un access token no sirve para renovar: 401")
    void accessTokenNoRenueva() throws Exception {
        String accessToken = JsonPath.read(login(), "$.accessToken");

        renovar(accessToken).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Un token inventado no sirve para renovar: 401")
    void tokenFalsoNoRenueva() throws Exception {
        renovar("esto-no-es-un-jwt").andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Refresh sin el campo refreshToken: 400 con el error bajo el campo")
    void refreshSinCampo() throws Exception {
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.refreshToken").exists());
    }

    @Test
    @DisplayName("Dos renovaciones simultáneas con el mismo token: solo una obtiene tokens nuevos")
    void renovacionesSimultaneas() throws Exception {
        String refresh = refreshDe(login());

        ExecutorService hilos = Executors.newFixedThreadPool(2);
        CountDownLatch largada = new CountDownLatch(1);
        Callable<Integer> intento = () -> {
            largada.await();   // los dos hilos esperan aquí y salen al mismo tiempo
            return renovar(refresh).andReturn().getResponse().getStatus();
        };

        try {
            Future<Integer> primero = hilos.submit(intento);
            Future<Integer> segundo = hilos.submit(intento);
            largada.countDown();

            List<Integer> estados = List.of(
                    primero.get(20, TimeUnit.SECONDS),
                    segundo.get(20, TimeUnit.SECONDS));

            assertEquals(1, Collections.frequency(estados, 200), "Debe haber exactamente un 200: " + estados);
            assertEquals(1, Collections.frequency(estados, 401), "El otro intento debe ser 401: " + estados);
        } finally {
            hilos.shutdownNow();
        }
    }

    // ---------- Cierre de sesión ----------

    @Test
    @DisplayName("Logout: 204 y después ese refresh ya no sirve (401)")
    void logoutRevocaElRefresh() throws Exception {
        String refresh = refreshDe(login());

        cerrarSesion(refresh).andExpect(status().isNoContent());

        renovar(refresh).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Logout con un token inválido o ya revocado también responde 204")
    void logoutSiempre204() throws Exception {
        cerrarSesion("esto-no-es-un-jwt").andExpect(status().isNoContent());

        String refresh = refreshDe(login());
        cerrarSesion(refresh).andExpect(status().isNoContent());
        cerrarSesion(refresh).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Logout no exige access token: es una ruta pública")
    void logoutSinAccessToken() throws Exception {
        // No se envía encabezado Authorization
        cerrarSesion(refreshDe(login())).andExpect(status().isNoContent());
    }

    // ---------- Formato de errores (S4-03) ----------

    @Test
    @DisplayName("401 y 403 responden JSON ErrorApi sin el campo codigo")
    void erroresDeSeguridadConFormatoErrorApi() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.mensaje").exists())
                .andExpect(jsonPath("$.codigo").doesNotExist());

        String accessCliente = JsonPath.read(login(), "$.accessToken");
        mockMvc.perform(get("/api/v1/usuarios").header("Authorization", "Bearer " + accessCliente))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.mensaje").exists())
                .andExpect(jsonPath("$.codigo").doesNotExist());
    }

    // ---------- Swagger (S4-03) ----------

    @Test
    @DisplayName("Swagger documenta el logout y el esquema ErrorApi")
    void swaggerDocumentaLogoutYErrores() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/auth/logout'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/refresh'].post.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/usuarios'].get.responses['403']").exists())
                .andExpect(jsonPath("$.components.schemas.ErrorApi.properties.codigo").exists());
    }
}