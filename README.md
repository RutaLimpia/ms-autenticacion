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
| `RDS_URL`, `RDS_USER`, `RDS_PASSWORD` | Solo en AWS (Lambda). Conexión a RDS MySQL. |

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
mvn package -DskipTests   # genera target/autenticacion-0.0.1-SNAPSHOT.jar
```

## Despliegue

`serverless.yml` define dos funciones: `api` (Spring Boot vía `StreamLambdaHandler`) y `authorizer` (`AuthorizerHandler`). El workflow `.github/workflows/deploy.yml` construye el jar y ejecuta `serverless deploy` con los secretos del repositorio.
