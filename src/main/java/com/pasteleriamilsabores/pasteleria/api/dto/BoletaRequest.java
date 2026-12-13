package com.pasteleriamilsabores.pasteleria.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record BoletaRequest(
        @NotEmpty List<@Valid LineaBoleta> lineas,
        String cupon,
        @NotNull(message = "Los datos de entrega son obligatorios.") @Valid EntregaRequest entrega,
        @NotNull(message = "El resultado del pago simulado es obligatorio.") ResultadoPago resultadoPago
) {
}