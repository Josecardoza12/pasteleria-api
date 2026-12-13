package com.pasteleriamilsabores.pasteleria.api.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Copia histórica de los datos de entrega de una compra. */
@Embeddable
public class DatosEntrega {
    @Column(name = "entrega_destinatario", length = 150)
    private String destinatario;

    @Column(name = "entrega_direccion", length = 300)
    private String direccion;

    @Column(name = "entrega_region", length = 100)
    private String region;

    @Column(name = "entrega_comuna", length = 100)
    private String comuna;

    @Column(name = "entrega_telefono", length = 12)
    private String telefono;

    protected DatosEntrega() {}

    public DatosEntrega(String destinatario, String direccion, String region, String comuna, String telefono) {
        this.destinatario = destinatario;
        this.direccion = direccion;
        this.region = region;
        this.comuna = comuna;
        this.telefono = telefono;
    }

    public String getDestinatario() { return destinatario; }
    public String getDireccion() { return direccion; }
    public String getRegion() { return region; }
    public String getComuna() { return comuna; }
    public String getTelefono() { return telefono; }
}
