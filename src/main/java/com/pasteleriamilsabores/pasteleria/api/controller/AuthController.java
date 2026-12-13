package com.pasteleriamilsabores.pasteleria.api.controller;

import com.pasteleriamilsabores.pasteleria.api.dto.*;
import com.pasteleriamilsabores.pasteleria.api.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticación", description = "Login, registro y renovación de tokens JWT")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @SecurityRequirements   // ruta pública: sin candado en Swagger
    @Operation(summary = "Iniciar sesión",
            description = "Recibe correo y contraseña. Responde 200 con accessToken (15 min), "
                    + "refreshToken (7 días) y los datos del usuario. 401 si las credenciales no son correctas.")
    public AuthResponse login(@Valid @RequestBody LoginRequest datos) {
        return authService.login(datos);
    }

    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    @SecurityRequirements
    @Operation(summary = "Registrarse como cliente",
            description = "Crea un usuario con rol CLIENTE y responde 201 con sus tokens. "
                    + "400 si hay datos inválidos, 409 si el RUN o el correo ya existen.")
    public AuthResponse registrar(@Valid @RequestBody RegistroRequest datos) {
        return authService.registrar(datos);
    }

    @PostMapping("/refresh")
    @SecurityRequirements
    @Operation(summary = "Renovar tokens",
            description = "Recibe el refreshToken y entrega un accessToken y un refreshToken nuevos. "
                    + "Cada refreshToken sirve una sola vez (rotación): al usarlo queda revocado. "
                    + "401 si venció, ya se usó, fue revocado o no es un refresh token.")
    public AuthResponse refrescar(@Valid @RequestBody RefreshRequest datos) {
        return authService.refrescar(datos);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @SecurityRequirements
    @Operation(summary = "Cerrar sesión",
            description = "Recibe el refreshToken y lo revoca: ya no se podrá usar para renovar. "
                    + "Responde 204 siempre, aunque el token ya estuviera vencido o revocado.")
    public void cerrarSesion(@Valid @RequestBody RefreshRequest datos) {
        authService.cerrarSesion(datos);
    }

    @GetMapping("/me")
    @Operation(summary = "Usuario actual",
            description = "Devuelve los datos del usuario dueño del token. 401 sin token o con token inválido.")
    public UsuarioDTO me(Authentication autenticacion) {
        return authService.usuarioActual(autenticacion.getName());
    }
}