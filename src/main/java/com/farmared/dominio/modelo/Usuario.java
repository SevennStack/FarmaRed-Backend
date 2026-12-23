package com.farmared.dominio.modelo;

import java.util.Locale;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

@Entity
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String nombreCompleto;
    private String nombreUsuario;
    private String contrasenaCifrada;
    @Enumerated(EnumType.STRING)
    private Rol rol;
    private boolean activo;
    /** Vacía solo para el administrador general (SUP-1). */
    @ManyToOne(fetch = FetchType.LAZY)
    private Sucursal sucursal;

    /** Lo necesita JPA. */
    protected Usuario() {
    }

    public Usuario(String nombreCompleto, String nombreUsuario, String contrasenaCifrada, Rol rol,
            Sucursal sucursal) {
        this.nombreCompleto = nombreCompleto;
        this.nombreUsuario = normalizar(nombreUsuario);
        this.contrasenaCifrada = contrasenaCifrada;
        this.rol = rol;
        this.sucursal = sucursal;
        this.activo = true;
    }

    /** "JPerez" y "jperez" son el mismo usuario. */
    public static String normalizar(String nombreUsuario) {
        return nombreUsuario.strip().toLowerCase(Locale.ROOT);
    }

    /** El usuario no se borra, para conservar sus operaciones (SUP-2). */
    public void desactivar() {
        activo = false;
    }

    public boolean perteneceA(Sucursal otra) {
        return sucursal != null && sucursal.getId().equals(otra.getId());
    }

    public Long getId() {
        return id;
    }

    public String getNombreCompleto() {
        return nombreCompleto;
    }

    public String getNombreUsuario() {
        return nombreUsuario;
    }

    public String getContrasenaCifrada() {
        return contrasenaCifrada;
    }

    public Rol getRol() {
        return rol;
    }

    public boolean isActivo() {
        return activo;
    }

    public Sucursal getSucursal() {
        return sucursal;
    }
}
