package com.farmared.repositorio;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.farmared.dominio.modelo.TarjetaAfiliacion;

/** Acceso a tarjetas de afiliación asociadas a las ventas. */
public interface TarjetaAfiliacionRepository extends JpaRepository<TarjetaAfiliacion, Long> {

    Optional<TarjetaAfiliacion> findByNumeroTarjeta(String numeroTarjeta);
}