package com.farmared.dominio.modelo;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class Proveedor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String nombre;
    private String nit;
    private String telefono;

    /** Lo necesita JPA. */
    protected Proveedor() {
    }

    public Proveedor(String nombre, String nit, String telefono) {
        this.nombre = nombre.strip();
        this.nit = nit.strip();
        this.telefono = telefono.strip();
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public String getNit() {
        return nit;
    }

    public String getTelefono() {
        return telefono;
    }
}
