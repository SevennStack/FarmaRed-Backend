# FarmaRed-Backend

API REST con Spring Boot (Java 17+, Maven), JUnit 5, Mockito y JaCoCo.

Parte del proyecto **FarmaRed** — Sistema de gestión para una cadena de farmacias (Análisis y Diseño de Sistemas 1, CUNOC).

## Documentación

Los informes, los manuales y los diagramas están en [docs/](docs/README.md). Para empezar:

- [Manual técnico](docs/informes/13-manual-tecnico.pdf)
- [Manual de usuario](docs/informes/14-manual-de-usuario.pdf)
- [Historias de usuario](docs/informes/08-historias-de-usuario.pdf)

## Flujo de trabajo (Git Flow)

| Rama | Propósito | Nace de | Se integra en |
|---|---|---|---|
| `main` | Versión estable entregable. No se trabaja directo aquí. | — | — |
| `develop` | Integración del sprint. | `main` | `main` (vía release) |
| `feature/KAN-XX-descripcion` | Una historia de usuario o tarea de Jira. | `develop` | `develop` (Pull Request) |
| `release/vX.Y.Z` | Preparación de una entrega. | `develop` | `main` y `develop` |
| `hotfix/KAN-XX-descripcion` | Corrección urgente sobre lo entregado. | `main` | `main` y `develop` |

### Reglas
- Nunca hacer push directo a `main` ni a `develop`: todo entra por Pull Request revisado por al menos otro integrante.
- No reescribir historial (`push --force`) en `main` ni `develop`.
- Ramas y commits incluyen la clave de Jira, p. ej. `feature/KAN-12-registro-lote` y `KAN-12: registrar lote con fecha de vencimiento`.
- Una historia pasa a **Hecho** solo con criterios de aceptación cumplidos, pruebas unitarias y pipeline de Jenkins en verde.
- No subir compilados, `.env`, credenciales ni contraseñas reales.

### Inicio rápido
```bash
git checkout develop
git pull
git checkout -b feature/KAN-XX-descripcion
# ...cambios...
git commit -m "KAN-XX: descripción clara"
git push -u origin feature/KAN-XX-descripcion
# abrir Pull Request hacia develop
```

## Primer despliegue y migraciones

1. Copia `.env.example` como `.env` y configura las credenciales de PostgreSQL, la clave JWT y el administrador inicial.
2. Desde `FarmaRed-Backend`, levanta el sistema con `docker compose up --build` (o solo `docker compose up --build backend`).
3. En una base vacía, Flyway ejecuta automáticamente `V1__crear_esquema.sql` y luego `V2__relacionar_ventas_tarjetas_afiliacion.sql`. Las migraciones se registran en `flyway_schema_history`; Hibernate solo valida el resultado.
4. Opcionalmente, después de que backend haya iniciado, carga los datos ficticios una sola vez:

```bash
docker compose exec -T db psql -U farmared -d farmared -v ON_ERROR_STOP=1 < db/02_datos_ejemplo.sql
```

Si cambiaste `POSTGRES_USER` o `POSTGRES_DB` en `.env`, usa esos valores en el comando. Carga los datos una sola vez en una base vacía; no repitas el seed en un volumen que ya contiene datos.

### Adoptar una base de datos existente

No ejecutes los scripts SQL antiguos ni borres el volumen para instalar Flyway. Antes de iniciar la nueva versión, configura temporalmente las variables de baseline en `.env` para que coincidan con el esquema existente:

| Esquema existente | `FARMARED_FLYWAY_BASELINE_VERSION` | Acción de Flyway al primer inicio |
|---|---:|---|
| Esquema completo actual, incluida `tarjeta_afiliacion` y `venta.tarjeta_afiliacion_id` | `2` | Registra la base como versión 2 y no vuelve a crear ni migrar las tablas existentes. |
| Esquema anterior, con `venta.numero_tarjeta` y sin `tarjeta_afiliacion` | `1` | Registra la versión 1 y ejecuta V2 para conservar y relacionar las tarjetas históricas. |

En ambos casos agrega temporalmente `FARMARED_FLYWAY_BASELINE_ON_MIGRATE=true`, inicia backend y confirma en sus logs que terminó la migración y el arranque. Después quita esa variable o déjala en `false`; conserva el baseline-version elegido. **No adivines la versión:** si el esquema tiene otras diferencias, respáldalo y revisa primero su estructura. Flyway no convierte automáticamente cualquier esquema desconocido.

En los siguientes arranques, Flyway consulta `flyway_schema_history` y aplica solamente migraciones nuevas. Para cambios futuros agrega una migración nueva (`V3__...sql`, `V4__...sql`, etc.); no edites migraciones que ya se ejecutaron.

## Ejecutar con Docker Compose

Coloca los clones `FarmaRed-Backend` y `FarmaRed-Frontend` en la misma carpeta. Desde `FarmaRed-Backend`, ejecuta:

```bash
docker compose up --build
```

La web queda en http://localhost:4200. Nginx sirve Angular y reenvía `/api` al backend. PostgreSQL
usa un volumen persistente; al iniciar, el backend aplica las migraciones Flyway antes de validar el esquema.
Puedes ajustar los puertos publicados con `FRONTEND_PORT`, `BACKEND_PORT` y `POSTGRES_PORT` en tu
`.env` local. Los valores predeterminados están en [`.env.example`](.env.example).
Para arrancar únicamente la API y PostgreSQL, ejecuta `docker compose up --build backend`.

Si Buildx pide `fs.read` en macOS y la ruta de los clones contiene tildes, normaliza el directorio
lógico para esa ejecución:

```bash
PWD="$(python3 -c 'import os, unicodedata; print(unicodedata.normalize("NFC", os.getcwd()))')" docker compose up --build
```

## Ejecutar en local

Necesitas Java 17 o superior, Maven y una base PostgreSQL disponible. Flyway crea y actualiza el esquema al iniciar la API; los pasos detallados están en `db/README.md`.

1. Copia `.env.example` como `.env` y completa sus datos.
2. Levanta la API:

```bash
mvn spring-boot:run
```

3. Comprueba que responde en http://localhost:8080/api/estado.

| Variable | Uso | Si no se define |
|---|---|---|
| `FARMARED_DB_URL` | Dirección de la base de datos | `jdbc:postgresql://localhost:5432/farmared` |
| `FARMARED_DB_USUARIO` | Usuario de la base | Obligatoria |
| `FARMARED_DB_CONTRASENA` | Contraseña de la base | Obligatoria |
| `FARMARED_JWT_CLAVE` | Clave para firmar los tokens, de 32 caracteres o más | Obligatoria |
| `FARMARED_ADMIN_USUARIO` | Usuario del administrador inicial | Obligatoria la primera vez |
| `FARMARED_ADMIN_CONTRASENA` | Su contraseña, de 8 caracteres o más | Obligatoria la primera vez |
| `FARMARED_FLYWAY_BASELINE_ON_MIGRATE` | Permite adoptar una base preexistente sin historial Flyway | `false` |
| `FARMARED_FLYWAY_BASELINE_VERSION` | Versión del esquema preexistente que se registra al adoptar | `2` |
| `FARMARED_PUERTO` | Puerto de la API | `8080` |
| `FARMARED_CORS_ORIGENES` | Orígenes del frontend, separados por coma | `http://localhost:4200` |

### Administrador inicial

Si no hay ningún administrador general, la API lo crea al arrancar con `FARMARED_ADMIN_USUARIO` y `FARMARED_ADMIN_CONTRASENA`. Después de crearlo ya no usa esas variables, así que cambiarlas no cambia su contraseña.

### Permisos

- Toda ruta pide el token en el encabezado `Authorization: Bearer <token>`, excepto `/estado` y `/autenticacion/inicio`.
- El rol se indica en cada controlador con `@PreAuthorize`. Una prueba falla si un controlador nuevo no lo indica.
- La sucursal se comprueba en la capa de servicio con `PermisoService.exigirSucursal`.

## Pruebas y cobertura

Las pruebas usan JUnit 5 y Mockito, y no necesitan base de datos.

| Comando | Qué hace |
|---|---|
| `mvn test` | Ejecuta las pruebas y genera el reporte en `target/site/jacoco/index.html`. |
| `mvn verify` | Además, falla si la cobertura de líneas de `servicio` o `dominio` baja de 80%. |

El mínimo se revisa en cada paquete de esas dos capas. Quedan fuera del cálculo:

- `presentacion`: solo recibe y responde JSON, sin reglas de negocio.
- `configuracion`: es apoyo transversal, no una capa de negocio.
- `repositorio`: son interfaces, sin código propio.

### Pruebas de venta con PostgreSQL

`VentaPostgresTest` conserva la activación `FARMARED_KAN49_POSTGRES` y también acepta
`FARMARED_KAN53_POSTGRES`. Sin URL explícita, usa la base descartable histórica `farmared_kan49_test` en el puerto 5434.
`LoteRepositoryPostgresTest`, `TrasladoRepositoryPostgresTest` y `VentaRepositoryPostgresTest` usan `FARMARED_REPORTES_POSTGRES` y su destino histórico `farmared` en 5434.
Los comandos siguientes preparan una base nueva mediante Flyway. Si el volumen de pruebas ya tiene el esquema actual creado antes de Flyway, actívalo por primera vez con `FARMARED_FLYWAY_BASELINE_ON_MIGRATE=true` y `FARMARED_FLYWAY_BASELINE_VERSION=2`; no vuelvas a cargar datos de ejemplo que ya existan.

```bash
POSTGRES_DB=farmared_kan49_test POSTGRES_PORT=5434 docker compose -p farmared-kan49-pruebas up -d --build --wait backend
POSTGRES_DB=farmared_kan49_test POSTGRES_PORT=5434 docker compose -p farmared-kan49-pruebas exec -T db psql -U farmared -d farmared_kan49_test -v ON_ERROR_STOP=1 < db/02_datos_ejemplo.sql
FARMARED_KAN49_POSTGRES=true mvn verify
POSTGRES_DB=farmared_kan49_test POSTGRES_PORT=5434 docker compose -p farmared-kan49-pruebas down
```

Para KAN-53 se puede usar una instancia aislada separada. Las pruebas de venta aceptan la URL explícita solo si la base
es `farmared_kan49_test` o `farmared_kan53_test` y verifican que la conexión coincide con ella. Las pruebas de reportes
conservan su interruptor y destino; `FARMARED_KAN53_DB_URL` permite apuntarlas también a la instancia aislada.

```bash
POSTGRES_DB=farmared_kan53_test POSTGRES_PORT=5437 docker compose -p farmared-kan53 up -d --build --wait backend
POSTGRES_DB=farmared_kan53_test POSTGRES_PORT=5437 docker compose -p farmared-kan53 exec -T db psql -U farmared -d farmared_kan53_test -v ON_ERROR_STOP=1 < db/02_datos_ejemplo.sql
FARMARED_KAN53_POSTGRES=true FARMARED_REPORTES_POSTGRES=true \
FARMARED_KAN53_DB_URL=jdbc:postgresql://localhost:5437/farmared_kan53_test mvn verify
```

No ejecutes `down` si quieres conservar ese contenedor de pruebas. Ninguna de estas pruebas trunca tablas ni borra
datos persistentes; agrega filas con identificadores únicos y la prueba de rollback crea y elimina su trigger temporal.

### Pruebas PostgreSQL de cierre de turno (KAN-58)

`CierreTurnoPostgresTest` se activa exclusivamente con `FARMARED_KAN58_POSTGRES=true`. Comprueba el nombre de la base
antes de escribir y solo acepta `farmared_kan58_test`. El valor predeterminado de desarrollo usa el servicio `db` del
`compose.yaml`, puerto 5439 y las credenciales locales de ejemplo `farmared` / `farmared_dev`; se pueden sustituir con
`FARMARED_KAN58_DB_URL`, `FARMARED_KAN58_DB_USUARIO` y `FARMARED_KAN58_DB_CONTRASENA`.

```bash
POSTGRES_DB=farmared_kan58_test POSTGRES_PORT=5439 docker compose -p farmared-kan58-test up -d --build --wait backend
POSTGRES_DB=farmared_kan58_test POSTGRES_PORT=5439 docker compose -p farmared-kan58-test exec -T db psql -U farmared -d farmared_kan58_test -v ON_ERROR_STOP=1 < db/02_datos_ejemplo.sql
FARMARED_KAN58_POSTGRES=true \
FARMARED_KAN58_DB_URL=jdbc:postgresql://localhost:5439/farmared_kan58_test \
FARMARED_KAN58_DB_USUARIO=farmared FARMARED_KAN58_DB_CONTRASENA=farmared_dev \
mvn test
```

Las pruebas insertan fixtures con nombres únicos. Los escenarios de concurrencia coordinan transacciones independientes
mediante bloqueos observados en PostgreSQL; dos escenarios instalan barreras temporales en `cierre_turno` y las eliminan
en `finally`. Mantén la instancia dedicada de KAN-58 separada de las bases KAN-49/KAN-53 y reportes. No ejecutes `down`
si quieres conservar el contenedor.

## Integración continua

El `Jenkinsfile` compila, prueba, revisa la cobertura y empaqueta los dos repositorios cada vez que cambia `develop`. La guía para crear el servidor está en [jenkins/README.md](jenkins/README.md).

## Estructura

| Paquete | Capa |
|---|---|
| `presentacion` | Controladores REST. Solo usan `servicio`. |
| `servicio` | Reglas de negocio. `servicio.dto` tiene los datos de entrada y salida. |
| `repositorio` | Interfaces de acceso a datos. |
| `dominio` | `dominio.modelo` y `dominio.excepcion`. No depende de las demás capas. |
| `configuracion` | Apoyo transversal, no es una capa de negocio. |
