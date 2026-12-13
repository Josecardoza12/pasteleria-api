package com.pasteleriamilsabores.pasteleria.api.exception;

public class PagoRechazadoException extends RuntimeException {
    public PagoRechazadoException() {
        super("El pago simulado fue rechazado. Puedes volver a intentarlo.");
    }
}
