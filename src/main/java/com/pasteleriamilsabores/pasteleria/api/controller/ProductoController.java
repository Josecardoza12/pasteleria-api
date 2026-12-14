
package com.pasteleriamilsabores.pasteleria.api.controller;

import com.pasteleriamilsabores.pasteleria.api.dto.ProductoDTO;
import com.pasteleriamilsabores.pasteleria.api.dto.ProductoRequest;
import com.pasteleriamilsabores.pasteleria.api.exception.ErrorApi;
import com.pasteleriamilsabores.pasteleria.api.service.ProductoService;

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
 * CRUD de productos.
 * Consultas públicas, stock crítico para administradores
 * y vendedores, y modificaciones solo para administradores.
 *
 * C4-04: documentación de respuestas y errores en Swagger.
 */
@RestController
@RequestMapping("/api/v1/productos")
@Tag(name = "Productos", description = "CRUD y consultas de productos")
public class ProductoController {

    private final ProductoService productoService;

    public ProductoController(ProductoService productoService) {
        this.productoService = productoService;
    }

    // LISTAR PRODUCTOS

    @GetMapping
    @SecurityRequirements
    @Operation(summary = "Listar productos",
            description = "Consulta pública. Lista todos los productos o filtra por el identificador de una categoría. Si no existen coincidencias, devuelve una lista vacía.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Listado de productos obtenido correctamente",
                    content = @Content(mediaType = "application/json",
                            array = @ArraySchema(schema = @Schema(implementation = ProductoDTO.class))))
    })
    public List<ProductoDTO> listar(@RequestParam(required = false) String categoria) {
        if (categoria != null && !categoria.isBlank()) {
            return productoService.listarPorCategoria(categoria);
        }
        return productoService.listar();
    }

    // CONSULTAR STOCK CRÍTICO

    @GetMapping("/stock-critico")
    @Operation(summary = "Productos con stock crítico",
            description = "Solo ADMINISTRADOR y VENDEDOR. Lista productos cuyo stock es menor o igual al stock crítico.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Listado de productos con stock crítico",
                    content = @Content(mediaType = "application/json",
                            array = @ArraySchema(schema = @Schema(implementation = ProductoDTO.class)))),
            @ApiResponse(responseCode = "401", description = "Sin sesión o token JWT inválido",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 401, "mensaje": "Debes iniciar sesión para acceder a este recurso", "campos": {}}
                                    """))),
            @ApiResponse(responseCode = "403", description = "El usuario no tiene un rol autorizado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 403, "mensaje": "No tienes permiso para realizar esta acción", "campos": {}}
                                    """)))
    })
    public List<ProductoDTO> stockCritico() {
        return productoService.listarStockCritico();
    }

    // BUSCAR PRODUCTO POR CÓDIGO

    @GetMapping("/codigo/{codigo}")
    @SecurityRequirements
    @Operation(summary = "Buscar por código",
            description = "Consulta pública. Busca un producto utilizando su código único.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Producto encontrado correctamente",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ProductoDTO.class))),
            @ApiResponse(responseCode = "404", description = "No existe un producto con ese código",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 404, "mensaje": "Producto no encontrado.", "campos": {}}
                                    """)))
    })
    public ProductoDTO obtenerPorCodigo(@PathVariable String codigo) {
        return productoService.obtenerPorCodigo(codigo);
    }

    // BUSCAR PRODUCTO POR ID

    @GetMapping("/{id}")
    @SecurityRequirements
    @Operation(summary = "Ver producto",
            description = "Consulta pública. Busca un producto mediante su identificador numérico.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Producto encontrado correctamente",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ProductoDTO.class))),
            @ApiResponse(responseCode = "400", description = "El identificador no tiene un formato numérico válido",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 400, "mensaje": "El valor 'abc' no es válido para 'id'", "campos": {}}
                                    """))),
            @ApiResponse(responseCode = "404", description = "Producto no encontrado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 404, "mensaje": "Producto no encontrado.", "campos": {}}
                                    """)))
    })
    public ProductoDTO obtener(@PathVariable Long id) {
        return productoService.obtener(id);
    }

    // CREAR PRODUCTO

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear producto",
            description = "Solo ADMINISTRADOR. Registra un producto con código único, nombre, precio, stock, stock crítico y una categoría existente.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Producto creado correctamente",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ProductoDTO.class))),
            @ApiResponse(responseCode = "400", description = "JSON inválido o errores de validación",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 400, "mensaje": "Revisa los datos marcados",
                                     "campos": {"precio": "El precio debe ser mayor a cero."}}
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
            @ApiResponse(responseCode = "404", description = "La categoría indicada no existe",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 404, "mensaje": "Categoría no encontrada.", "campos": {}}
                                    """))),
            @ApiResponse(responseCode = "409", description = "Código de producto duplicado o conflicto de integridad",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 409, "mensaje": "El código del producto ya está registrado.", "campos": {}}
                                    """)))
    })
    public ProductoDTO crear(@Valid @RequestBody ProductoRequest datos) {
        return productoService.crear(datos);
    }

    // ACTUALIZAR PRODUCTO

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar producto",
            description = "Solo ADMINISTRADOR. Actualiza un producto existente. Si no se envía la descripción o la imagen, se conservan los valores anteriores.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Producto actualizado correctamente",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ProductoDTO.class))),
            @ApiResponse(responseCode = "400", description = "Identificador inválido, JSON incorrecto o errores de validación",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 400, "mensaje": "Revisa los datos marcados",
                                     "campos": {"stock": "El stock no puede ser negativo."}}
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
            @ApiResponse(responseCode = "404", description = "El producto o la categoría no existen",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = {
                                    @ExampleObject(name = "Producto inexistente", value = """
                                            {"status": 404, "mensaje": "Producto no encontrado.", "campos": {}}
                                            """),
                                    @ExampleObject(name = "Categoría inexistente", value = """
                                            {"status": 404, "mensaje": "Categoría no encontrada.", "campos": {}}
                                            """)
                            })),
            @ApiResponse(responseCode = "409", description = "El código pertenece a otro producto o existe un conflicto de integridad",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 409, "mensaje": "El código del producto ya está registrado.", "campos": {}}
                                    """)))
    })
    public ProductoDTO actualizar(@PathVariable Long id, @Valid @RequestBody ProductoRequest datos) {
        return productoService.actualizar(id, datos);
    }

    // ELIMINAR PRODUCTO

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Eliminar producto",
            description = "Solo ADMINISTRADOR. Elimina un producto existente si las restricciones de integridad lo permiten.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Producto eliminado correctamente, sin contenido",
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
            @ApiResponse(responseCode = "404", description = "Producto no encontrado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 404, "mensaje": "Producto no encontrado.", "campos": {}}
                                    """))),
            @ApiResponse(responseCode = "409", description = "El registro tiene datos asociados que impiden su eliminación",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 409, "mensaje": "No se puede completar la operación porque el registro tiene datos asociados.", "campos": {}}
                                    """)))
    })
    public void eliminar(@PathVariable Long id) {
        productoService.eliminar(id);
    }
}
