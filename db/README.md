# Base de datos

PostgreSQL 16 o superior. El esquema se crea y actualiza con Flyway al iniciar el backend; no ejecutes manualmente un script de esquema. Las migraciones están en `src/main/resources/db/migration`.

| Archivo | Qué hace |
|---|---|
| `src/main/resources/db/migration/V1__crear_esquema.sql` | Crea el esquema previo al registro normalizado de tarjetas de afiliación. |
| `src/main/resources/db/migration/V2__relacionar_ventas_tarjetas_afiliacion.sql` | Migra ventas históricas a `tarjeta_afiliacion` y agrega la referencia desde `venta`. |
| `db/02_datos_ejemplo.sql` | Agrega datos ficticios para desarrollar y probar. Es opcional. |

## Base nueva

1. Crea la base vacía y configura las variables requeridas en `.env`:

```bash
createdb -h localhost -U tu_usuario farmared
```

2. Inicia el backend (`mvn spring-boot:run`) o Compose (`docker compose up --build`). Flyway aplica V1 y V2 automáticamente antes de que Hibernate valide las entidades.
3. Si necesitas datos de ejemplo, ejecuta una sola vez, después de que backend haya iniciado:

```bash
psql -h localhost -U tu_usuario -d farmared -v ON_ERROR_STOP=1 -f db/02_datos_ejemplo.sql
```

El backend crea primero el administrador general. Los usuarios ficticios del script usan IDs desde 101 para no colisionar con esa cuenta. No vuelvas a ejecutar el script sobre una base que ya tenga los datos de ejemplo.

## Adoptar una base existente

Haz un respaldo y selecciona la versión que corresponda **antes del primer inicio con Flyway**. En `.env`, configura `FARMARED_FLYWAY_BASELINE_ON_MIGRATE=true` y una de estas versiones:

| Estado de la base existente | Versión de baseline |
|---|---:|
| Ya tiene `tarjeta_afiliacion` y `venta.tarjeta_afiliacion_id` | `2` |
| Tiene `venta.numero_tarjeta` y aún no tiene `tarjeta_afiliacion` | `1` |

Al iniciar, Flyway registra el baseline y ejecuta únicamente las migraciones posteriores a esa versión. Para el esquema previo a tarjetas, V2 conserva los números históricos, crea registros activos y cambia la venta a una referencia `tarjeta_afiliacion.id`. Después del primer arranque, cambia `FARMARED_FLYWAY_BASELINE_ON_MIGRATE` a `false` o quítala. No repitas una migración manual ni uses una versión distinta sin verificar la estructura real.

Para empezar de cero, elimina la base y repite los pasos; esto borra todos sus datos:

```bash
dropdb -h localhost -U tu_usuario farmared
```

## Usuarios de ejemplo

El nombre de usuario es el rol y la sucursal, por ejemplo `cajero.centro` o `gerente.norte`.

- Roles: `gerente`, `cajero` y `bodeguero`.
- Sucursales: `centro`, `norte`, `sur` y `occidente`.
- `cajero.inactivo` sirve para probar el rechazo de un usuario desactivado.

Todos usan la contraseña `Ejemplo-2026`. Es solo para desarrollo: no la uses en ningún otro lugar.

El administrador general no está en estos datos. Lo crea la aplicación al arrancar.
