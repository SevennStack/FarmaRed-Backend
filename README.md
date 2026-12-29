# FarmaRed-Backend

API REST con Spring Boot (Java 17+, Maven), JUnit 5, Mockito y JaCoCo.

Parte del proyecto **FarmaRed** — Sistema de gestión para una cadena de farmacias (Análisis y Diseño de Sistemas 1, CUNOC).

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

## Ejecutar con Docker Compose

Coloca los clones `FarmaRed-Backend` y `FarmaRed-Frontend` en la misma carpeta. Desde `FarmaRed-Backend`, ejecuta:

```bash
docker compose up --build
```

La web queda en http://localhost:4200. Nginx sirve Angular y reenvía `/api` al backend. PostgreSQL
usa un volumen persistente y carga los datos de ejemplo cuando inicializa un volumen vacío.
Puedes ajustar los puertos publicados con `FRONTEND_PORT`, `BACKEND_PORT` y `POSTGRES_PORT` en tu
`.env` local. Los valores predeterminados están en [`.env.example`](.env.example).
Para arrancar únicamente la API y PostgreSQL, ejecuta `docker compose up --build backend`.

Si Buildx pide `fs.read` en macOS y la ruta de los clones contiene tildes, normaliza el directorio
lógico para esa ejecución:

```bash
PWD="$(python3 -c 'import os, unicodedata; print(unicodedata.normalize("NFC", os.getcwd()))')" docker compose up --build
```

## Ejecutar en local

Necesitas Java 17 o superior, Maven y la base de datos creada. Los pasos de la base están en `db/README.md`.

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
`TrasladoRepositoryPostgresTest` conserva `FARMARED_REPORTES_POSTGRES` y su destino histórico `farmared` en 5434.

```bash
POSTGRES_DB=farmared_kan49_test POSTGRES_PORT=5434 docker compose -p farmared-kan49-pruebas up -d --wait db
FARMARED_KAN49_POSTGRES=true mvn verify
POSTGRES_DB=farmared_kan49_test POSTGRES_PORT=5434 docker compose -p farmared-kan49-pruebas down
```

Para KAN-53 se puede usar una instancia aislada separada. Las pruebas de venta aceptan la URL explícita solo si la base
es `farmared_kan49_test` o `farmared_kan53_test` y verifican que la conexión coincide con ella. Las pruebas de reportes
conservan su interruptor y destino; `FARMARED_KAN53_DB_URL` permite apuntarlas también a la instancia aislada.

```bash
POSTGRES_DB=farmared_kan53_test POSTGRES_PORT=5437 docker-compose -p farmared-kan53 up -d --wait db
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
POSTGRES_DB=farmared_kan58_test POSTGRES_PORT=5439 docker-compose -p farmared-kan58-test up -d --wait db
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
