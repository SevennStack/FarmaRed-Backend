# Base de datos

PostgreSQL 16 o superior. Para crear una base nueva, ejecuta `01_esquema.sql` y, si quieres datos de prueba, `02_datos_ejemplo.sql`. La migración `03_migracion_tarjeta_afiliacion.sql` se usa únicamente para actualizar una base existente con el esquema anterior.

| Archivo | Qué hace |
|---|---|
| `01_esquema.sql` | Crea las 16 tablas, sus restricciones e índices. |
| `02_datos_ejemplo.sql` | Agrega datos ficticios para desarrollar y probar. Es opcional. |
| `03_migracion_tarjeta_afiliacion.sql` | Migra una base existente desde el esquema anterior para relacionar ventas con tarjetas de afiliación. No se ejecuta en una base nueva. |

## Crear la base

Desde la raíz del repositorio, con tu usuario de PostgreSQL:

```bash
createdb -h localhost -U tu_usuario farmared
psql -h localhost -U tu_usuario -d farmared -v ON_ERROR_STOP=1 -f db/01_esquema.sql
psql -h localhost -U tu_usuario -d farmared -v ON_ERROR_STOP=1 -f db/02_datos_ejemplo.sql
```

Para actualizar una base existente, aplica una sola vez la migración antes de iniciar la nueva versión del backend:

```bash
psql -h localhost -U tu_usuario -d farmared -v ON_ERROR_STOP=1 -f db/03_migracion_tarjeta_afiliacion.sql
```

La migración conserva los números de tarjeta asociados a ventas anteriores, crea sus registros activos y reemplaza la columna de texto por la referencia a `tarjeta_afiliacion.id`. No vuelvas a ejecutarla ni borres el volumen de la base.

Para empezar de cero, borra la base y repite los pasos. Esto elimina todos sus datos:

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
