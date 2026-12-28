package com.farmared.repositorio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ejecutar contra PostgreSQL local, con los datos de ejemplo, para comprobar la consulta real del reporte de lotes
 * por vencer. Cada prueba revierte sus cambios.
 */
@EnabledIfEnvironmentVariable(named = "FARMARED_REPORTES_POSTGRES", matches = "true")
@SpringBootTest(properties = {
        "spring.datasource.url=${FARMARED_KAN53_DB_URL:${FARMARED_REPORTES_DB_URL:jdbc:postgresql://localhost:5434/farmared}}",
        "spring.datasource.username=farmared",
        "spring.datasource.password=farmared_dev",
        "farmared.jwt.clave=clave-local-exclusiva-para-pruebas-de-reporte",
        "farmared.admin.usuario=admin",
        "farmared.admin.contrasena=Admin-2026"
})
@Transactional
class LoteRepositoryPostgresTest {

    private static final LocalDate HOY = LocalDate.of(2026, 1, 10);
    private static final LocalDate LIMITE = HOY.plusDays(30);
    private static final long CENTRO = 1;
    private static final long NORTE = 2;

    @Autowired
    private LoteRepository lotes;
    @Autowired
    private JdbcTemplate sql;

    @BeforeEach
    void agotarLosLotesDeEjemplo() {
        sql.update("update lote set cantidad = 0");
    }

    // HU-29 C1
    @Test
    void buscarPorVencer_reuneLasSucursalesOrdenadasPorVencimiento() {
        // Dados lotes de dos sucursales con fechas intercaladas, y otros que no cumplen
        insertar("LIMITE", NORTE, 4, LIMITE);
        insertar("DIA-20", CENTRO, 3, HOY.plusDays(20));
        insertar("DIA-10", NORTE, 2, HOY.plusDays(10));
        insertar("HOY", CENTRO, 1, HOY);
        insertar("VENCIDO", CENTRO, 9, HOY.minusDays(1));
        insertar("DIA-31", NORTE, 9, HOY.plusDays(31));
        insertar("AGOTADO", NORTE, 0, HOY.plusDays(20));

        // Cuando se buscan los que vencen en los próximos 30 días, entonces solo salen los que cumplen y en orden
        assertEquals(List.of("HOY Centro", "DIA-10 Norte", "DIA-20 Centro", "LIMITE Norte"), buscar(null, 0));
        // Y al filtrar por el Norte solo salen los suyos
        assertEquals(List.of("DIA-10 Norte", "LIMITE Norte"), buscar(NORTE, 0));
    }

    @Test
    void buscarPorVencer_alPaginarNoRepiteNiOmiteLotes() {
        // Dados 12 lotes del Centro que vencen el mismo día, y uno del Norte
        for (int i = 1; i <= 12; i++) {
            insertar("L-%02d".formatted(i), CENTRO, 1, HOY.plusDays(5));
        }
        insertar("L-13", NORTE, 1, HOY.plusDays(5));

        // Cuando se consultan las dos páginas del Centro
        List<String> encontrados = new ArrayList<>(buscar(CENTRO, 0));
        assertEquals(10, encontrados.size());
        encontrados.addAll(buscar(CENTRO, 1));

        // Entonces están los 12 una sola vez y en orden, y el total no cuenta el del Norte
        assertEquals(IntStream.rangeClosed(1, 12).mapToObj("L-%02d Centro"::formatted).toList(), encontrados);
        assertEquals(12, lotes.buscarPorVencer(CENTRO, HOY, LIMITE, PageRequest.of(0, 10)).getTotalElements());
    }

    // HU-29 C2
    @Test
    void buscarPorVencer_sinLotesQueCumplanDevuelveUnaListaVacia() {
        // Dado que solo hay lotes vencidos, agotados o que vencen después de 30 días
        insertar("VENCIDO", CENTRO, 9, HOY.minusDays(1));
        insertar("DIA-31", NORTE, 9, HOY.plusDays(31));
        insertar("AGOTADO", NORTE, 0, HOY.plusDays(20));

        // Cuando se buscan los que vencen en los próximos 30 días, entonces no hay ninguno
        assertEquals(List.of(), buscar(null, 0));
    }

    private List<String> buscar(Long sucursal, int pagina) {
        return lotes.buscarPorVencer(sucursal, HOY, LIMITE, PageRequest.of(pagina, 10)).stream()
                .map(lote -> lote.getNumero() + " " + lote.getSucursal().getNombre())
                .toList();
    }

    private void insertar(String numero, long sucursal, int cantidad, LocalDate vencimiento) {
        sql.update("""
                insert into lote (numero, cantidad, costo, fecha_vencimiento, producto_id, sucursal_id, proveedor_id)
                values (?, ?, 1.00, ?, 1, ?, 1)""", numero, cantidad, vencimiento, sucursal);
    }
}
