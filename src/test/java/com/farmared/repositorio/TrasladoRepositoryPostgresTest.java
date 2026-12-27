package com.farmared.repositorio;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;

import com.farmared.dominio.modelo.EstadoTraslado;

/** Ejecutar contra PostgreSQL local para comprobar la consulta real del reporte. */
@EnabledIfEnvironmentVariable(named = "FARMARED_REPORTES_POSTGRES", matches = "true")
@SpringBootTest(properties = {
        "spring.datasource.url=${FARMARED_KAN53_DB_URL:${FARMARED_REPORTES_DB_URL:jdbc:postgresql://localhost:5434/farmared}}",
        "spring.datasource.username=farmared",
        "spring.datasource.password=farmared_dev",
        "spring.jpa.hibernate.ddl-auto=none",
        "farmared.jwt.clave=clave-local-exclusiva-para-pruebas-de-reporte",
        "farmared.admin.usuario=admin",
        "farmared.admin.contrasena=Admin-2026"
})
class TrasladoRepositoryPostgresTest {

    @Autowired
    private TrasladoRepository traslados;

    @Test
    void buscarParaReporte_sinFiltrosDeFechaSeEjecutaEnPostgresql() {
        var resultado = traslados.buscarParaReporte(
                List.of(EstadoTraslado.SOLICITADO, EstadoTraslado.APROBADO, EstadoTraslado.ENVIADO), false,
                LocalDateTime.of(2026, 1, 10, 9, 30), false, LocalDateTime.of(2026, 1, 10, 9, 30),
                PageRequest.of(0, 10));

        assertNotNull(resultado);
    }

    @Test
    void buscarParaReporte_conFiltrosDeFechaSeEjecutaEnPostgresql() {
        var resultado = traslados.buscarParaReporte(
                List.of(EstadoTraslado.RECIBIDO, EstadoTraslado.RECHAZADO), true,
                LocalDateTime.of(2026, 1, 1, 0, 0), true, LocalDateTime.of(2026, 1, 31, 23, 59, 59, 999_999_999),
                PageRequest.of(0, 10));

        assertNotNull(resultado);
    }
}
