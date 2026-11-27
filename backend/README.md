# Backend appColegio

Spring Boot + MySQL 8. Configura MySQL y ejecuta:

DB_USER=root DB_PASSWORD=tu_clave ./mvnw spring-boot:run

La API cubre login por usuario/rol y las operaciones UTP, docente y estudiante. En producción se debe reemplazar HTTP Basic por JWT sobre HTTPS y almacenar contraseñas con BCrypt.