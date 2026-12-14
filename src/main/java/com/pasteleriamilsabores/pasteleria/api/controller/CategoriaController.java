
package com.pasteleriamilsabores.pasteleria.api.controller;

import com.pasteleriamilsabores.pasteleria.api.dto.CategoriaRequest;
import com.pasteleriamilsabores.pasteleria.api.exception.ErrorApi;
import com.pasteleriamilsabores.pasteleria.api.model.Categoria;
import com.pasteleriamilsabores.pasteleria.api.service.CategoriaService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * CRUD de categorías.
 * Consultas públicas y modificaciones solo para ADMINISTRADOR.
 *
 * C4-04: documentación de respuestas y errores en Swagger.
 */
@RestController
@RequestMapping("/api/v1/categorias")
@Tag(name = "Categorías", description = "CRUD de categorías de productos")
public class CategoriaController {

    private final CategoriaService categoriaService;

    public CategoriaController(CategoriaService categoriaService) {
        this.categoriaService = categoriaService;
    }

    // LISTAR CATEGORÍAS

    @GetMapping
    @SecurityRequirements
    @Operation(summary = "Listar categorías",
            description = "Consulta pública. Lista todas las categorías disponibles. Si no existen categorías, devuelve una lista vacía.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Listado de categorías obtenido correctamente",
                    content = @Content(mediaType = "application/json",
                            array = @ArraySchema(schema = @Schema(implementation = Categoria.class))))
    })
    public List<Categoria> listar() {
        return categoriaService.listar();
    }

    // CONSULTAR CATEGORÍA POR ID

    @GetMapping("/{id}")
    @SecurityRequirements
    @Operation(summary = "Ver una categoría",
            description = "Consulta pública. Busca una categoría mediante su identificador numérico.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Categoría encontrada correctamente",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = Categoria.class))),
            @ApiResponse(responseCode = "400", description = "Identificador numérico inválido",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 400, "mensaje": "El valor 'abc' no es válido para 'id'", "campos": {}}
                                    """))),
            @ApiResponse(responseCode = "404", description = "La categoría solicitada no existe",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 404, "mensaje": "Categoría no encontrada.", "campos": {}}
                                    """)))
    })
    public Categoria obtener(@PathVariable Long id) {
        return categoriaService.obtener(id);
    }

    // CREAR CATEGORÍA

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear categoría",
            description = "Solo ADMINISTRADOR. Registra una categoría con nombre e identificador únicos. Ambos campos son obligatorios y el nombre no puede superar los 50 caracteres.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Categoría creada correctamente",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = Categoria.class))),
            @ApiResponse(responseCode = "400", description = "JSON inválido o errores de validación",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 400, "mensaje": "Revisa los datos marcados",
                                     "campos": {"slug": "El slug es obligatorio.", "nombre": "El nombre es obligatorio."}}
                                    """))),
            @ApiResponse(responseCode = "401", description = "Sin sesión o token JWT inválido",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 401, "mensaje": "Debes iniciar sesión para acceder a este recurso", "campos": {}}
                                    """))),
            @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos de administrador",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 403, "mensaje": "No tienes permiso para realizar esta acción", "campos": {}}
                                    """))),
            @ApiResponse(responseCode = "409", description = "Nombre o identificador duplicado, o conflicto de integridad",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = {
                                    @ExampleObject(name = "Identificador duplicado", value = """
                                            {"status": 409, "mensaje": "El slug ya está registrado.", "campos": {}}
                                            """),
                                    @ExampleObject(name = "Nombre duplicado", value = """
                                            {"status": 409, "mensaje": "El nombre de la categoría ya existe.", "campos": {}}
                                            """)
                            }))
    })
    public Categoria crear(@Valid @RequestBody CategoriaRequest datos) {
        return categoriaService.crear(datos);
    }

    // ACTUALIZAR CATEGORÍA

    @PutMapping("/{id}")
    @Operation(summary = "Editar categoría",
            description = "Solo ADMINISTRADOR. Actualiza una categoría existente. El nombre y el identificador no pueden pertenecer a otra categoría.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Categoría actualizada correctamente",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = Categoria.class))),
            @ApiResponse(responseCode = "400", description = "Identificador inválido, JSON incorrecto o errores de validación",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 400, "mensaje": "Revisa los datos marcados",
                                     "campos": {"nombre": "El nombre no puede superar los 50 caracteres."}}
                                    """))),
            @ApiResponse(responseCode = "401", description = "Sin sesión o token JWT inválido",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 401, "mensaje": "Debes iniciar sesión para acceder a este recurso", "campos": {}}
                                    """))),
            @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos de administrador",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 403, "mensaje": "No tienes permiso para realizar esta acción", "campos": {}}
                                    """))),
            @ApiResponse(responseCode = "404", description = "La categoría que se desea editar no existe",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 404, "mensaje": "Categoría no encontrada.", "campos": {}}
                                    """))),
            @ApiResponse(responseCode = "409", description = "Nombre o identificador utilizado por otra categoría, o conflicto de integridad",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = {
                                    @ExampleObject(name = "Identificador duplicado", value = """
                                            {"status": 409, "mensaje": "El slug ya está registrado.", "campos": {}}
                                            """),
                                    @ExampleObject(name = "Nombre duplicado", value = """
                                            {"status": 409, "mensaje": "El nombre de la categoría ya existe.", "campos": {}}
                                            """)
                            }))
    })
    public Categoria actualizar(@PathVariable Long id, @Valid @RequestBody CategoriaRequest datos) {
        return categoriaService.actualizar(id, datos);
    }

    // ELIMINAR CATEGORÍA

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Eliminar categoría",
            description = "Solo ADMINISTRADOR. Elimina una categoría existente siempre que no tenga productos asociados.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Categoría eliminada correctamente, sin contenido",
                    content = @Content),
            @ApiResponse(responseCode = "400", description = "Identificador numérico inválido",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 400, "mensaje": "El valor 'abc' no es válido para 'id'", "campos": {}}
                                    """))),
            @ApiResponse(responseCode = "401", description = "Sin sesión o token JWT inválido",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 401, "mensaje": "Debes iniciar sesión para acceder a este recurso", "campos": {}}
                                    """))),
            @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos de administrador",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 403, "mensaje": "No tienes permiso para realizar esta acción", "campos": {}}
                                    """))),
            @ApiResponse(responseCode = "404", description = "La categoría que se desea eliminar no existe",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 404, "mensaje": "Categoría no encontrada.", "campos": {}}
                                    """))),
            @ApiResponse(responseCode = "409", description = "La categoría tiene productos asociados o existe una restricción de integridad",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 409, "mensaje": "No se puede eliminar una categoría que tiene productos asociados.", "campos": {}}
                                    """)))
    })
    public void eliminar(@PathVariable Long id) {
        categoriaService.eliminar(id);
    }
}
