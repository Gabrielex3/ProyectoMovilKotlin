# Backend appColegio

Spring Boot 3.4, Java 17 y MySQL 8.4. Desde la raíz del repositorio:

```sh
docker compose up -d --build
```

La API de desarrollo escucha en el puerto 8080. El emulador usa `10.0.2.2:8080`. Para probar con un teléfono por USB, ejecuta `adb reverse tcp:8080 tcp:8080`.

El arranque importa el catálogo de Android a MySQL una sola vez. Las unidades preexistentes conservan su autorización y el límite original de tres intentos. Las cuentas de prueba se inicializan con BCrypt si faltan. Las seis usan la contraseña `1234`.

- Estudiante: `alumno1`, `alumno2`, `alumno3`.
- Docente: `profe1`, `profe2`.
- UTP: `utp1`.

## API REST

| Método y ruta | Rol y operación |
| --- | --- |
| `POST /api/auth/login` | Público. Recibe `username` y `password`. Devuelve ID, usuario y rol. |
| `GET /api/asignaturas` | Los tres roles. Catálogo de asignaturas. |
| `GET /api/contenidos` | UTP ve todos. Docente ve los suyos. Estudiante ve solo los autorizados. |
| `GET /api/contenidos/{id}` | Detalle, recursos y quizzes con límites e intentos del usuario. |
| `POST /api/contenidos` | Docente. Crea contenido, quizzes y preguntas en estado pendiente. |
| `PATCH /api/contenidos/{id}/autorizar` | UTP. Guarda `estado` y `observaciones`. |
| `PATCH /api/actividades/{id}/intentos` | Docente propietario. Actualiza `maxIntentos`. |
| `GET /api/actividades/{id}/preguntas` | Devuelve las preguntas de una actividad visible. |
| `POST /api/actividades/{id}/intentos` | Estudiante. Recibe `answers` como mapa de ID de pregunta a índice de opción, calcula el puntaje y registra el intento. |
| `POST /api/docente/informes/{id}/validar` | Docente propietario. Guarda una copia del informe a partir de los datos actuales. |
| `GET /api/docente/informes/{id}/descargar` | Docente propietario. Descarga el informe validado en JSON. |

Para las rutas protegidas usa HTTP Basic en el entorno local. Las contraseñas y el transporte HTTP de este entorno son para pruebas. El despliegue requiere HTTPS y cuentas propias.
