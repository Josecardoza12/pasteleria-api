package com.pasteleriamilsabores.pasteleria.api.dto;

import jakarta.validation.constraints.*;

public record EntregaRequest(
        @NotBlank(message = "El campo destinatario es obligatorio.")
        @Size(max = 150, message = "El campo destinatario supera el largo permitido.")
        String destinatario,
        @NotBlank(message = "El campo direccion es obligatorio.")
        @Size(max = 300, message = "El campo direccion supera el largo permitido.")
        String direccion,
        @NotBlank(message = "El campo region es obligatorio.")
        @Size(max = 100, message = "El campo region supera el largo permitido.")
        String region,
        @NotBlank(message = "El campo comuna es obligatorio.")
        @Size(max = 100, message = "El campo comuna supera el largo permitido.")
        String comuna,
        @NotBlank(message = "El campo telefono es obligatorio.")
        @Size(max = 12, message = "El campo telefono supera el largo permitido.")
        @Pattern(regexp = "^(?:[+]56)?[2-9][0-9]{8}$", message = "Ingrese un teléfono chileno válido, sin espacios.")
        String telefono
) {}
