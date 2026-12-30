package com.farmared.repositorio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import com.farmared.dominio.modelo.Venta.Estado;

/**
 * Ejecutar contra PostgreSQL local, con los datos de ejemplo, para comprobar las consultas reales de los reportes de
 * ventas y de productos más vendidos. Usa un mes sin ventas de ejemplo y cada prueba revierte sus cambios.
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
class VentaRepositoryPostgresTest {

    private static final LocalDateTime DESDE = LocalDateTime.of(2040, 11, 1, 0, 0);
    private static final LocalDateTime HASTA = LocalDateTime.of(2040, 12, 1, 0, 0);
    private static final long CENTRO = 1;
    private static final long NORTE = 2;

    @Autowired
    private VentaRepository ventas;
    @Autowired
    private JdbcTemplate sql;

    // HU-27 C1, C2
    @Test
    void reportePorSucursal_sumaSoloLasVentasRegistradasDelRango() {
        // Dadas ventas en el primer y el último instante de noviembre, una anulada y otras fuera del mes
        long producto = producto("X");
        vender(NORTE, DESDE, "REGISTRADA", producto, 2);
        vender(CENTRO, DESDE, "REGISTRADA", producto, 3);
        vender(CENTRO, HASTA.minusSeconds(1), "REGISTRADA", producto, 4);
        vender(CENTRO, DESDE.plusDays(5), "ANULADA", producto, 50);
        vender(CENTRO, DESDE.minusSeconds(1), "REGISTRADA", producto, 60);
        vender(CENTRO, HASTA, "REGISTRADA", producto, 70);

        // Cuando se consulta noviembre, entonces suma por sucursal sin la anulada ni las de otros meses
        var reporte = ventas.buscarReportePorSucursal(DESDE, HASTA, Estado.REGISTRADA, PageRequest.of(0, 10));
        assertEquals(List.of(new VentaReporte(CENTRO, "Centro", 2L, new BigDecimal("70.00")),
                new VentaReporte(NORTE, "Norte", 1L, new BigDecimal("20.00"))), reporte.getContent());
        // Y el total de la paginación cuenta sucursales, no ventas
        assertEquals(2, ventas.buscarReportePorSucursal(DESDE, HASTA, Estado.REGISTRADA, PageRequest.of(0, 1))
                .getTotalElements());
    }

    // HU-28 C1
    @Test
    void productosMasVendidos_sumaTodaLaCadenaYOrdenaPorUnidades() {
        // Dadas 80 unidades de X entre dos sucursales y 50 de Y, además de ventas que no cuentan
        long y = producto("Y");
        long x = producto("X");
        long empate = producto("A");
        vender(CENTRO, DESDE, "REGISTRADA", y, 50);
        vender(CENTRO, DESDE, "REGISTRADA", x, 45);
        vender(NORTE, HASTA.minusSeconds(1), "REGISTRADA", x, 35);
        vender(NORTE, DESDE, "REGISTRADA", empate, 50);
        vender(CENTRO, DESDE, "ANULADA", y, 100);
        vender(CENTRO, HASTA, "REGISTRADA", y, 100);

        // Cuando se consulta noviembre, entonces va primero X con 80, y los empates van por nombre
        var reporte = ventas.buscarReporteProductosMasVendidos(DESDE, HASTA, Estado.REGISTRADA, PageRequest.of(0, 10));
        assertEquals(List.of(new ProductoMasVendidoReporte(x, "X", 80L), new ProductoMasVendidoReporte(empate, "A", 50L),
                new ProductoMasVendidoReporte(y, "Y", 50L)), reporte.getContent());
        // Y el total de la paginación cuenta productos, no ventas
        assertEquals(3, ventas.buscarReporteProductosMasVendidos(DESDE, HASTA, Estado.REGISTRADA, PageRequest.of(0, 1))
                .getTotalElements());
    }

    // HU-28 C2
    @Test
    void sinVentasEnElRango_losDosReportesQuedanVacios() {
        // Dado que en el rango solo hay una venta anulada
        vender(CENTRO, DESDE, "ANULADA", producto("X"), 5);

        // Cuando se consultan los reportes, entonces no traen filas
        PageRequest pagina = PageRequest.of(0, 10);
        assertEquals(List.of(), ventas.buscarReportePorSucursal(DESDE, HASTA, Estado.REGISTRADA, pagina).getContent());
        assertEquals(List.of(),
                ventas.buscarReporteProductosMasVendidos(DESDE, HASTA, Estado.REGISTRADA, pagina).getContent());
    }

    private long producto(String nombre) {
        return sql.queryForObject("""
                insert into producto (codigo, nombre, presentacion, precio, categoria)
                values (?, ?, 'Caja', 10.00, 'Prueba') returning id""", Long.class, "KAN59-" + nombre, nombre);
    }

    /** Registra una venta de un solo producto a Q10.00 la unidad. */
    private void vender(long sucursal, LocalDateTime fecha, String estado, long producto, int cantidad) {
        BigDecimal total = BigDecimal.TEN.multiply(BigDecimal.valueOf(cantidad));
        Long venta = sql.queryForObject("""
                insert into venta (fecha_hora, subtotal, total, estado, cajero_id, sucursal_id)
                values (?, ?, ?, ?, (select id from usuario where nombre_usuario = 'cajero.centro'), ?)
                returning id""", Long.class, fecha, total, total, estado, sucursal);
        sql.update("insert into detalle_venta (venta_id, producto_id, cantidad, precio_unitario) values (?, ?, ?, 10.00)",
                venta, producto, cantidad);
    }
}
