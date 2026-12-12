# ── Etapa 1: Build ────────────────────────────────────────────────────────────
FROM maven:3.9.6-eclipse-temurin-17 AS builder

WORKDIR /app

# Copiar el pom primero para aprovechar la caché de dependencias de Docker
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Copiar el código fuente y compilar
COPY src ./src
RUN mvn clean package -DskipTests -B

# ── Etapa 2: Runtime ──────────────────────────────────────────────────────────
FROM eclipse-temurin:17-jre

LABEL maintainer="devsu-team"
LABEL service="ms-personas-clientes"

WORKDIR /app

# Crear usuario no-root (sintaxis Debian/Ubuntu)
RUN groupadd -r appgroup && useradd -r -g appgroup appuser

COPY --from=builder /app/target/ms-personas-clientes-1.0.0.jar app.jar

RUN chown appuser:appgroup app.jar
USER appuser

EXPOSE 8081

ENTRYPOINT ["java", "-jar", "-Dspring.profiles.active=docker", "app.jar"]
