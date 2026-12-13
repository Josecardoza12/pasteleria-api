package com.pasteleriamilsabores.pasteleria.api.controller;

import com.pasteleriamilsabores.pasteleria.api.dto.*;
import com.pasteleriamilsabores.pasteleria.api.exception.ErrorApi;
import com.pasteleriamilsabores.pasteleria.api.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/**
 * Autenticación con JWT.
 * S4-03: cada operación documenta en Swagger sus respuestas reales, con el formato ErrorApi.
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticación", description = "Login, registro, renovación y cierre de sesión con JWT")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @SecurityRequirements   // ruta pública: sin candado en Swagger
    @Operation(summary = "Iniciar sesión",
            description = "Recibe correo y contraseña. Entrega accessToken (15 min), "
                    + "refreshToken (7 días, un solo uso) y los datos del usuario sin contraseña.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Credenciales correctas",
                    content = @Content(schema = @Schema(implementation = AuthResponse.class))),
            @ApiResponse(responseCode = "400", description = "Faltan el correo o la contraseña",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class))),
            @ApiResponse(responseCode = "401", description = "Correo o contraseña incorrectos",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = "{\"status\":401,"
                                    + "\"mensaje\":\"Correo o contraseña incorrectos\",\"campos\":{}}")))
    })
    public AuthResponse login(@Valid @RequestBody LoginRequest datos) {
        return authService.login(datos);
    }

    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    @SecurityRequirements
    @Operation(summary = "Registrarse como cliente",
            description = "Crea un usuario con rol CLIENTE y lo deja con la sesión iniciada (mismos datos que el login).")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Cliente creado",
                    content = @Content(schema = @Schema(implementation = AuthResponse.class))),
            @ApiResponse(responseCode = "400", description = "Datos inválidos: un mensaje por campo en 'campos'",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = "{\"status\":400,"
                                    + "\"mensaje\":\"Revisa los datos marcados\","
                                    + "\"campos\":{\"run\":\"Ingrese un RUN válido, sin puntos ni guion.\"}}"))),
            @ApiResponse(responseCode = "409", description = "El RUN o el correo ya están registrados",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class)))
    })
    public AuthResponse registrar(@Valid @RequestBody RegistroRequest datos) {
        return authService.registrar(datos);
    }

    @PostMapping("/refresh")
    @SecurityRequirements
    @Operation(summary = "Renovar tokens",
            description = "Recibe el refreshToken y entrega un accessToken y un refreshToken nuevos. "
                    + "Cada refreshToken sirve una sola vez (rotación): al usarlo queda revocado.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Tokens nuevos; el refreshToken enviado ya no sirve",
                    content = @Content(schema = @Schema(implementation = AuthResponse.class))),
            @ApiResponse(responseCode = "400", description = "Falta el refreshToken",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class))),
            @ApiResponse(responseCode = "401",
                    description = "El refreshToken venció, ya se usó, fue revocado o es un access token",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = "{\"status\":401,"
                                    + "\"mensaje\":\"La sesión expiró o el token no es válido\",\"campos\":{}}")))
    })
    public AuthResponse refrescar(@Valid @RequestBody RefreshRequest datos) {
        return authService.refrescar(datos);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @SecurityRequirements
    @Operation(summary = "Cerrar sesión",
            description = "Recibe el refreshToken y lo revoca: ya no se podrá usar para renovar.")
    @ApiResponses({
            @ApiResponse(responseCode = "204",
                    description = "Sesión cerrada (también si el token ya estaba vencido o revocado)"),
            @ApiResponse(responseCode = "400", description = "Falta el refreshToken",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class)))
    })
    public void cerrarSesion(@Valid @RequestBody RefreshRequest datos) {
        authService.cerrarSesion(datos);
    }

    @GetMapping("/me")
    @Operation(summary = "Usuario actual",
            description = "Devuelve los datos del usuario dueño del accessToken. Se usa al recargar la página.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Datos del usuario",
                    content = @Content(schema = @Schema(implementation = UsuarioDTO.class))),
            @ApiResponse(responseCode = "401", description = "Sin token o con un token vencido o inválido",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class)))
    })
    public UsuarioDTO me(Authentication autenticacion) {
        return authService.usuarioActual(autenticacion.getName());
    }
}