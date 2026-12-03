# Receta para ejecutar el ServidorWebSocket en Render (o cualquier sitio con Docker).
# La clave de MongoDB NO va aqui: se pone en Render como variable de entorno MONGODB_URI.

# 1) Compilar con Maven
FROM maven:3.9-eclipse-temurin-17 AS compilacion
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -q -DskipTests compile dependency:copy-dependencies -DincludeScope=runtime

# 2) Imagen final, solo con Java y lo compilado
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=compilacion /app/target/classes ./classes
COPY --from=compilacion /app/target/dependency ./dependency
# Render pasa el puerto en la variable PORT; ServidorWebSocket la lee (si no, usa 8080)
EXPOSE 8080
CMD ["java", "-cp", "classes:dependency/*", "es.udit.chat.ServidorWebSocket"]
