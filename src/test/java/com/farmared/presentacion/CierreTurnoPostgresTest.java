package com.farmared.presentacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

import com.farmared.dominio.excepcion.CierreTurnoDuplicadoException;
import com.farmared.dominio.modelo.ResultadoCierre;
import com.farmared.dominio.modelo.Rol;
import com.farmared.repositorio.CierreTurnoRepository;
import com.farmared.servicio.CierreTurnoService;
import com.farmared.servicio.dto.SolicitudCierreTurno;
import com.farmared.servicio.dto.UsuarioActual;
import com.jayway.jsonpath.JsonPath;

/** Pruebas opcionales, limitadas a farmared_kan58_test. */
@ExtendWith(CierreTurnoPostgresTest.ActivacionPostgres.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=${FARMARED_KAN58_DB_URL:jdbc:postgresql://localhost:5439/farmared_kan58_test}",
        "spring.datasource.username=${FARMARED_KAN58_DB_USUARIO:farmared}",
        "spring.datasource.password=${FARMARED_KAN58_DB_CONTRASENA:farmared_dev}",
        "farmared.jwt.clave=clave-local-exclusiva-para-pruebas-kan58",
        "farmared.admin.usuario=admin", "farmared.admin.contrasena=Admin-2026"
})
class CierreTurnoPostgresTest {

    static final class ActivacionPostgres implements ExecutionCondition {
        @Override
        public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
            return "true".equalsIgnoreCase(System.getenv("FARMARED_KAN58_POSTGRES"))
                    ? ConditionEvaluationResult.enabled("Pruebas PostgreSQL KAN-58 habilitadas")
                    : ConditionEvaluationResult.disabled("Defina FARMARED_KAN58_POSTGRES=true para habilitarlas");
        }
    }

    @Autowired private JdbcTemplate sql;
    @Autowired private DataSource conexiones;
    @Autowired private CierreTurnoRepository cierres;
    @Autowired private CierreTurnoService servicio;
    @LocalServerPort private int puerto;

    private Long cajero;
    private UsuarioActual actual;
    private LocalDate hoy;
    private String token;
    private String tokenGerente;
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    @BeforeEach
    void prepararCajeroAislado() throws Exception {
        String baseConfigurada = baseDeDatosConfigurada();
        String baseActual = sql.queryForObject("select current_database()", String.class);
        assertEquals("farmared_kan58_test", baseConfigurada,
                "KAN-58 solo puede conectarse a su base de pruebas aislada.");
        assertEquals(baseConfigurada, baseActual,
                "La base conectada debe coincidir con FARMARED_KAN58_DB_URL.");
        try (var conexion = conexiones.getConnection()) {
            assertTrue(conexion.getMetaData().getURL().contains("farmared_kan58_test"));
        }
        String usuario = "cajero-kan58-" + UUID.randomUUID();
        cajero = sql.queryForObject("""
                insert into usuario (nombre_completo, nombre_usuario, contrasena_cifrada, rol, sucursal_id)
                select 'Cajero KAN-58', ?, contrasena_cifrada, 'CAJERO', sucursal_id
                from usuario where nombre_usuario = 'cajero.centro'
                returning id
                """, Long.class, usuario);
        Long sucursal = sql.queryForObject("select sucursal_id from usuario where id = ?", Long.class, cajero);
        actual = new UsuarioActual(cajero, usuario, Rol.CAJERO, sucursal, UUID.randomUUID());
        hoy = LocalDate.now(Clock.system(ZoneId.of("America/Guatemala")));
        token = iniciarSesion(usuario);
        String gerente = "gerente-kan58-" + UUID.randomUUID();
        sql.update("insert into usuario (nombre_completo, nombre_usuario, contrasena_cifrada, rol, sucursal_id) "
                + "select 'Gerente KAN-58', ?, contrasena_cifrada, 'GERENTE', sucursal_id "
                + "from usuario where nombre_usuario = 'gerente.centro'", gerente);
        tokenGerente = iniciarSesion(gerente);
    }

    @Test
    void apiC1RegistraMilQuetzalesYGetDevuelveElCierrePersistido() throws Exception {
        Long tarjeta = crearTarjeta();
        insertarVenta(hoy.atTime(9, 0), "250.00", "0.00", "250.00", "REGISTRADA", null);
        insertarVenta(hoy.atTime(11, 0), "500.00", "50.00", "450.00", "REGISTRADA", tarjeta);
        insertarVenta(hoy.atTime(15, 0), "300.00", "0.00", "300.00", "REGISTRADA", null);

        var post = enviar("POST", "/api/caja/turno/cierre", """
                {"efectivoDeclarado":1000.00,"cajeroId":9999,"sucursalId":9999,"fecha":"2020-01-01",
                 "totalVendido":0,"diferencia":999,"resultado":"SOBRANTE"}
                """);
        assertEquals(201, post.statusCode(), post.body());
        assertEquals("CERRADO", JsonPath.read(post.body(), "$.estado"));
        assertEquals(hoy.toString(), JsonPath.read(post.body(), "$.fecha"));
        assertEquals(1000.00, ((Number) JsonPath.read(post.body(), "$.totalVendido")).doubleValue());
        assertEquals(1000.00, ((Number) JsonPath.read(post.body(), "$.efectivoDeclarado")).doubleValue());
        assertEquals(0.00, ((Number) JsonPath.read(post.body(), "$.diferencia")).doubleValue());
        assertEquals("CUADRADA", JsonPath.read(post.body(), "$.resultado"));
        assertEquals(1, contarCierres());
        assertEquals(cajero, sql.queryForObject("select cajero_id from cierre_turno where cajero_id = ? and fecha = ?",
                Long.class, cajero, hoy));
        assertEquals(actual.sucursalId(), sql.queryForObject(
                "select sucursal_id from cierre_turno where cajero_id = ? and fecha = ?", Long.class, cajero, hoy));
        var get = enviar("GET", "/api/caja/turno", null);
        assertEquals(200, get.statusCode(), get.body());
        assertEquals(post.body(), get.body());
    }

    @Test
    void apiC2PermiteFaltanteYApiC3RechazaSegundoCierreSinCambiarOriginal() throws Exception {
        insertarVenta(hoy.atTime(10, 0), "1000.00", "0.00", "1000.00", "REGISTRADA", null);
        var primero = enviar("POST", "/api/caja/turno/cierre", "{\"efectivoDeclarado\":950.00}");
        assertEquals(201, primero.statusCode(), primero.body());
        assertEquals(-50.00, ((Number) JsonPath.read(primero.body(), "$.diferencia")).doubleValue());
        assertEquals("FALTANTE", JsonPath.read(primero.body(), "$.resultado"));
        var segundo = enviar("POST", "/api/caja/turno/cierre", "{\"efectivoDeclarado\":1050.00}");
        assertEquals(409, segundo.statusCode(), segundo.body());
        assertTrue(segundo.body().contains("Ya existe un cierre para esta fecha."));
        assertEquals(1, contarCierres());
        assertEquals(new BigDecimal("950.00"), sql.queryForObject(
                "select efectivo_declarado from cierre_turno where cajero_id = ? and fecha = ?", BigDecimal.class,
                cajero, hoy));
        assertEquals(new BigDecimal("1000.00"), sql.queryForObject(
                "select total_vendido from cierre_turno where cajero_id = ? and fecha = ?", BigDecimal.class,
                cajero, hoy));
    }

    @Test
    void apiC4RechazaImportesInvalidosSinPersistirCierres() throws Exception {
        for (String body : new String[] {"", "{}", "{\"efectivoDeclarado\":null}",
                "{\"efectivoDeclarado\":-1}", "{\"efectivoDeclarado\":1.001}",
                "{\"efectivoDeclarado\":100000000.00}", "{\"efectivoDeclarado\":\"abc\"}",
                "{\"efectivoDeclarado\":\"\"}"}) {
            var respuesta = enviar("POST", "/api/caja/turno/cierre", body);
            assertEquals(400, respuesta.statusCode(), body + " => " + respuesta.body());
        }
        assertEquals(0, contarCierres());
    }

    @Test
    void apiAceptaTodosLosImportesValidosDentroDelRangoMonetario() throws Exception {
        String[] importes = {"0", "0.00", "0.01", "950.50", "1000.00", "99999999.99"};
        for (int indice = 0; indice < importes.length; indice++) {
            if (indice > 0) {
                usarNuevoCajero();
            }
            var respuesta = enviar("POST", "/api/caja/turno/cierre",
                    "{\"efectivoDeclarado\":" + importes[indice] + "}");
            assertEquals(201, respuesta.statusCode(), importes[indice] + " => " + respuesta.body());
            assertEquals(0, new BigDecimal(JsonPath.read(respuesta.body(), "$.efectivoDeclarado").toString())
                    .compareTo(new BigDecimal(importes[indice])));
        }
    }

    @Test
    void apiCierraSinVentasConCeroYPermiteSobranteEnOtroCajero() throws Exception {
        var cuadrada = enviar("POST", "/api/caja/turno/cierre", "{\"efectivoDeclarado\":0.00}");
        assertEquals(201, cuadrada.statusCode(), cuadrada.body());
        assertEquals(0, new BigDecimal(JsonPath.read(cuadrada.body(), "$.totalVendido").toString())
                .compareTo(BigDecimal.ZERO));
        assertEquals("CUADRADA", JsonPath.read(cuadrada.body(), "$.resultado"));

        usarNuevoCajero();
        var sobrante = enviar("POST", "/api/caja/turno/cierre", "{\"efectivoDeclarado\":50.00}");
        assertEquals(201, sobrante.statusCode(), sobrante.body());
        assertEquals(0, new BigDecimal(JsonPath.read(sobrante.body(), "$.diferencia").toString())
                .compareTo(new BigDecimal("50.00")));
        assertEquals("SOBRANTE", JsonPath.read(sobrante.body(), "$.resultado"));
    }

    @Test
    void sumaPostgresqlConCentavosConservaDiferenciaDeUnCentavo() throws Exception {
        insertarVenta(hoy.atTime(12, 0), "0.02", "0.00", "0.02", "REGISTRADA", null);
        var respuesta = enviar("POST", "/api/caja/turno/cierre", "{\"efectivoDeclarado\":0.01}");
        assertEquals(201, respuesta.statusCode(), respuesta.body());
        assertEquals(0, new BigDecimal(JsonPath.read(respuesta.body(), "$.totalVendido").toString())
                .compareTo(new BigDecimal("0.02")));
        assertEquals(0, new BigDecimal(JsonPath.read(respuesta.body(), "$.diferencia").toString())
                .compareTo(new BigDecimal("-0.01")));
        assertEquals("FALTANTE", JsonPath.read(respuesta.body(), "$.resultado"));
    }

    @Test
    void apiRechazaSumaDiariaSuperiorADecimalDiezDosSinPersistirla() throws Exception {
        insertarVenta(hoy.atTime(9, 0), "60000000.00", "0.00", "60000000.00", "REGISTRADA", null);
        insertarVenta(hoy.atTime(10, 0), "60000000.00", "0.00", "60000000.00", "REGISTRADA", null);
        var respuesta = enviar("POST", "/api/caja/turno/cierre", "{\"efectivoDeclarado\":0}");
        assertEquals(409, respuesta.statusCode(), respuesta.body());
        assertEquals("TOTAL_VENDIDO_FUERA_DE_RANGO", JsonPath.read(respuesta.body(), "$.codigo"));
        assertTrue(respuesta.body().contains("supera el máximo"));
        assertEquals(0, contarCierres());
    }

    @Test
    void sumaTotalFinalExcluyeAnuladaYRespetaLimitesDelDia() {
        Long tarjeta = crearTarjeta();
        insertarVenta(hoy.minusDays(1).atTime(23, 59, 59, 999_999_000), "40.00", "0.00", "40.00",
                "REGISTRADA", null);
        insertarVenta(hoy.atStartOfDay(), "100.00", "10.00", "90.00", "REGISTRADA", tarjeta);
        insertarVenta(hoy.atTime(12, 0), "70.00", "0.00", "70.00", "ANULADA", null);
        insertarVenta(hoy.atTime(23, 59, 59, 999_999_000), "8.00", "0.00", "8.00", "REGISTRADA", null);
        insertarVenta(hoy.plusDays(1).atStartOfDay(), "25.00", "0.00", "25.00", "REGISTRADA", null);
        sql.update("insert into receta (venta_id, numero_colegiado, nombre_paciente) "
                + "select id, 'COL-58', 'Paciente de prueba' from venta where cajero_id = ? and total = 90.00", cajero);

        var resultado = servicio.cerrar(actual, new SolicitudCierreTurno(new BigDecimal("98.00")));

        assertEquals(new BigDecimal("98.00"), resultado.totalVendido());
        assertEquals(ResultadoCierre.CUADRADA, resultado.resultado());
        assertEquals(resultado, servicio.consultar(actual));
    }

    @Test
    void dosCierresSimultaneosSeSerializanSobreLaFilaDelCajero() throws Exception {
        var salida = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch listos = new CountDownLatch(2);
            CountDownLatch iniciar = new CountDownLatch(1);
            var primero = salida.submit(() -> cerrarTrasBarrera(listos, iniciar));
            var segundo = salida.submit(() -> cerrarTrasBarrera(listos, iniciar));
            assertTrue(listos.await(10, TimeUnit.SECONDS));
            iniciar.countDown();
            Object a = primero.get(20, TimeUnit.SECONDS);
            Object b = segundo.get(20, TimeUnit.SECONDS);
            assertEquals(1, java.util.stream.Stream.of(a, b).filter(com.farmared.servicio.dto.DatosTurno.class::isInstance).count());
            assertEquals(1, java.util.stream.Stream.of(a, b).filter(CierreTurnoDuplicadoException.class::isInstance).count());
            assertTrue(cierres.existsByCajero_IdAndFecha(cajero, hoy));
        } finally {
            salida.shutdownNow();
        }
    }

    @RepeatedTest(3)
    void ventaQueTomaPrimeroElBloqueoSeConfirmaYQuedaIncluidaEnElCierre() throws Exception {
        long producto = producto(false);
        long lote = lote(producto, 5);
        var bloqueo = conexiones.getConnection();
        bloqueo.setAutoCommit(false);
        try (var lock = bloqueo.prepareStatement("select id from lote where id = ? for update")) {
            lock.setLong(1, lote);
            lock.executeQuery().close();
            var ejecutor = Executors.newFixedThreadPool(2);
            try {
                Future<HttpResponse<String>> venta = ejecutor.submit(() -> confirmar(token, linea(producto, 1)));
                esperarBloqueos("from lote", 1);
                Future<?> cierre = ejecutor.submit(() -> servicio.cerrar(actual,
                        new SolicitudCierreTurno(new BigDecimal("20.00"))));
                esperarBloqueos("from usuario", 1);
                bloqueo.commit();
                var respuestaVenta = venta.get(15, TimeUnit.SECONDS);
                var resultadoCierre = cierre.get(15, TimeUnit.SECONDS);
                assertEquals(201, respuestaVenta.statusCode(), respuestaVenta.body());
                assertEquals(new BigDecimal("20.00"), ((com.farmared.servicio.dto.DatosTurno) resultadoCierre).totalVendido());
                assertEquals(4, cantidad(lote));
            } finally {
                ejecutor.shutdownNow();
            }
        } finally {
            bloqueo.close();
        }
    }

    @RepeatedTest(3)
    void cierreQueTomaPrimeroElBloqueoRechazaVentaSinDescontarInventario() throws Exception {
        long producto = producto(false);
        long lote = lote(producto, 5);
        String sufijo = UUID.randomUUID().toString().replace("-", "");
        long llave = Math.abs(UUID.randomUUID().getMostSignificantBits());
        String funcion = "kan58_barrera_cierre_" + sufijo;
        String trigger = "kan58_trigger_cierre_" + sufijo;
        crearBarreraDeCierre(llave, funcion, trigger);
        try (var barrera = conexiones.getConnection()) {
            barrera.createStatement().execute("select pg_advisory_lock(" + llave + ")");
            var ejecutor = Executors.newFixedThreadPool(2);
            try {
                Future<?> cierre = ejecutor.submit(() -> servicio.cerrar(actual,
                        new SolicitudCierreTurno(BigDecimal.ZERO)));
                esperarBloqueos("cierre_turno", 1);
                Future<HttpResponse<String>> venta = ejecutor.submit(() -> confirmar(token, linea(producto, 1)));
                esperarBloqueos("from usuario", 1);
                barrera.createStatement().execute("select pg_advisory_unlock(" + llave + ")");
                var resultado = cierre.get(15, TimeUnit.SECONDS);
                var respuestaVenta = venta.get(15, TimeUnit.SECONDS);
                assertEquals(0, ((com.farmared.servicio.dto.DatosTurno) resultado).totalVendido()
                        .compareTo(BigDecimal.ZERO));
                assertEquals(409, respuestaVenta.statusCode(), respuestaVenta.body());
                assertEquals("TURNO_CERRADO", JsonPath.read(respuestaVenta.body(), "$.codigo"));
                assertEquals(5, cantidad(lote));
                assertEquals(0, sql.queryForObject("select count(*) from venta where cajero_id = ?", Integer.class, cajero));
            } finally {
                ejecutor.shutdownNow();
            }
        } finally {
            eliminarBarreraDeCierre(funcion, trigger);
        }
    }

    @RepeatedTest(3)
    void anulacionQueTomaPrimeroElBloqueoSeCompletaYSeExcluyeDelCierre() throws Exception {
        long producto = producto(false);
        long lote = lote(producto, 5);
        var registrada = confirmar(token, linea(producto, 1));
        assertEquals(201, registrada.statusCode(), registrada.body());
        long ventaId = ((Number) JsonPath.read(registrada.body(), "$.id")).longValue();
        var bloqueo = conexiones.getConnection();
        bloqueo.setAutoCommit(false);
        try (var lock = bloqueo.prepareStatement("select id from lote where id = ? for update")) {
            lock.setLong(1, lote);
            lock.executeQuery().close();
            var ejecutor = Executors.newFixedThreadPool(2);
            try {
                Future<HttpResponse<String>> anulacion = ejecutor.submit(() -> anular(ventaId));
                esperarBloqueos("from lote", 1);
                Future<?> cierre = ejecutor.submit(() -> servicio.cerrar(actual,
                        new SolicitudCierreTurno(BigDecimal.ZERO)));
                esperarBloqueos("from usuario", 1);
                bloqueo.commit();
                var respuestaAnulacion = anulacion.get(15, TimeUnit.SECONDS);
                var resultadoCierre = cierre.get(15, TimeUnit.SECONDS);
                assertEquals(200, respuestaAnulacion.statusCode(), respuestaAnulacion.body());
                assertEquals(0, ((com.farmared.servicio.dto.DatosTurno) resultadoCierre).totalVendido()
                        .compareTo(BigDecimal.ZERO));
                assertEquals("ANULADA", sql.queryForObject("select estado from venta where id = ?", String.class, ventaId));
                assertEquals(5, cantidad(lote));
            } finally {
                ejecutor.shutdownNow();
            }
        } finally {
            bloqueo.close();
        }
    }

    @RepeatedTest(3)
    void cierreQueTomaPrimeroElBloqueoConservaTotalAunqueAnulacionPosteriorSePermita() throws Exception {
        long producto = producto(false);
        long lote = lote(producto, 5);
        var registrada = confirmar(token, linea(producto, 1));
        assertEquals(201, registrada.statusCode(), registrada.body());
        long ventaId = ((Number) JsonPath.read(registrada.body(), "$.id")).longValue();
        String sufijo = UUID.randomUUID().toString().replace("-", "");
        long llave = Math.abs(UUID.randomUUID().getMostSignificantBits());
        String funcion = "kan58_barrera_anulacion_" + sufijo;
        String trigger = "kan58_trigger_anulacion_" + sufijo;
        crearBarreraDeCierre(llave, funcion, trigger);
        try (var barrera = conexiones.getConnection()) {
            barrera.createStatement().execute("select pg_advisory_lock(" + llave + ")");
            var ejecutor = Executors.newFixedThreadPool(2);
            try {
                Future<?> cierre = ejecutor.submit(() -> servicio.cerrar(actual,
                        new SolicitudCierreTurno(new BigDecimal("20.00"))));
                esperarBloqueos("cierre_turno", 1);
                Future<HttpResponse<String>> anulacion = ejecutor.submit(() -> anular(ventaId));
                esperarBloqueos("from usuario", 1);
                barrera.createStatement().execute("select pg_advisory_unlock(" + llave + ")");
                var resultado = cierre.get(15, TimeUnit.SECONDS);
                var respuestaAnulacion = anulacion.get(15, TimeUnit.SECONDS);
                assertEquals(new BigDecimal("20.00"), ((com.farmared.servicio.dto.DatosTurno) resultado).totalVendido());
                assertEquals(200, respuestaAnulacion.statusCode(), respuestaAnulacion.body());
                assertEquals(new BigDecimal("20.00"), sql.queryForObject(
                        "select total_vendido from cierre_turno where cajero_id = ? and fecha = ?", BigDecimal.class,
                        cajero, hoy));
                assertEquals("ANULADA", sql.queryForObject("select estado from venta where id = ?", String.class, ventaId));
                assertEquals(5, cantidad(lote));
            } finally {
                ejecutor.shutdownNow();
            }
        } finally {
            eliminarBarreraDeCierre(funcion, trigger);
        }
    }

    @RepeatedTest(3)
    void cajerosDistintosCierranSinEsperarElBloqueoDelOtroCajero() throws Exception {
        Long cajeroDos = crearCajeroAdicional();
        UsuarioActual actualDos = usuarioActual(cajeroDos);
        var bloqueo = conexiones.getConnection();
        bloqueo.setAutoCommit(false);
        try (var lock = bloqueo.prepareStatement("select id from usuario where id = ? for update")) {
            lock.setLong(1, cajero);
            lock.executeQuery().close();
            var ejecutor = Executors.newFixedThreadPool(2);
            try {
                Future<?> primero = ejecutor.submit(() -> servicio.cerrar(actual,
                        new SolicitudCierreTurno(BigDecimal.ZERO)));
                esperarBloqueos("from usuario", 1);
                Future<?> segundo = ejecutor.submit(() -> servicio.cerrar(actualDos,
                        new SolicitudCierreTurno(BigDecimal.ZERO)));
                var resultadoSegundo = segundo.get(10, TimeUnit.SECONDS);
                assertEquals(hoy, ((com.farmared.servicio.dto.DatosTurno) resultadoSegundo).fecha());
                assertTrue(cierres.existsByCajero_IdAndFecha(cajeroDos, hoy));
                assertFalse(primero.isDone(), "El primer cierre debe seguir esperando su propio cajero.");
                bloqueo.commit();
                assertTrue(primero.get(10, TimeUnit.SECONDS) instanceof com.farmared.servicio.dto.DatosTurno);
                assertEquals(2, sql.queryForObject("select count(*) from cierre_turno where fecha = ? and cajero_id in (?, ?)",
                        Integer.class, hoy, cajero, cajeroDos));
            } finally {
                ejecutor.shutdownNow();
            }
        } finally {
            bloqueo.close();
        }
    }

    @Test
    void fallaAlPersistirRevierteElCierreCompleto() {
        String sufijo = UUID.randomUUID().toString().replace("-", "");
        String funcion = "kan58_fallar_" + sufijo;
        String trigger = "kan58_trigger_" + sufijo;
        sql.execute("create function " + funcion + "() returns trigger language plpgsql as $$ "
                + "begin raise exception 'fallo de prueba KAN-58'; end; $$");
        sql.execute("create trigger " + trigger + " before insert on cierre_turno "
                + "for each row execute function " + funcion + "()");
        try {
            assertThrows(RuntimeException.class,
                    () -> servicio.cerrar(actual, new SolicitudCierreTurno(BigDecimal.ZERO)));
            assertFalse(cierres.existsByCajero_IdAndFecha(cajero, hoy));
        } finally {
            sql.execute("drop trigger " + trigger + " on cierre_turno");
            sql.execute("drop function " + funcion + "()");
        }
    }

    private Object cerrarTrasBarrera(CountDownLatch listos, CountDownLatch iniciar) {
        listos.countDown();
        try {
            if (!iniciar.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("La barrera de concurrencia no se liberó.");
            }
            return servicio.cerrar(actual, new SolicitudCierreTurno(BigDecimal.ZERO));
        } catch (CierreTurnoDuplicadoException error) {
            return error;
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(error);
        }
    }

    private void insertarVenta(java.time.LocalDateTime fecha, String subtotal, String descuento, String total,
            String estado, Long tarjeta) {
        sql.update("""
                insert into venta (fecha_hora, subtotal, descuento, total, estado, cajero_id, sucursal_id,
                                   tarjeta_afiliacion_id)
                select ?, ?, ?, ?, ?, id, sucursal_id, ? from usuario where id = ?
                """, fecha, new BigDecimal(subtotal), new BigDecimal(descuento), new BigDecimal(total), estado,
                tarjeta, cajero);
    }

    private HttpResponse<String> confirmar(String tokenVenta, String lineas) throws Exception {
        return enviarConToken("POST", "/api/ventas", "{\"lineas\":[" + lineas + "]}", tokenVenta);
    }

    private HttpResponse<String> anular(long ventaId) throws Exception {
        return enviarConToken("POST", "/api/ventas/" + ventaId + "/anulacion",
                "{\"motivo\":\"Prueba concurrente KAN-58\"}", tokenGerente);
    }

    private HttpResponse<String> enviarConToken(String metodo, String ruta, String cuerpo, String credencial)
            throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + ruta))
                .header("Content-Type", "application/json")
                .timeout(java.time.Duration.ofSeconds(20));
        if (credencial != null) {
            builder.header("Authorization", "Bearer " + credencial);
        }
        if ("GET".equals(metodo)) {
            builder.GET();
        } else {
            builder.POST(HttpRequest.BodyPublishers.ofString(cuerpo));
        }
        return HTTP.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private long producto(boolean requiereReceta) {
        String codigo = "KAN58-" + UUID.randomUUID().toString().substring(0, 12);
        return sql.queryForObject("insert into producto (codigo, nombre, presentacion, precio, categoria, requiere_receta) "
                + "values (?, ?, 'Prueba', 20.00, 'Prueba', ?) returning id", Long.class, codigo, codigo,
                requiereReceta);
    }

    private long lote(long producto, int unidades) {
        String numero = "L58-" + UUID.randomUUID().toString().substring(0, 12);
        return sql.queryForObject("insert into lote (numero, cantidad, costo, fecha_vencimiento, producto_id, "
                + "sucursal_id, proveedor_id) values (?, ?, 1.00, ?, ?, ?, 1) returning id", Long.class, numero,
                unidades, hoy.plusDays(30), producto, actual.sucursalId());
    }

    private static String linea(long producto, int cantidad) {
        return "{\"productoId\":" + producto + ",\"cantidad\":" + cantidad + "}";
    }

    private Long crearCajeroAdicional() {
        String usuario = "k58p-" + UUID.randomUUID();
        return sql.queryForObject("insert into usuario (nombre_completo, nombre_usuario, contrasena_cifrada, rol, "
                + "sucursal_id) select 'Cajero paralelo KAN-58', ?, contrasena_cifrada, 'CAJERO', sucursal_id "
                + "from usuario where id = ? returning id", Long.class, usuario, cajero);
    }

    private UsuarioActual usuarioActual(Long id) {
        return sql.queryForObject("select id, nombre_usuario, sucursal_id from usuario where id = ?", (rs, row) ->
                new UsuarioActual(rs.getLong("id"), rs.getString("nombre_usuario"), Rol.CAJERO,
                        rs.getLong("sucursal_id"), UUID.randomUUID()), id);
    }

    private void esperarBloqueos(String fragmentoSql, int esperados) throws InterruptedException {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
        while (System.nanoTime() < limite) {
            Integer bloqueadas = sql.queryForObject("select count(*) from pg_stat_activity where "
                    + "datname = current_database() and pid <> pg_backend_pid() and wait_event_type = 'Lock' "
                    + "and lower(query) like ?", Integer.class, "%" + fragmentoSql.toLowerCase() + "%");
            if (bloqueadas != null && bloqueadas >= esperados) {
                return;
            }
            java.util.concurrent.locks.LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(10));
        }
        throw new AssertionError("PostgreSQL no mostró " + esperados + " consultas bloqueadas por " + fragmentoSql
                + "; actividad: " + sql.queryForList("select wait_event_type, query from pg_stat_activity "
                        + "where datname = current_database() and pid <> pg_backend_pid()"));
    }

    private void crearBarreraDeCierre(long llave, String funcion, String trigger) {
        sql.execute("create function " + funcion + "() returns trigger language plpgsql as $$ begin "
                + "perform pg_advisory_lock(" + llave + "); perform pg_advisory_unlock(" + llave + "); "
                + "return new; end; $$");
        sql.execute("create trigger " + trigger + " before insert on cierre_turno for each row execute function "
                + funcion + "()");
    }

    private void eliminarBarreraDeCierre(String funcion, String trigger) {
        sql.execute("drop trigger if exists " + trigger + " on cierre_turno");
        sql.execute("drop function if exists " + funcion + "()");
    }

    private int contarCierres() {
        return sql.queryForObject("select count(*) from cierre_turno where cajero_id = ? and fecha = ?",
                Integer.class, cajero, hoy);
    }

    private int cantidad(long lote) {
        return sql.queryForObject("select cantidad from lote where id = ?", Integer.class, lote);
    }

    private Long crearTarjeta() {
        return sql.queryForObject("insert into tarjeta_afiliacion (numero_tarjeta) values (?) returning id",
                Long.class, "K58-" + UUID.randomUUID().toString().substring(0, 12));
    }

    private void usarNuevoCajero() throws Exception {
        String usuario = "cajero-kan58-" + UUID.randomUUID();
        cajero = sql.queryForObject("""
                insert into usuario (nombre_completo, nombre_usuario, contrasena_cifrada, rol, sucursal_id)
                select 'Segundo cajero KAN-58', ?, contrasena_cifrada, 'CAJERO', sucursal_id
                from usuario where nombre_usuario = 'cajero.centro'
                returning id
                """, Long.class, usuario);
        Long sucursal = sql.queryForObject("select sucursal_id from usuario where id = ?", Long.class, cajero);
        actual = new UsuarioActual(cajero, usuario, Rol.CAJERO, sucursal, UUID.randomUUID());
        token = iniciarSesion(usuario);
    }

    private String iniciarSesion(String usuario) throws Exception {
        var respuesta = enviar(null, "/api/autenticacion/inicio",
                "{\"nombreUsuario\":\"" + usuario + "\",\"contrasena\":\"Ejemplo-2026\"}");
        assertEquals(200, respuesta.statusCode(), respuesta.body());
        return JsonPath.read(respuesta.body(), "$.token");
    }

    private HttpResponse<String> enviar(String metodo, String ruta, String cuerpo) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + ruta))
                .header("Content-Type", "application/json");
        if (token != null && !ruta.endsWith("/autenticacion/inicio")) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (metodo == null) {
            builder.POST(HttpRequest.BodyPublishers.ofString(cuerpo));
        } else if ("GET".equals(metodo)) {
            builder.GET();
        } else {
            builder.POST(cuerpo == null ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(cuerpo));
        }
        return HTTP.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String baseDeDatosConfigurada() {
        String jdbc = System.getenv("FARMARED_KAN58_DB_URL");
        if (jdbc == null || jdbc.isBlank()) {
            return "farmared_kan58_test";
        }
        try {
            String path = new URI(jdbc.substring("jdbc:".length())).getPath();
            return path == null ? "" : path.substring(1);
        } catch (URISyntaxException | IndexOutOfBoundsException error) {
            return "";
        }
    }
}
