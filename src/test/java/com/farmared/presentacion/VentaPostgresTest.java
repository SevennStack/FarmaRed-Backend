package com.farmared.presentacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

import com.jayway.jsonpath.JsonPath;

/** Ejecutar contra la base descartable creada según la guía de pruebas del README. */
@EnabledIfEnvironmentVariable(named = "FARMARED_KAN49_POSTGRES", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:postgresql://localhost:5434/farmared_kan49_test",
        "spring.datasource.username=farmared", "spring.datasource.password=farmared_dev",
        "farmared.jwt.clave=clave-local-exclusiva-para-pruebas-de-venta",
        "farmared.admin.usuario=admin", "farmared.admin.contrasena=Admin-2026"
})
class VentaPostgresTest {

    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final LocalDate HOY = LocalDate.now(Clock.system(ZoneId.of("America/Guatemala")));

    @Autowired
    private JdbcTemplate sql;
    @Autowired
    private DataSource conexiones;
    @LocalServerPort
    private int puerto;
    private long cajero;
    private String token;

    @BeforeEach
    void prepararCajeroEnCentro() throws Exception {
        String usuario = "cajero-kan49-" + sufijo();
        cajero = sql.queryForObject("""
                insert into usuario (nombre_completo, nombre_usuario, contrasena_cifrada, rol, sucursal_id)
                select 'Cajero de prueba', ?, contrasena_cifrada, rol, sucursal_id
                from usuario where nombre_usuario = 'cajero.centro'
                returning id
                """, Long.class, usuario);
        token = iniciarSesion(usuario);
    }

    @ParameterizedTest
    @CsvSource({"3,2,10,0", "8,0,7,3"})
    void confirmaFefoYGuardaLaCantidadDeCadaLote(int unidades, int quedanPrimero, int quedanSegundo,
            int salenSegundo) throws Exception {
        long producto = producto(false);
        long vencido = lote(producto, 1, 9, HOY.minusDays(1));
        long primero = lote(producto, 1, 5, HOY);
        long segundo = lote(producto, 1, 10, HOY.plusMonths(3));
        long otraSucursal = lote(producto, 2, 20, HOY);

        var respuesta = confirmar(token, linea(producto, unidades));

        assertEquals(201, respuesta.statusCode(), respuesta.body());
        assertEquals(quedanPrimero, cantidad(primero));
        assertEquals(quedanSegundo, cantidad(segundo));
        assertEquals(9, cantidad(vencido));
        assertEquals(20, cantidad(otraSucursal));
        assertEquals((double) (unidades * 20), ((Number) JsonPath.read(respuesta.body(), "$.total")).doubleValue());
        assertEquals(unidades, sql.queryForObject("""
                select d.cantidad from detalle_venta d join venta v on v.id = d.venta_id
                where v.cajero_id = ? and v.sucursal_id = 1 and v.estado = 'REGISTRADA'
                    and d.producto_id = ? and d.precio_unitario = 20.00 and v.descuento = 0
                """, Integer.class, cajero, producto));
        List<Map<String, Object>> salidas = sql.queryForList("""
                select s.lote_id, s.cantidad from detalle_venta_lote s join detalle_venta d on d.id = s.detalle_venta_id
                where d.producto_id = ? order by s.lote_id
                """, producto);
        assertEquals(salenSegundo == 0
                ? List.of(Map.of("lote_id", primero, "cantidad", unidades))
                : List.of(Map.of("lote_id", primero, "cantidad", 5), Map.of("lote_id", segundo, "cantidad", salenSegundo)),
                salidas);
    }

    @Test
    void soloLotesVencidos_rechazaConMensajeEspecificoSinGuardarNiDescontar() throws Exception {
        long productoVigente = producto(false);
        long loteVigente = lote(productoVigente, 1, 5, HOY.plusDays(1));
        long productoVencido = producto(false);
        long loteVencido = lote(productoVencido, 1, 7, HOY.minusDays(1));

        var respuesta = confirmar(token, linea(productoVigente, 2) + "," + linea(productoVencido, 1));

        assertEquals(409, respuesta.statusCode(), respuesta.body());
        assertEquals("LOTES_VENCIDOS", JsonPath.read(respuesta.body(), "$.codigo"));
        assertTrue(respuesta.body().contains("solo hay lotes vencidos"));
        assertEquals(5, cantidad(loteVigente));
        assertEquals(7, cantidad(loteVencido));
        assertEquals(0, ventas(cajero));
    }

    @Test
    void ventasConcurrentesUnaGanaYLaOtraNoDescuentaNingunaLinea() throws Exception {
        long adicional = producto(false);
        long compartido = producto(false);
        long loteAdicional = lote(adicional, 1, 5, HOY.plusDays(10));
        long loteCompartido = lote(compartido, 1, 8, HOY.plusDays(10));
        // Otro cajero de la misma sucursal para probar contención sobre el lote, no sobre el usuario.
        String otroUsuario = "cajero-kan49-" + sufijo();
        long otroCajero = sql.queryForObject("""
                insert into usuario (nombre_completo, nombre_usuario, contrasena_cifrada, rol, sucursal_id)
                select 'Segundo cajero de prueba', ?, contrasena_cifrada, rol, sucursal_id
                from usuario where id = ? returning id
                """, Long.class, otroUsuario, cajero);
        String otroToken = iniciarSesion(otroUsuario);

        var ejecutor = Executors.newFixedThreadPool(2);
        try (var barrera = conexiones.getConnection()) {
            barrera.setAutoCommit(false);
            try (var bloqueo = barrera.prepareStatement("select id from lote where id = ? for update")) {
                bloqueo.setLong(1, loteCompartido);
                try (var fila = bloqueo.executeQuery()) {
                    assertTrue(fila.next());
                }
            }
            var primera = ejecutor.submit(() -> confirmar(token, linea(compartido, 5)));
            esperarConsultasBloqueadas(1);
            var segunda = ejecutor.submit(() -> confirmar(otroToken, linea(adicional, 2) + "," + linea(compartido, 5)));
            esperarConsultasBloqueadas(2);
            barrera.commit();

            var confirmada = primera.get(10, TimeUnit.SECONDS);
            var rechazada = segunda.get(10, TimeUnit.SECONDS);
            assertEquals(201, confirmada.statusCode(), confirmada.body());
            assertEquals(409, rechazada.statusCode(), rechazada.body());
            assertEquals("EXISTENCIA_INSUFICIENTE", JsonPath.read(rechazada.body(), "$.codigo"));
            assertTrue(rechazada.body().contains("Unidades disponibles: 3"));
            assertEquals(3, cantidad(loteCompartido));
            assertEquals(5, cantidad(loteAdicional));
            assertEquals(0, ventas(otroCajero));
            assertEquals(1, ventas(cajero));
            assertEquals(0, sql.queryForObject("select count(*) from detalle_venta where producto_id = ?",
                    Integer.class, adicional));
        } finally {
            ejecutor.shutdownNow();
        }
    }

    @Test
    void rechazaCarritoVacioYProductoConReceta() throws Exception {
        var vacia = confirmar(token, "");
        assertEquals(400, vacia.statusCode());
        assertEquals("Agrega al menos un producto al carrito.", JsonPath.read(vacia.body(), "$.campos.lineas"));
        long producto = producto(true);
        long lote = lote(producto, 1, 5, HOY);
        var respuesta = confirmar(token, linea(producto, 1));
        assertEquals(400, respuesta.statusCode());
        assertEquals("Escribe el número de colegiado.", JsonPath.read(respuesta.body(), "$.campos.numeroColegiado"));
        assertEquals(5, cantidad(lote));
        assertEquals(0, ventas(cajero));
    }

    @Test
    void recetaCompleta_seGuardaConLaVentaYDescuentaExistencia() throws Exception {
        long producto = producto(true);
        long lote = lote(producto, 1, 5, HOY);
        String solicitud = "{\"lineas\":[" + linea(producto, 2)
                + "],\"numeroColegiado\":\" 12345 \",\"nombrePaciente\":\" Ana López \"}";

        var respuesta = enviar("/ventas", solicitud, token);

        assertEquals(201, respuesta.statusCode(), respuesta.body());
        long venta = ((Number) JsonPath.read(respuesta.body(), "$.id")).longValue();
        assertEquals(1, sql.queryForObject("select count(*) from receta where venta_id = ?", Integer.class, venta));
        assertEquals("12345", sql.queryForObject(
                "select numero_colegiado from receta where venta_id = ?", String.class, venta));
        assertEquals("Ana López", sql.queryForObject(
                "select nombre_paciente from receta where venta_id = ?", String.class, venta));
        assertEquals(3, cantidad(lote));
    }

    @Test
    void recetaSinNumeroColegiado_seRechazaSinGuardarVentaNiDescontar() throws Exception {
        long producto = producto(true);
        long lote = lote(producto, 1, 5, HOY);
        String solicitud = "{\"lineas\":[" + linea(producto, 1) + "],\"nombrePaciente\":\"Ana López\"}";

        var respuesta = enviar("/ventas", solicitud, token);

        assertEquals(400, respuesta.statusCode(), respuesta.body());
        assertEquals("Escribe el número de colegiado.", JsonPath.read(respuesta.body(), "$.campos.numeroColegiado"));
        assertEquals(5, cantidad(lote));
        assertEquals(0, ventas(cajero));
    }

    @Test
    void recetaSinNombrePaciente_seRechazaSinGuardarVentaNiDescontar() throws Exception {
        long producto = producto(true);
        long lote = lote(producto, 1, 5, HOY);
        String solicitud = "{\"lineas\":[" + linea(producto, 1) + "],\"numeroColegiado\":\"12345\"}";

        var respuesta = enviar("/ventas", solicitud, token);

        assertEquals(400, respuesta.statusCode(), respuesta.body());
        assertEquals("Escribe el nombre del paciente.", JsonPath.read(respuesta.body(), "$.campos.nombrePaciente"));
        assertEquals(5, cantidad(lote));
        assertEquals(0, ventas(cajero));
    }

    @Test
    void afiliacionAplicaDescuentoGuardaTarjetaYDescuentaExistencia() throws Exception {
        long producto = producto(false);
        long lote = lote(producto, 1, 20, HOY);
        String solicitud = "{\"lineas\":[" + linea(producto, 10)
                + "],\"clienteAfiliado\":true,\"numeroTarjeta\":\" TARJETA-01 \"}";

        var respuesta = enviar("/ventas", solicitud, token);

        assertEquals(201, respuesta.statusCode(), respuesta.body());
        long venta = ((Number) JsonPath.read(respuesta.body(), "$.id")).longValue();
        assertEquals(200.00, ((Number) JsonPath.read(respuesta.body(), "$.subtotal")).doubleValue());
        assertEquals(20.00, ((Number) JsonPath.read(respuesta.body(), "$.descuento")).doubleValue());
        assertEquals(180.00, ((Number) JsonPath.read(respuesta.body(), "$.total")).doubleValue());
        assertEquals("TARJETA-01", sql.queryForObject(
                "select numero_tarjeta from venta where id = ?", String.class, venta));
        assertEquals(20.00, sql.queryForObject("select descuento from venta where id = ?", Double.class, venta));
        assertEquals(10, cantidad(lote));
    }

    @Test
    void afiliadoSinTarjeta_seRechazaSinGuardarVentaNiDescontar() throws Exception {
        long producto = producto(false);
        long lote = lote(producto, 1, 5, HOY);

        var respuesta = enviar("/ventas", "{\"lineas\":[" + linea(producto, 1)
                + "],\"clienteAfiliado\":true}", token);

        assertEquals(400, respuesta.statusCode(), respuesta.body());
        assertEquals("Escribe el número de tarjeta.", JsonPath.read(respuesta.body(), "$.campos.numeroTarjeta"));
        assertEquals(5, cantidad(lote));
        assertEquals(0, ventas(cajero));
    }

    @Test
    void rechazaTurnoCerradoSinDescontar() throws Exception {
        long producto = producto(false);
        long lote = lote(producto, 1, 5, HOY);
        sql.update("""
                insert into cierre_turno (fecha, efectivo_declarado, total_vendido, cajero_id, sucursal_id)
                values (?, 0, 0, ?, 1)
                """, HOY, cajero);

        var respuesta = confirmar(token, linea(producto, 1));

        assertEquals(409, respuesta.statusCode());
        assertEquals("TURNO_CERRADO", JsonPath.read(respuesta.body(), "$.codigo"));
        assertEquals(5, cantidad(lote));
        assertEquals(0, ventas(cajero));
    }

    private String iniciarSesion(String usuario) throws Exception {
        var respuesta = enviar("/autenticacion/inicio", """
                {"nombreUsuario":"%s","contrasena":"Ejemplo-2026"}
                """.formatted(usuario), null);
        assertEquals(200, respuesta.statusCode(), respuesta.body());
        return JsonPath.read(respuesta.body(), "$.token");
    }

    private HttpResponse<String> confirmar(String tokenVenta, String lineas) throws Exception {
        return enviar("/ventas", "{\"lineas\":[" + lineas + "]}", tokenVenta);
    }

    private HttpResponse<String> enviar(String ruta, String contenido, String tokenVenta) throws Exception {
        var solicitud = HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + "/api" + ruta))
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(contenido));
        if (tokenVenta != null) {
            solicitud.header("Authorization", "Bearer " + tokenVenta);
        }
        return HTTP.send(solicitud.build(), HttpResponse.BodyHandlers.ofString());
    }

    private void esperarConsultasBloqueadas(int esperadas) throws InterruptedException {
        for (int intento = 0; intento < 100; intento++) {
            int enEspera = sql.queryForObject("""
                    select count(*) from pg_stat_activity
                    where datname = current_database() and wait_event_type = 'Lock'
                        and query like '%from lote %'
                    """, Integer.class);
            if (enEspera >= esperadas) {
                return;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("PostgreSQL no mostró " + esperadas + " confirmaciones esperando el lote.");
    }

    private static String linea(long producto, int cantidad) {
        return "{\"productoId\":%d,\"cantidad\":%d}".formatted(producto, cantidad);
    }

    private long producto(boolean requiereReceta) {
        String codigo = "KAN49-" + sufijo();
        return sql.queryForObject("""
                insert into producto (codigo, nombre, presentacion, precio, categoria, requiere_receta)
                values (?, ?, 'Prueba', 20.00, 'Prueba', ?) returning id
                """, Long.class, codigo, codigo, requiereReceta);
    }

    private long lote(long producto, int sucursal, int cantidad, LocalDate vence) {
        return sql.queryForObject("""
                insert into lote (numero, cantidad, costo, fecha_vencimiento, producto_id, sucursal_id, proveedor_id)
                values (?, ?, 1.00, ?, ?, ?, 1) returning id
                """, Long.class, "L-" + sufijo(), cantidad, vence, producto, sucursal);
    }

    private int cantidad(long lote) {
        return sql.queryForObject("select cantidad from lote where id = ?", Integer.class, lote);
    }

    private int ventas(long idCajero) {
        return sql.queryForObject("select count(*) from venta where cajero_id = ?", Integer.class, idCajero);
    }

    private static String sufijo() {
        return UUID.randomUUID().toString().substring(0, 12);
    }
}
