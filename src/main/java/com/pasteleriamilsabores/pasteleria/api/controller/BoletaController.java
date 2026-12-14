
package com.pasteleriamilsabores.pasteleria.api.controller;

import com.pasteleriamilsabores.pasteleria.api.dto.BoletaRequest;
import com.pasteleriamilsabores.pasteleria.api.dto.BoletaResponse;
import com.pasteleriamilsabores.pasteleria.api.exception.ErrorApi;
import com.pasteleriamilsabores.pasteleria.api.service.BoletaService;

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
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Gestión de compras y órdenes.
 * Los clientes pueden comprar y consultar sus propias boletas.
 * Administradores y vendedores pueden consultar todas las órdenes.
 *
 * C4-04: documentación de respuestas y errores en Swagger.
 */
@RestController
@RequestMapping("/api/v1/boletas")
@Tag(name = "Boletas", description = "Gestión de compras y órdenes")
public class BoletaController {

    private final BoletaService boletaService;

    public BoletaController(BoletaService boletaService) {
        this.boletaService = boletaService;
    }

    // REGISTRAR UNA COMPRA

    @PostMapping
    @PreAuthorize("hasRole('CLIENTE')")
    @Operation(summary = "Registrar una compra",
            description = "Solo CLIENTE. Registra una compra con productos, cantidades, datos de entrega y resultado del pago simulado. Permite aplicar el cupón FELICES10 para obtener un descuento del 10%. Si el pago es aprobado, se genera la boleta y se actualiza el stock. Si es rechazado, no se crea la boleta ni se modifica el inventario.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Compra registrada correctamente y stock actualizado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = BoletaResponse.class))),
            @ApiResponse(responseCode = "400", description = "JSON inválido, productos o cantidades incorrectos, cupón inválido o errores en los datos de entrega",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = {
                                    @ExampleObject(name = "Datos de entrega inválidos", value = """
                                            {"status": 400, "mensaje": "Revisa los datos marcados",
                                             "campos": {"entrega.comuna": "La comuna no pertenece a la región seleccionada."}}
                                            """),
                                    @ExampleObject(name = "Cupón inválido", value = """
                                            {"status": 400, "mensaje": "El cupón ingresado no es válido.", "campos": {}}
                                            """),
                                    @ExampleObject(name = "Resultado de pago obligatorio", value = """
                                            {"status": 400, "mensaje": "Revisa los datos marcados",
                                             "campos": {"resultadoPago": "El resultado del pago simulado es obligatorio."}}
                                            """)
                            })),
            @ApiResponse(responseCode = "401", description = "Sin sesión, token JWT inválido o usuario autenticado inexistente",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 401, "mensaje": "Debes iniciar sesión para acceder a este recurso", "campos": {}}
                                    """))),
            @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos de cliente",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 403, "mensaje": "No tienes permiso para realizar esta acción", "campos": {}}
                                    """))),
            @ApiResponse(responseCode = "404", description = "Uno de los productos solicitados no existe",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 404, "mensaje": "No existe el producto: TC999", "campos": {}}
                                    """))),
            @ApiResponse(responseCode = "409", description = "Stock insuficiente o conflicto de integridad",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 409, "mensaje": "No hay stock suficiente de «Torta Cuadrada de Chocolate»: quedan 2 unidades.", "campos": {}}
                                    """))),
            @ApiResponse(responseCode = "422", description = "El pago simulado fue rechazado. No se genera una boleta ni se modifica el stock",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 422, "mensaje": "El pago simulado fue rechazado. Puedes volver a intentarlo.",
                                     "campos": {}, "codigo": "PAGO_RECHAZADO"}
                                    """)))
    })
    public ResponseEntity<BoletaResponse> crear(@Valid @RequestBody BoletaRequest request) {
        BoletaResponse respuesta = boletaService.crear(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(respuesta);
    }

    // CONSULTAR MIS COMPRAS

    @GetMapping("/mias")
    @PreAuthorize("hasRole('CLIENTE')")
    @Operation(summary = "Consultar mis compras",
            description = "Solo CLIENTE. Devuelve las boletas asociadas al usuario autenticado, ordenadas desde la más reciente a la más antigua. Si no tiene compras registradas, devuelve una lista vacía.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Listado de compras del cliente obtenido correctamente",
                    content = @Content(mediaType = "application/json",
                            array = @ArraySchema(schema = @Schema(implementation = BoletaResponse.class)))),
            @ApiResponse(responseCode = "401", description = "Sin sesión o token JWT inválido",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 401, "mensaje": "Debes iniciar sesión para acceder a este recurso", "campos": {}}
                                    """))),
            @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos de cliente",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 403, "mensaje": "No tienes permiso para realizar esta acción", "campos": {}}
                                    """)))
    })
    public List<BoletaResponse> misCompras() {
        return boletaService.listarMias();
    }

    // LISTAR TODAS LAS ÓRDENES

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'VENDEDOR')")
    @Operation(summary = "Listar todas las órdenes",
            description = "Solo ADMINISTRADOR y VENDEDOR. Devuelve todas las boletas registradas en el sistema, ordenadas desde la más reciente a la más antigua, incluyendo sus productos, montos y datos de entrega cuando estén disponibles.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Listado de órdenes obtenido correctamente",
                    content = @Content(mediaType = "application/json",
                            array = @ArraySchema(schema = @Schema(implementation = BoletaResponse.class)))),
            @ApiResponse(responseCode = "401", description = "Sin sesión o token JWT inválido",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 401, "mensaje": "Debes iniciar sesión para acceder a este recurso", "campos": {}}
                                    """))),
            @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos de administrador o vendedor",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 403, "mensaje": "No tienes permiso para realizar esta acción", "campos": {}}
                                    """)))
    })
    public List<BoletaResponse> listar() {
        return boletaService.listarTodas();
    }

    // CONSULTAR BOLETA POR ID

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Consultar una boleta por su ID",
            description = "Requiere autenticación. Los administradores y vendedores pueden consultar cualquier boleta. Los clientes únicamente pueden consultar las boletas correspondientes a sus propias compras.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Boleta encontrada correctamente",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = BoletaResponse.class))),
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
            @ApiResponse(responseCode = "403", description = "El cliente intenta consultar una boleta que pertenece a otro usuario",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 403, "mensaje": "No tienes permiso para consultar esta boleta.", "campos": {}}
                                    """))),
            @ApiResponse(responseCode = "404", description = "La boleta solicitada no existe",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorApi.class),
                            examples = @ExampleObject(value = """
                                    {"status": 404, "mensaje": "No existe la boleta solicitada.", "campos": {}}
                                    """)))
    })
    public BoletaResponse buscarPorId(@PathVariable Long id) {
        return boletaService.buscarPorId(id);
    }
}
