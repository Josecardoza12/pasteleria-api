package com.pasteleriamilsabores.pasteleria.api.exception;

/**
 * J4-02: el pago simulado fue rechazado. ManejadorErrores responde 422 con codigo PAGO_RECHAZADO.
 */
public class PagoRechazadoException extends RuntimeException {

    /** Código que lee el frontend para mostrar la pantalla de pago rechazado. */
    public static final String CODIGO = "PAGO_RECHAZADO";

    public PagoRechazadoException() {
        super("El pago simulado fue rechazado. Puedes volver a intentarlo.");
    }
}