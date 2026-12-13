package com.pasteleriamilsabores.pasteleria.api.controller;

import com.pasteleriamilsabores.pasteleria.api.dto.UsuarioDTO;
import com.pasteleriamilsabores.pasteleria.api.dto.UsuarioRequest;
import com.pasteleriamilsabores.pasteleria.api.exception.ErrorApi;
import com.pasteleriamilsabores.pasteleria.api.model.Rol;
import com.pasteleriamilsabores.pasteleria.api.service.UsuarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * CRUD de usuarios. Todas las rutas son solo para ADMINISTRADOR (regla en SecurityConfig).
 * S4-03: cada operación documenta en Swagger sus respuestas reales, con el formato ErrorApi.
 * Todas pueden responder 401 (sin token o token inválido) y 403 (rol distinto de ADMINISTRADOR).
 */
@RestController
@RequestMapping("/api/v1/usuarios")
@Tag(name = "Usuarios", description = "CRUD de usuarios (solo ADMINISTRADOR)")
public class UsuarioController {

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @GetMapping
    @Operation(summary = "Listar usuarios",
            description = "Lista todos los usuarios ordenados por nombre. "
                    + "Filtro opcional ?rol=ADMINISTRADOR, VENDEDOR o CLIENTE.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de usuarios (sin contraseñas)",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = UsuarioDTO.class)))),
            @ApiResponse(responseCode = "400", description = "El rol del filtro no existe",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class))),
            @ApiResponse(responseCode = "401", description = "Sin token o con un token vencido o inválido",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class))),
            @ApiResponse(responseCode = "403", description = "El usuario no es ADMINISTRADOR",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = "{\"status\":403,"
                                    + "\"mensaje\":\"No tienes permiso para realizar esta acción\",\"campos\":{}}")))
    })
    public List<UsuarioDTO> listar(@RequestParam(required = false) Rol rol) {
        return usuarioService.listar(rol);
    }

    @GetMapping("/{run}")
    @Operation(summary = "Ver un usuario", description = "Busca por RUN, sin puntos ni guion (ej: 19011022K).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Usuario encontrado",
                    content = @Content(schema = @Schema(implementation = UsuarioDTO.class))),
            @ApiResponse(responseCode = "401", description = "Sin token o con un token vencido o inválido",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class))),
            @ApiResponse(responseCode = "403", description = "El usuario no es ADMINISTRADOR",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class))),
            @ApiResponse(responseCode = "404", description = "No existe un usuario con ese RUN",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = "{\"status\":404,"
                                    + "\"mensaje\":\"Usuario no encontrado\",\"campos\":{}}")))
    })
    public UsuarioDTO obtener(@PathVariable String run) {
        return usuarioService.obtener(run);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear usuario",
            description = "Crea un usuario con cualquier rol. La contraseña es obligatoria y se guarda con BCrypt.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Usuario creado",
                    content = @Content(schema = @Schema(implementation = UsuarioDTO.class))),
            @ApiResponse(responseCode = "400", description = "Datos inválidos: un mensaje por campo en 'campos'",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = "{\"status\":400,"
                                    + "\"mensaje\":\"Revisa los datos marcados\","
                                    + "\"campos\":{\"contrasena\":\"La contraseña es obligatoria.\"}}"))),
            @ApiResponse(responseCode = "401", description = "Sin token o con un token vencido o inválido",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class))),
            @ApiResponse(responseCode = "403", description = "El usuario no es ADMINISTRADOR",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class))),
            @ApiResponse(responseCode = "409", description = "El RUN o el correo ya están registrados",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class)))
    })
    public UsuarioDTO crear(@Valid @RequestBody UsuarioRequest datos) {
        return usuarioService.crear(datos);
    }

    @PutMapping("/{run}")
    @Operation(summary = "Editar usuario",
            description = "El RUN no cambia. Si la contraseña viene vacía se mantiene la actual.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Usuario actualizado",
                    content = @Content(schema = @Schema(implementation = UsuarioDTO.class))),
            @ApiResponse(responseCode = "400", description = "Datos inválidos: un mensaje por campo en 'campos'",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class))),
            @ApiResponse(responseCode = "401", description = "Sin token o con un token vencido o inválido",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class))),
            @ApiResponse(responseCode = "403", description = "El usuario no es ADMINISTRADOR",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class))),
            @ApiResponse(responseCode = "404", description = "No existe un usuario con ese RUN",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class))),
            @ApiResponse(responseCode = "409", description = "El correo pertenece a otro usuario",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class)))
    })
    public UsuarioDTO actualizar(@PathVariable String run, @Valid @RequestBody UsuarioRequest datos) {
        return usuarioService.actualizar(run, datos);
    }

    @DeleteMapping("/{run}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Eliminar usuario",
            description = "Elimina al usuario y revoca sus sesiones. No se puede eliminar la propia cuenta "
                    + "ni a un usuario con boletas.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Usuario eliminado"),
            @ApiResponse(responseCode = "401", description = "Sin token o con un token vencido o inválido",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class))),
            @ApiResponse(responseCode = "403", description = "El usuario no es ADMINISTRADOR",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class))),
            @ApiResponse(responseCode = "404", description = "No existe un usuario con ese RUN",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class))),
            @ApiResponse(responseCode = "409", description = "Es la propia cuenta o el usuario tiene boletas",
                    content = @Content(schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = "{\"status\":409,"
                                    + "\"mensaje\":\"No puedes eliminar tu propia cuenta.\",\"campos\":{}}")))
    })
    public void eliminar(@PathVariable String run, Authentication autenticacion) {
        usuarioService.eliminar(run, autenticacion.getName());
    }
}