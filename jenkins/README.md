# Jenkins

El [Jenkinsfile](../Jenkinsfile) compila, prueba y empaqueta el backend y el frontend. Esta carpeta crea el servidor que lo ejecuta, con Java 21, Maven y Node.

Necesitas Docker y unos 3 GB libres.

## Crear el servidor

Solo se hace una vez. Desde la raíz del repositorio:

```bash
docker compose -f jenkins/compose.yaml up -d --build
```

1. Abre `http://localhost:8081`. Pide una contraseña inicial, que se muestra con:

   ```bash
   docker compose -f jenkins/compose.yaml exec jenkins cat /var/jenkins_home/secrets/initialAdminPassword
   ```

2. Elige **Select plugins to install**, marca **None** e instala. Los que hacen falta ya vienen en la imagen.
3. Crea tu usuario administrador.

## Dar acceso a los repositorios

Los repositorios son privados, así que Jenkins necesita un token de solo lectura. Se guarda en Jenkins y nunca en el repositorio.

1. En GitHub, abre **Settings > Developer settings > Personal access tokens > Fine-grained tokens** y crea uno:
   - **Resource owner:** la organización.
   - **Only select repositories:** `FarmaRed-Backend` y `FarmaRed-Frontend`.
   - **Repository permissions:** **Contents**, en **Read-only**.
2. En Jenkins, abre **Manage Jenkins > Credentials > System > Global credentials > Add Credentials**:
   - **Kind:** Username with password.
   - **Username:** tu usuario de GitHub.
   - **Password:** el token.
   - **ID:** `github-farmared`.

## Crear el pipeline

1. En **New Item**, escribe `farmared`, elige **Pipeline** y acepta.
2. En la sección **Pipeline**, configura:
   - **Definition:** Pipeline script from SCM.
   - **SCM:** Git.
   - **Repository URL:** `https://github.com/SevennStack/FarmaRed-Backend.git`
   - **Credentials:** `github-farmared`.
   - **Branch Specifier:** `*/develop`
   - **Script Path:** `Jenkinsfile`
3. Guarda y pulsa **Build Now**.

La primera vez se ejecuta a mano. Desde ahí, Jenkins revisa cada 5 minutos la rama `develop` de los dos repositorios y se ejecuta solo si hay cambios.

## Etapas

| Etapa | Falla cuando |
|---|---|
| Obtener el código | No puede leer un repositorio |
| Compilar | El backend o el frontend no compilan |
| Pruebas unitarias | Una prueba falla en cualquiera de los dos |
| Reporte de cobertura | No existe el reporte de JaCoCo |
| Verificar la cobertura | Un paquete de `servicio` o `dominio` baja de 80% |
| Empaquetar | No se puede crear el JAR o el paquete del frontend |

En cada ejecución quedan los resultados de las pruebas, la cobertura, el JAR y el frontend compilado (`farmared-frontend.tar.gz`).

No borres ejecuciones: el informe pide mostrar el historial, con una fallida y su corrección.

## Detener y volver a iniciar

```bash
docker compose -f jenkins/compose.yaml stop
```

```bash
docker compose -f jenkins/compose.yaml start
```

La configuración y el historial se conservan en el volumen `datos`. No uses `down -v`, porque los borra.
