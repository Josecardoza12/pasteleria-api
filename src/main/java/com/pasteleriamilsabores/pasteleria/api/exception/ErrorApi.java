package com.pasteleriamilsabores.pasteleria.api.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

/**
 * Forma única de todos los errores de la API.
 * Ejemplo: { "status": 404, "mensaje": "Producto no encontrado", "campos": {} }
 * S4-03: "codigo" es opcional y solo aparece cuando el frontend necesita distinguir un error
 * que comparte estado HTTP con otros (por ejemplo, PAGO_RECHAZADO en el 422).
 */
@Schema(description = "Formato único de error de la API")
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorApi(
        @Schema(description = "Código HTTP", example = "400")
        int status,
        @Schema(description = "Mensaje para mostrar al usuario", example = "Revisa los datos marcados")
        String mensaje,
        @Schema(description = "Errores por campo (vacío si el error no es de un campo)",
                example = "{\"run\": \"Ingrese un RUN válido, sin puntos ni guion.\"}")
        Map<String, String> campos,
        @Schema(description = "Código de error específico; solo en algunos errores", example = "PAGO_RECHAZADO",
                nullable = true)
        String codigo
) {

    /** Error sin campos ni código (la mayoría). */
    public static ErrorApi de(int status, String mensaje) {
        return new ErrorApi(status, mensaje, Map.of(), null);
    }

    /** Error de validación: un mensaje por campo. */
    public static ErrorApi conCampos(int status, String mensaje, Map<String, String> campos) {
        return new ErrorApi(status, mensaje, campos, null);
    }

    /** Error con un código específico que el frontend puede reconocer. */
    public static ErrorApi conCodigo(int status, String mensaje, String codigo) {
        return new ErrorApi(status, mensaje, Map.of(), codigo);
    }
}