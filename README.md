# RutaLimpia - Servicio de Autenticación

Gestiona usuarios y emite JWT. Módulo Maven: `autenticacion/`. Base de datos: `db_autenticacion` (MySQL).

## Endpoints

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| POST | `/v1/auth/registro` | Público | Crea un usuario con rol `VECINO`. El cliente no puede elegir el rol. Contraseña guardada con BCrypt. |
| POST | `/v1/auth/login` | Público | Devuelve `{token, rol, nombre, id}`. |
| — | Lambda authorizer | API Gateway | Valida el JWT (`Authorization: Bearer ...`) y pasa `uid` y `rol` al resto de servicios. |

Los conductores no se crean por API: se insertan en la BD con `rol = 'CONDUCTOR'` hasta que exista un endpoint de administración protegido.

## Variables de entorno

| Variable | Uso |
|---|---|
| `JWT_SECRET` | Clave HMAC para firmar y validar tokens. Mínimo 32 bytes. **Obligatoria**: sin ella la aplicación no arranca. |
| `SPRING_DATASOURCE_*` | Solo en AWS (Lambda). Conexión a RDS; las define `serverless.yml`. |

## Ejecutar en local

Requiere JDK 21, Maven y MySQL (ver `application.properties` para host y puerto).

```
set JWT_SECRET=cambia-esto-por-una-clave-de-al-menos-32-bytes
cd autenticacion
mvn spring-boot:run
```

## Pruebas y empaquetado

```
cd autenticacion
mvn test
mvn package -DskipTests
```

`mvn package` genera dos paquetes a partir del mismo código:

| Archivo en `autenticacion/target/` | Para | Contenido |
|---|---|---|
| `autenticacion-0.0.1-SNAPSHOT.jar` | Docker y Swarm | Jar de Spring Boot (clases en `BOOT-INF/classes`, con Tomcat embebido) |
| `autenticacion-0.0.1-SNAPSHOT-lambda.zip` | AWS Lambda | Clases en la raíz y dependencias en `lib/`, sin Tomcat embebido |

Lambda no encuentra las clases dentro del jar de Spring Boot, por eso existe el zip. Lo arma `maven-assembly-plugin` con `src/assembly/lambda.xml`; el `Dockerfile` sigue usando solo el jar.

## Despliegue en AWS Lambda

| Función | Handler | Red | Memoria | Variables |
|---|---|---|---|---|
| `ms-autenticacion-dev-api` (registro y login) | `StreamLambdaHandler` | VPC (`sg-lambda`, dos subredes) | 3008 MB | datasource, `JWT_SECRET` y opciones de Spring |
| `ms-autenticacion-dev-authorizer` | `AuthorizerHandler` | fuera de la VPC | 512 MB | solo `JWT_SECRET` |

Requisitos, ya creados por el repositorio `infraestructura`:

- el stack `rutalimpia-infra` (de sus outputs salen la red y el endpoint de RDS);
- los parámetros SSM `/rutalimpia/db-password` y `/rutalimpia/jwt-secret`;
- credenciales de AWS vigentes y Node.js 18 o superior. Se usa el rol `LabRole`.

```
cd autenticacion && mvn package && cd ..
npx serverless@3.38.0 deploy --stage dev
```

- La función `api` **no tiene eventos HTTP**: el API Gateway se crea en la Fase 4. Espera eventos en formato 1.0 (`AwsProxyRequest`), así que la integración debe usar ese formato de payload.
- El authorizer responde en formato simple (`isAuthorized` y `context.usuarioId`, `context.rol`) y lee la cabecera `authorization` de un evento 2.0.
- El stack `ms-autenticacion-dev` publica `ApiFunctionArn` y `AuthorizerFunctionArn`.
- **Limitación aceptada en el laboratorio:** la contraseña de la base y la clave JWT quedan como variables de entorno de la función (cifradas en reposo, pero visibles en la consola) y en la plantilla de CloudFormation. La carpeta `.serverless/` que genera el despliegue también las contiene: no la compartas.
- Con 2 conexiones por instancia (`SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE`), la Lambda comparte con el Swarm las 61 de `db.t3.micro`.

El workflow `.github/workflows/deploy.yml` quedó desactualizado (espera el jar y las variables `RDS_*`); se rehará en la etapa de CI/CD. Solo se ejecuta a mano.

## Docker

Requiere Docker en ejecución, con BuildKit (activo por defecto desde Docker 23). Los comandos usan la red `rutalimpia-net` y el contenedor `mysql-rl`, compartidos con los demás microservicios. En el contenedor la aplicación corre como una app Spring Boot normal (`AutenticacionApplication`).

**En AWS hay dos usos:** el Swarm ejecuta esta imagen, y el registro y login detrás del API Gateway los atiende la función Lambda, configurada con las variables de `serverless.yml` (`SPRING_DATASOURCE_URL`, `JWT_SECRET`, etc.), que tienen prioridad sobre `application.properties`. Ambos comparten la base y la clave JWT, así que un token de uno es válido para el otro.

Preparar la red y MySQL (una sola vez; omitir si ya existen):

```
docker network create rutalimpia-net
docker run -d --name mysql-rl --network rutalimpia-net -e MYSQL_ROOT_PASSWORD=root -p 3308:3306 mysql:8.4
```

Construir y ejecutar desde la raíz del repositorio (esperar antes a que MySQL acepte conexiones):

```
docker build -t rutalimpia/autenticacion:1.0 .
docker run -d --name autenticacion --network rutalimpia-net -p 8081:8081 -e DB_URL="jdbc:mysql://mysql-rl:3306/db_autenticacion?createDatabaseIfNotExist=true" -e DB_USER=root -e DB_PASSWORD=root -e JWT_SECRET=clave-local-rutalimpia-de-prueba-32-bytes-min rutalimpia/autenticacion:1.0
```

Comprobar el estado:

```
curl http://localhost:8081/actuator/health
docker ps   # la columna STATUS debe mostrar (healthy)
```

Las claves `root` y `clave-local-rutalimpia-de-prueba-32-bytes-min` son solo para pruebas locales.

### Variables de entorno del contenedor

| Variable | Valor por defecto | Uso |
|---|---|---|
| `PORT` | `8081` | Puerto HTTP. El `HEALTHCHECK` usa el mismo valor. Si se cambia, ajustar también `-p` (por ejemplo `-e PORT=9090 -p 9090:9090`). |
| `DB_URL` | `jdbc:mysql://localhost:3307/db_autenticacion?createDatabaseIfNotExist=true` | URL JDBC. En contenedor se debe definir, porque `localhost` es el propio contenedor. |
| `DB_USER` | `root` | Usuario de la base de datos. |
| `DB_PASSWORD` | secret `db_password`; si no existe, vacío | Clave de la base de datos. |
| `SHOW_SQL` | `false` | Muestra en el log las sentencias SQL. |
| `JWT_SECRET` | secret `JWT_SECRET`; sin valor por defecto | Clave HMAC de los JWT. **Obligatoria**, mínimo 32 bytes: si falta o es más corta, el contenedor termina al arrancar. No se incluye en la imagen. |

La imagen define además `JAVA_TOOL_OPTIONS` (por defecto `-XX:MaxRAMPercentage=75`), que la JVM lee automáticamente. Al redefinirla con `-e` se reemplaza el valor completo.

### Docker secrets (Swarm)

La aplicación carga como propiedades los archivos de `/run/secrets/` (`spring.config.import=optional:configtree:/run/secrets/`). El nombre del archivo es el nombre de la propiedad, con las mismas mayúsculas y minúsculas.

| Secret | Se usa si no está definida la variable | Si tampoco existe el secret |
|---|---|---|
| `db_password` | `DB_PASSWORD` | Clave vacía. |
| `JWT_SECRET` | `JWT_SECRET` | La aplicación no arranca. |

En Swarm, crear los secrets, asociarlos al servicio (`--secret db_password --secret JWT_SECRET`) y **no** definir las variables, porque tienen prioridad:

```
printf '%s' '<clave>' | docker secret create db_password -
printf '%s' '<clave-de-al-menos-32-bytes>' | docker secret create JWT_SECRET -
```

### Crear un conductor

El registro público siempre crea usuarios `VECINO`. Para un conductor, registrar el usuario y cambiar su rol en la base de datos:

```
curl -X POST http://localhost:8081/v1/auth/registro -H "Content-Type: application/json" -d '{"nombre":"Pedro","email":"pedro@prueba.cl","password":"clave123"}'
docker exec mysql-rl mysql -uroot -proot db_autenticacion -e "UPDATE usuarios SET rol='CONDUCTOR' WHERE email='pedro@prueba.cl'"
```

El rol viaja dentro del token, así que el usuario debe iniciar sesión de nuevo: un token emitido antes del cambio conserva el rol anterior. El comando `curl` usa comillas de Bash.

### Buenas prácticas del Dockerfile

- **Multi-stage:** Maven y el JDK quedan en la etapa de build; la imagen final solo lleva el JRE y la aplicación.
- **Caché de dependencias:** `autenticacion/pom.xml` se copia y resuelve (`dependency:go-offline`) antes que `src`, así un cambio de código reutiliza esa capa. Además, `RUN --mount=type=cache` conserva el repositorio de Maven entre builds sin incluirlo en la imagen.
- **Imágenes reproducibles:** las dos imágenes base están fijadas por digest.
- **Capas de Spring Boot:** el jar se extrae en `dependencies`, `spring-boot-loader`, `snapshot-dependencies` y `application`. Al cambiar el código solo se vuelve a publicar la última, que es pequeña.
- **JRE Alpine:** `eclipse-temurin:21-jre-alpine` reduce el tamaño y la superficie de ataque.
- **Usuario no root:** el proceso corre como `spring`, sin permiso de escritura sobre `/app`.
- **Healthcheck:** consulta `/actuator/health` en el puerto `PORT`; Actuator expone solo `health` e `info`.
- **Apagado ordenado:** el `ENTRYPOINT` está en forma exec, sin shell, por lo que `java` es el PID 1 y recibe `SIGTERM`.
- **Memoria:** `MaxRAMPercentage=75` limita el heap según la memoria del contenedor.
- **Sin secretos en la imagen:** `JWT_SECRET` y la clave de la base de datos se entregan al ejecutar; el Dockerfile no los declara con `ENV` ni `ARG`.
- **Contexto reducido:** `.dockerignore` deja fuera `autenticacion/target/`, `.git/`, `.github/`, `.serverless/`, `node_modules/`, `serverless.yml`, `.env` y archivos del IDE.
- **Metadatos:** etiquetas OCI `title`, `description` y `source`.

Los tests no se ejecutan al construir la imagen (`-DskipTests`); corresponden al pipeline.

### Actualizar las imágenes base

Al estar fijadas por digest, no reciben parches solas. Para actualizarlas, descargar el tag, obtener el digest y reemplazarlo en el `FROM` correspondiente:

```
docker pull eclipse-temurin:21-jre-alpine
docker inspect --format "{{index .RepoDigests 0}}" eclipse-temurin:21-jre-alpine
```

Para la etapa de build, repetir con `maven:3.9-eclipse-temurin-21`.
