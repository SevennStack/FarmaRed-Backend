package com.farmared.presentacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Future;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

import com.jayway.jsonpath.JsonPath;

/** Ejecutar contra la base descartable creada según la guía de pruebas del README. */
@ExtendWith(VentaPostgresTest.ActivacionPostgres.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=${FARMARED_KAN53_DB_URL:${FARMARED_KAN49_DB_URL:jdbc:postgresql://localhost:5434/farmared_kan49_test}}",
        "spring.datasource.username=farmared", "spring.datasource.password=farmared_dev",
        "farmared.jwt.clave=clave-local-exclusiva-para-pruebas-de-venta",
        "farmared.admin.usuario=admin", "farmared.admin.contrasena=Admin-2026"
})
class VentaPostgresTest {

    /** Conserva el interruptor KAN-49 y permite habilitar también las pruebas de KAN-53. */
    static final class ActivacionPostgres implements ExecutionCondition {
        @Override
        public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
            boolean habilitada = "true".equalsIgnoreCase(System.getenv("FARMARED_KAN49_POSTGRES"))
                    || "true".equalsIgnoreCase(System.getenv("FARMARED_KAN53_POSTGRES"));
            return habilitada
                    ? ConditionEvaluationResult.enabled("Pruebas PostgreSQL KAN-49/KAN-53 habilitadas")
                    : ConditionEvaluationResult.disabled("Defina FARMARED_KAN49_POSTGRES o FARMARED_KAN53_POSTGRES");
        }
    }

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
    private long gerente;
    private String tokenGerente;

    @BeforeEach
    void prepararCajeroEnCentro() throws Exception {
        String baseConfigurada = baseDeDatosConfigurada();
        String baseActual = sql.queryForObject("select current_database()", String.class);
        assertTrue(Set.of("farmared_kan49_test", "farmared_kan53_test").contains(baseConfigurada),
                "Las pruebas solo pueden escribir en una base de pruebas autorizada.");
        assertEquals(baseConfigurada, baseActual,
                "La base conectada debe coincidir con la base de pruebas configurada.");
        String usuario = "cajero-kan49-" + sufijo();
        cajero = sql.queryForObject("""
                insert into usuario (nombre_completo, nombre_usuario, contrasena_cifrada, rol, sucursal_id)
                select 'Cajero de prueba', ?, contrasena_cifrada, rol, sucursal_id
                from usuario where nombre_usuario = 'cajero.centro'
                returning id
                """, Long.class, usuario);
        token = iniciarSesion(usuario);
        String nombreGerente = "gerente-kan53-" + sufijo();
        gerente = sql.queryForObject("""
                insert into usuario (nombre_completo, nombre_usuario, contrasena_cifrada, rol, sucursal_id)
                select 'Gerente de prueba', ?, contrasena_cifrada, rol, sucursal_id
                from usuario where nombre_usuario = 'gerente.centro' returning id
                """, Long.class, nombreGerente);
        tokenGerente = iniciarSesion(nombreGerente);
    }

    private String baseDeDatosConfigurada() {
        String jdbc = System.getenv("FARMARED_KAN53_DB_URL");
        if (jdbc == null || jdbc.isBlank()) {
            jdbc = System.getenv("FARMARED_KAN49_DB_URL");
        }
        if (jdbc == null || jdbc.isBlank()) {
            return "farmared_kan49_test";
        }
        try {
            String path = new URI(jdbc.substring("jdbc:".length())).getPath();
            return path == null ? "" : path.substring(1);
        } catch (URISyntaxException | IndexOutOfBoundsException e) {
            return "";
        }
    }

    @Test
    void anulaYDevuelveExactamenteUnidadesDeCadaLoteConAuditoria() throws Exception {
        long producto = producto(false);
        long loteA = lote(producto, 1, 5, HOY);
        long loteB = lote(producto, 1, 3, HOY.plusDays(10));
        long otroLote = lote(producto, 1, 20, HOY.plusDays(30));
        var registro = confirmar(token, linea(producto, 8));
        long venta = ((Number) JsonPath.read(registro.body(), "$.id")).longValue();
        assertEquals(0, cantidad(loteA));
        assertEquals(0, cantidad(loteB));
        assertEquals(20, cantidad(otroLote));
        assertEquals(2, sql.queryForObject("select count(*) from detalle_venta_lote s "
                + "join detalle_venta d on d.id=s.detalle_venta_id where d.venta_id=?", Integer.class, venta));
        assertEquals(5, sql.queryForObject("select s.cantidad from detalle_venta_lote s join detalle_venta d "
                + "on d.id=s.detalle_venta_id where d.venta_id=? and s.lote_id=?", Integer.class, venta, loteA));
        assertEquals(3, sql.queryForObject("select s.cantidad from detalle_venta_lote s join detalle_venta d "
                + "on d.id=s.detalle_venta_id where d.venta_id=? and s.lote_id=?", Integer.class, venta, loteB));

        var respuesta = anular(venta, "Cantidad registrada incorrectamente", tokenGerente);

        assertEquals(200, respuesta.statusCode(), respuesta.body());
        assertEquals(5, cantidad(loteA));
        assertEquals(3, cantidad(loteB));
        assertEquals(20, cantidad(otroLote));
        assertEquals("ANULADA", sql.queryForObject("select estado from venta where id = ?", String.class, venta));
        assertEquals("Cantidad registrada incorrectamente", sql.queryForObject(
                "select motivo from anulacion where venta_id = ?", String.class, venta));
        assertEquals(gerente, sql.queryForObject(
                "select gerente_id from anulacion where venta_id = ?", Long.class, venta));
        assertEquals(gerente, ((Number) JsonPath.read(respuesta.body(), "$.gerenteId")).longValue());
        assertEquals("Gerente de prueba", JsonPath.read(respuesta.body(), "$.gerente"));
        assertEquals("Cantidad registrada incorrectamente", JsonPath.read(respuesta.body(), "$.motivo"));
        LocalDateTime fechaAuditoria = sql.queryForObject("select fecha_hora from anulacion where venta_id = ?",
                java.sql.Timestamp.class, venta).toLocalDateTime();
        assertEquals(fechaAuditoria, LocalDateTime.parse((String) JsonPath.read(respuesta.body(), "$.fechaAnulacion")));
        assertEquals(1, sql.queryForObject("select count(*) from anulacion where venta_id = ?", Integer.class, venta));
        assertEquals(2, sql.queryForObject("select count(*) from detalle_venta_lote s "
                + "join detalle_venta d on d.id=s.detalle_venta_id where d.venta_id=?", Integer.class, venta));
        var segundaAnulacion = anular(venta, "No debe reemplazar el motivo", tokenGerente);
        assertEquals(409, segundaAnulacion.statusCode(), segundaAnulacion.body());
        assertEquals(5, cantidad(loteA));
        assertEquals(3, cantidad(loteB));
        assertEquals(1, sql.queryForObject("select count(*) from anulacion where venta_id = ?", Integer.class, venta));
        assertEquals("Cantidad registrada incorrectamente", sql.queryForObject(
                "select motivo from anulacion where venta_id = ?", String.class, venta));
    }

    @Test
    void gerenteConsultaVentasPaginadasConFiltrosDeSuSucursal() throws Exception {
        long producto = producto(false);
        lote(producto, 1, 4, HOY);
        long ventaAnterior = ((Number) JsonPath.read(confirmar(token, linea(producto, 1)).body(), "$.id")).longValue();
        long ventaReciente = ((Number) JsonPath.read(confirmar(token, linea(producto, 1)).body(), "$.id")).longValue();
        assertEquals(200, anular(ventaAnterior, "Prueba de consulta", tokenGerente).statusCode());

        long productoNorte = producto(false);
        lote(productoNorte, 2, 1, HOY);
        String tokenCajeroNorte = iniciarSesion("cajero.norte");
        long ventaNorte = ((Number) JsonPath.read(confirmar(tokenCajeroNorte, linea(productoNorte, 1)).body(), "$.id"))
                .longValue();

        var pagina = consultarVentas("pagina=0&tamanio=1", tokenGerente);
        assertEquals(200, pagina.statusCode(), pagina.body());
        assertEquals(1, ((Number) JsonPath.read(pagina.body(), "$.contenido.length()" )).intValue());
        assertEquals(ventaReciente, ((Number) JsonPath.read(pagina.body(), "$.contenido[0].id")).longValue());
        var todas = consultarVentas("pagina=0&tamanio=50", tokenGerente);
        assertEquals(200, todas.statusCode(), todas.body());
        List<Number> ids = JsonPath.read(todas.body(), "$.contenido[*].id");
        assertEquals(ids.size(), (int) ids.stream().map(Number::longValue).distinct().count());
        var filtrada = consultarVentas("id=" + ventaAnterior + "&fecha=" + HOY + "&estado=ANULADA", tokenGerente);
        assertEquals(200, filtrada.statusCode(), filtrada.body());
        assertEquals(ventaAnterior, ((Number) JsonPath.read(filtrada.body(), "$.contenido[0].id")).longValue());
        assertEquals("Prueba de consulta", JsonPath.read(filtrada.body(), "$.contenido[0].anulacion.motivo"));
        assertEquals(gerente, ((Number) JsonPath.read(filtrada.body(), "$.contenido[0].anulacion.gerenteId")).longValue());
        assertTrue(!filtrada.body().contains("nombrePaciente") && !filtrada.body().contains("numeroColegiado"));
        var fueraSucursal = consultarVentas("id=" + ventaNorte, tokenGerente);
        assertEquals(0, ((Number) JsonPath.read(fueraSucursal.body(), "$.contenido.length()" )).intValue());
        var registradas = consultarVentas("id=" + ventaReciente + "&fecha=" + HOY + "&estado=REGISTRADA", tokenGerente);
        assertEquals(1, ((Number) JsonPath.read(registradas.body(), "$.contenido.length()" )).intValue());
        assertEquals(ventaReciente, ((Number) JsonPath.read(registradas.body(), "$.contenido[0].id")).longValue());
    }

    @Test
    void anularConservaRecetaDescuentoYDevuelveLoteQueVencioDespuesDeLaVenta() throws Exception {
        long producto = producto(true);
        long lote = lote(producto, 1, 5, HOY);
        String ventaJson = "{\"lineas\":[" + linea(producto, 2)
                + "],\"numeroColegiado\":\"12345\",\"nombrePaciente\":\"Paciente Prueba\","
                + "\"clienteAfiliado\":true,\"numeroTarjeta\":\"AF-01\",\"registrarTarjetaNueva\":true}";
        var registro = enviar("/ventas", ventaJson, token);
        long venta = ((Number) JsonPath.read(registro.body(), "$.id")).longValue();
        sql.update("update lote set fecha_vencimiento = ? where id = ?", HOY.minusDays(1), lote);
        double subtotalOriginal = sql.queryForObject("select subtotal from venta where id = ?", Double.class, venta);
        double descuentoOriginal = sql.queryForObject("select descuento from venta where id = ?", Double.class, venta);
        double totalOriginal = sql.queryForObject("select total from venta where id = ?", Double.class, venta);

        var respuesta = anular(venta, "Venta incorrecta", tokenGerente);

        assertEquals(200, respuesta.statusCode(), respuesta.body());
        assertEquals(5, cantidad(lote));
        assertEquals(1, sql.queryForObject("select count(*) from receta where venta_id = ?", Integer.class, venta));
        assertEquals(subtotalOriginal, sql.queryForObject("select subtotal from venta where id = ?", Double.class, venta));
        assertEquals(descuentoOriginal, sql.queryForObject("select descuento from venta where id = ?", Double.class, venta));
        assertEquals(totalOriginal, sql.queryForObject("select total from venta where id = ?", Double.class, venta));
        assertEquals(1, sql.queryForObject("select count(*) from detalle_venta d where d.venta_id = ?", Integer.class, venta));
        assertEquals(1, sql.queryForObject("select count(*) from detalle_venta_lote s join detalle_venta d "
                + "on d.id=s.detalle_venta_id where d.venta_id = ?", Integer.class, venta));
    }

    @Test
    void errorDePersistenciaAlGuardarAuditoria_revierteLaRestitucionYElEstado() throws Exception {
        long producto = producto(false);
        long lote = lote(producto, 1, 4, HOY);
        long venta = ((Number) JsonPath.read(confirmar(token, linea(producto, 2)).body(), "$.id")).longValue();
        sql.execute("""
                create or replace function kan53_fallar_anulacion() returns trigger language plpgsql as $$
                begin raise exception 'fallo de prueba KAN-53 después del UPDATE de lote'; end $$
                """);
        sql.execute("create trigger kan53_fallar_anulacion after update on lote "
                + "for each row execute function kan53_fallar_anulacion()");
        try {
            var respuesta = anular(venta, "Motivo de prueba", tokenGerente);
            assertEquals(500, respuesta.statusCode(), respuesta.body());
            assertEquals(2, cantidad(lote));
            assertEquals("REGISTRADA", sql.queryForObject("select estado from venta where id = ?", String.class, venta));
            assertEquals(0, sql.queryForObject("select count(*) from anulacion where venta_id = ?", Integer.class, venta));
        } finally {
            sql.execute("drop trigger if exists kan53_fallar_anulacion on lote");
            sql.execute("drop function if exists kan53_fallar_anulacion()");
        }
    }

    @RepeatedTest(3)
    void dosAnulacionesSimultaneasSoloDevuelvenUnaVez() throws Exception {
        long producto = producto(false);
        long lote = lote(producto, 1, 5, HOY);
        long venta = ((Number) JsonPath.read(confirmar(token, linea(producto, 2)).body(), "$.id")).longValue();
        var ejecutor = Executors.newFixedThreadPool(2);
        try (var bloqueo = conexiones.getConnection()) {
            bloqueo.setAutoCommit(false);
            try (var lock = bloqueo.prepareStatement("select id from venta where id = ? for update")) {
                lock.setLong(1, venta);
                lock.executeQuery().close();
            }
            CountDownLatch inicio = new CountDownLatch(1);
            Future<HttpResponse<String>> primera = ejecutor.submit(() -> {
                inicio.await();
                return anular(venta, "Primer motivo", tokenGerente);
            });
            Future<HttpResponse<String>> segunda = ejecutor.submit(() -> {
                inicio.await();
                return anular(venta, "Segundo motivo", tokenGerente);
            });
            inicio.countDown();
            // La primera anulación espera por la venta y la segunda por el bloqueo previo del cajero.
            esperarBloqueos("from venta", 1);
            esperarBloqueos("from usuario", 1);
            bloqueo.commit();
            var r1 = primera.get(10, TimeUnit.SECONDS);
            var r2 = segunda.get(10, TimeUnit.SECONDS);
            assertTrue((r1.statusCode() == 200 && r2.statusCode() == 409)
                    || (r1.statusCode() == 409 && r2.statusCode() == 200));
            assertEquals(5, cantidad(lote));
            assertEquals(1, sql.queryForObject("select count(*) from anulacion where venta_id = ?", Integer.class, venta));
        } finally {
            ejecutor.shutdownNow();
        }
    }

    @RepeatedTest(3)
    void ventaYAnulacionConcurrentesSobreElMismoLoteSerializanLasExistencias() throws Exception {
        long producto = producto(false);
        long lote = lote(producto, 1, 2, HOY);
        long venta = ((Number) JsonPath.read(confirmar(token, linea(producto, 1)).body(), "$.id")).longValue();
        var ejecutor = Executors.newFixedThreadPool(2);
        HttpResponse<String> respuestaAnulacion;
        HttpResponse<String> respuestaVenta;
        try (var bloqueo = conexiones.getConnection()) {
            bloqueo.setAutoCommit(false);
            try (var lock = bloqueo.prepareStatement("select id from lote where id = ? for update")) {
                lock.setLong(1, lote);
                try (var fila = lock.executeQuery()) {
                    assertTrue(fila.next());
                }
            }
            CountDownLatch inicio = new CountDownLatch(1);
            Future<HttpResponse<String>> anulacion = ejecutor.submit(() -> {
                inicio.await();
                return anular(venta, "Corrección", tokenGerente);
            });
            Future<HttpResponse<String>> nuevaVenta = ejecutor.submit(() -> {
                inicio.await();
                return confirmar(token, linea(producto, 1));
            });
            inicio.countDown();
            // La anulación espera por el lote; la venta espera por el mismo cajero antes de tocar inventario.
            esperarBloqueos("from lote", 1);
            esperarBloqueos("from usuario", 1);
            bloqueo.commit();
            respuestaAnulacion = anulacion.get(10, TimeUnit.SECONDS);
            respuestaVenta = nuevaVenta.get(10, TimeUnit.SECONDS);
        } finally {
            ejecutor.shutdownNow();
        }

        assertEquals(200, respuestaAnulacion.statusCode(), respuestaAnulacion.body());
        assertEquals(201, respuestaVenta.statusCode(), respuestaVenta.body());
        assertEquals(1, cantidad(lote));
    }

    @RepeatedTest(3)
    void ventasConcurrentesConVariosLotesCompartidosRespetanElOrdenDeBloqueos() throws Exception {
        long productoA = producto(false);
        long productoB = producto(false);
        long loteA = lote(productoA, 1, 1, HOY.plusDays(10));
        long loteB = lote(productoB, 1, 1, HOY.plusDays(10));
        String nombreOtroCajero = "cajero-kan53-compartido-" + sufijo();
        sql.queryForObject("""
                insert into usuario (nombre_completo, nombre_usuario, contrasena_cifrada, rol, sucursal_id)
                select 'Segundo cajero de prueba', ?, contrasena_cifrada, rol, sucursal_id
                from usuario where id = ? returning id
                """, Long.class, nombreOtroCajero, cajero);
        String tokenOtroCajero = iniciarSesion(nombreOtroCajero);
        var ejecutor = Executors.newFixedThreadPool(2);
        try (var bloqueo = conexiones.getConnection()) {
            bloqueo.setAutoCommit(false);
            try (var lock = bloqueo.prepareStatement(
                    "select id from lote where id in (?, ?) order by producto_id, fecha_vencimiento, id for update")) {
                lock.setLong(1, loteA);
                lock.setLong(2, loteB);
                lock.executeQuery().close();
            }
            Future<HttpResponse<String>> primera = ejecutor.submit(() -> confirmar(token,
                    linea(productoB, 1) + "," + linea(productoA, 1)));
            Future<HttpResponse<String>> segunda = ejecutor.submit(() -> confirmar(tokenOtroCajero,
                    linea(productoA, 1) + "," + linea(productoB, 1)));
            esperarBloqueos("from lote", 2);
            bloqueo.commit();
            var r1 = primera.get(10, TimeUnit.SECONDS);
            var r2 = segunda.get(10, TimeUnit.SECONDS);
            assertTrue((r1.statusCode() == 201 && r2.statusCode() == 409)
                    || (r1.statusCode() == 409 && r2.statusCode() == 201));
            assertEquals(0, cantidad(loteA));
            assertEquals(0, cantidad(loteB));
            assertEquals(2, sql.queryForObject("select count(*) from venta v join detalle_venta d "
                    + "on d.venta_id=v.id where d.producto_id in (?, ?)", Integer.class, productoA, productoB));
        } finally {
            ejecutor.shutdownNow();
        }
    }

    @Test
    void endpointDeAnulacionAplicaRolesValidacionesYSucursalSinEfectos() throws Exception {
        long producto = producto(false);
        long lote = lote(producto, 1, 5, HOY);
        long venta = ((Number) JsonPath.read(confirmar(token, linea(producto, 2)).body(), "$.id")).longValue();
        String tokenNorte = iniciarSesion("gerente.norte");
        String tokenBodeguero = iniciarSesion("bodeguero.centro");
        String tokenAdmin = iniciarSesion("admin", "Admin-2026");
        var respuestaCajero = anular(venta, "Motivo", token);
        assertEquals(403, respuestaCajero.statusCode());
        assertTrue(respuestaCajero.body().contains("Únicamente el gerente puede anular ventas."));
        assertEquals(403, anular(venta, "Motivo", tokenNorte).statusCode());
        assertEquals(403, anular(venta, "Motivo", tokenBodeguero).statusCode());
        assertEquals(403, anular(venta, "Motivo", tokenAdmin).statusCode());
        assertEquals(401, anular(venta, "Motivo", null).statusCode());
        assertEquals(400, anular(venta, "", tokenGerente).statusCode());
        assertEquals(400, anular(venta, "   ", tokenGerente).statusCode());
        assertEquals(400, anular(venta, "x".repeat(251), tokenGerente).statusCode());
        assertEquals(404, anular(999999999L, "Motivo", tokenGerente).statusCode());
        assertEquals(3, cantidad(lote));
        assertEquals("REGISTRADA", sql.queryForObject("select estado from venta where id=?", String.class, venta));
        assertEquals(0, sql.queryForObject("select count(*) from anulacion where venta_id=?", Integer.class, venta));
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
    void afiliacionCreaTarjetaActivaYLaReutilizaEnVentasSiguientes() throws Exception {
        long producto = producto(false);
        long lote = lote(producto, 1, 20, HOY);
        String numeroTarjeta = "TARJETA-" + sufijo();
        String solicitud = "{\"lineas\":[" + linea(producto, 10)
                + "],\"clienteAfiliado\":true,\"numeroTarjeta\":\" " + numeroTarjeta + " \"}";

        var noRegistrada = enviar("/ventas", solicitud, token);

        assertEquals(409, noRegistrada.statusCode(), noRegistrada.body());
        assertEquals("TARJETA_NO_REGISTRADA", JsonPath.read(noRegistrada.body(), "$.codigo"));
        assertEquals(20, cantidad(lote));
        assertEquals(0, ventas(cajero));
        assertEquals(0, sql.queryForObject(
                "select count(*) from tarjeta_afiliacion where numero_tarjeta = ?", Integer.class, numeroTarjeta));

        String solicitudConfirmada = "{\"lineas\":[" + linea(producto, 10)
                + "],\"clienteAfiliado\":true,\"numeroTarjeta\":\" " + numeroTarjeta
                + " \",\"registrarTarjetaNueva\":true}";
        var respuesta = enviar("/ventas", solicitudConfirmada, token);

        assertEquals(201, respuesta.statusCode(), respuesta.body());
        long venta = ((Number) JsonPath.read(respuesta.body(), "$.id")).longValue();
        assertEquals(200.00, ((Number) JsonPath.read(respuesta.body(), "$.subtotal")).doubleValue());
        assertEquals(20.00, ((Number) JsonPath.read(respuesta.body(), "$.descuento")).doubleValue());
        assertEquals(180.00, ((Number) JsonPath.read(respuesta.body(), "$.total")).doubleValue());
        Long tarjeta = sql.queryForObject("select tarjeta_afiliacion_id from venta where id = ?", Long.class, venta);
        assertEquals(numeroTarjeta, sql.queryForObject(
                "select numero_tarjeta from tarjeta_afiliacion where id = ?", String.class, tarjeta));
        assertEquals(true, sql.queryForObject(
                "select activa from tarjeta_afiliacion where id = ?", Boolean.class, tarjeta));
        assertEquals(20.00, sql.queryForObject("select descuento from venta where id = ?", Double.class, venta));
        assertEquals(10, cantidad(lote));

        var segundaVenta = enviar("/ventas", solicitud, token);

        assertEquals(201, segundaVenta.statusCode(), segundaVenta.body());
        long ventaPosterior = ((Number) JsonPath.read(segundaVenta.body(), "$.id")).longValue();
        assertEquals(tarjeta, sql.queryForObject(
                "select tarjeta_afiliacion_id from venta where id = ?", Long.class, ventaPosterior));
        assertEquals(1, sql.queryForObject(
                "select count(*) from tarjeta_afiliacion where numero_tarjeta = ?", Integer.class, numeroTarjeta));
        assertEquals(0, cantidad(lote));
    }

    @Test
    void afiliacionConTarjetaInactiva_seRechazaSinGuardarVentaNiDescontar() throws Exception {
        long producto = producto(false);
        long lote = lote(producto, 1, 5, HOY);
        String numeroTarjeta = "TARJETA-INACTIVA-" + sufijo();
        sql.update("insert into tarjeta_afiliacion (numero_tarjeta, activa) values (?, false)", numeroTarjeta);

        var respuesta = enviar("/ventas", "{\"lineas\":[" + linea(producto, 1)
                + "],\"clienteAfiliado\":true,\"numeroTarjeta\":\"" + numeroTarjeta + "\"}", token);

        assertEquals(400, respuesta.statusCode(), respuesta.body());
        assertEquals("La tarjeta de afiliación está inactiva.",
                JsonPath.read(respuesta.body(), "$.campos.numeroTarjeta"));
        assertEquals(5, cantidad(lote));
        assertEquals(0, ventas(cajero));
    }

    @Test
    void compraRechazadaNoDejaUnaTarjetaNuevaSinVenta() throws Exception {
        long producto = producto(false);
        long lote = lote(producto, 1, 1, HOY);
        String numeroTarjeta = "TARJETA-SIN-VENTA-" + sufijo();

        var respuesta = enviar("/ventas", "{\"lineas\":[" + linea(producto, 2)
                + "],\"clienteAfiliado\":true,\"numeroTarjeta\":\"" + numeroTarjeta
                + "\",\"registrarTarjetaNueva\":true}", token);

        assertEquals(409, respuesta.statusCode(), respuesta.body());
        assertEquals("EXISTENCIA_INSUFICIENTE", JsonPath.read(respuesta.body(), "$.codigo"));
        assertEquals(1, cantidad(lote));
        assertEquals(0, ventas(cajero));
        assertEquals(0, sql.queryForObject(
                "select count(*) from tarjeta_afiliacion where numero_tarjeta = ?", Integer.class, numeroTarjeta));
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
        var cierre = enviar("/caja/turno/cierre", "{\"efectivoDeclarado\":0}", token);
        assertEquals(201, cierre.statusCode(), cierre.body());

        var respuesta = confirmar(token, linea(producto, 1));

        assertEquals(409, respuesta.statusCode());
        assertEquals("TURNO_CERRADO", JsonPath.read(respuesta.body(), "$.codigo"));
        assertEquals(5, cantidad(lote));
        assertEquals(0, ventas(cajero));

        String nombreOtroCajero = "cajero-kan53-abierto-" + sufijo();
        long otroCajero = sql.queryForObject("""
                insert into usuario (nombre_completo, nombre_usuario, contrasena_cifrada, rol, sucursal_id)
                select 'Cajero con turno abierto', ?, contrasena_cifrada, 'CAJERO', sucursal_id
                from usuario where id = ? returning id
                """, Long.class, nombreOtroCajero, cajero);
        String otroToken = iniciarSesion(nombreOtroCajero);
        long otroProducto = producto(false);
        long otroLote = lote(otroProducto, 1, 3, HOY.plusDays(1));
        var ventaTurnoAbierto = confirmar(otroToken, linea(otroProducto, 1));
        assertEquals(201, ventaTurnoAbierto.statusCode(), ventaTurnoAbierto.body());
        assertEquals(2, cantidad(otroLote));
        assertEquals(1, ventas(otroCajero));
    }

    private String iniciarSesion(String usuario) throws Exception {
        return iniciarSesion(usuario, "Ejemplo-2026");
    }

    private String iniciarSesion(String usuario, String contrasena) throws Exception {
        var respuesta = enviar("/autenticacion/inicio", """
                {"nombreUsuario":"%s","contrasena":"%s"}
                """.formatted(usuario, contrasena), null);
        assertEquals(200, respuesta.statusCode(), respuesta.body());
        return JsonPath.read(respuesta.body(), "$.token");
    }

    private HttpResponse<String> confirmar(String tokenVenta, String lineas) throws Exception {
        return enviar("/ventas", "{\"lineas\":[" + lineas + "]}", tokenVenta);
    }

    private HttpResponse<String> anular(long venta, String motivo, String tokenGerente) throws Exception {
        return enviar("/ventas/" + venta + "/anulacion", "{\"motivo\":\"" + motivo + "\"}", tokenGerente);
    }

    private HttpResponse<String> consultarVentas(String parametros, String tokenGerente) throws Exception {
        var solicitud = HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + "/api/ventas?" + parametros))
                .timeout(Duration.ofSeconds(20)).header("Authorization", "Bearer " + tokenGerente).GET();
        return HTTP.send(solicitud.build(), HttpResponse.BodyHandlers.ofString());
    }

    private void esperarBloqueos(String tabla, int esperados) throws InterruptedException {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < limite) {
            int bloqueadas = sql.queryForObject("""
                    select count(*) from pg_stat_activity
                    where datname = current_database() and wait_event_type = 'Lock'
                        and lower(query) like ?
                    """, Integer.class, "%" + tabla.replace("from ", "") + "%");
            if (bloqueadas >= esperados) {
                return;
            }
            java.util.concurrent.locks.LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(10));
        }
        throw new AssertionError("PostgreSQL no mostró " + esperados + " solicitudes esperando " + tabla
                + "; actividad: " + sql.queryForList("select wait_event_type, query from pg_stat_activity "
                        + "where datname=current_database() and pid <> pg_backend_pid()"));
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
            java.util.concurrent.locks.LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(10));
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
