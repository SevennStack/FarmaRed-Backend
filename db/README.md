# Base de datos

PostgreSQL 16 o superior. Los scripts se ejecutan en este orden:

| Archivo | Qué hace |
|---|---|
| `01_esquema.sql` | Crea las 15 tablas, sus restricciones e índices. |
| `02_datos_ejemplo.sql` | Agrega datos ficticios para desarrollar y probar. Es opcional. |

## Crear la base

Desde la raíz del repositorio, con tu usuario de PostgreSQL:

```bash
createdb -h localhost -U tu_usuario farmared
psql -h localhost -U tu_usuario -d farmared -v ON_ERROR_STOP=1 -f db/01_esquema.sql
psql -h localhost -U tu_usuario -d farmared -v ON_ERROR_STOP=1 -f db/02_datos_ejemplo.sql
```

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
