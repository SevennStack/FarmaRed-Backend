package com.farmared.servicio;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmared.repositorio.SucursalRepository;
import com.farmared.servicio.dto.DatosSucursal;

@Service
public class SucursalService {

    private final SucursalRepository sucursales;

    public SucursalService(SucursalRepository sucursales) {
        this.sucursales = sucursales;
    }

    @Transactional(readOnly = true)
    public List<DatosSucursal> consultar() {
        return sucursales.findAllByOrderByNombre().stream().map(DatosSucursal::new).toList();
    }
}
