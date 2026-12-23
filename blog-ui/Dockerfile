# Web-UI des Blogs: Build und Laufzeit in einem Dockerfile (multi-stage), so braucht der Build
# auf dem Host weder Java noch Maven. Image: ghcr.io/michael-hftm/blog-ui:latest (docker-compose.yml)

# --- Build: das offizielle Maven-Image, der Wrapper würde Maven erst herunterladen (ohne curl/wget) ---
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /build
# zuerst nur das pom: die Abhängigkeiten landen in einem eigenen Layer und werden nur neu geladen,
# wenn sich das pom ändert
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
# Spring Boot zerlegt das Jar in Layer: Abhängigkeiten ändern sich selten, der eigene Code oft
RUN mvn -B -q package -DskipTests \
    && cp target/blog-ui-*.jar application.jar \
    && java -Djarmode=tools -jar application.jar extract --layers --destination extracted

# --- Laufzeit: nur die JRE ---
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /build/extracted/dependencies/ ./
COPY --from=build /build/extracted/spring-boot-loader/ ./
COPY --from=build /build/extracted/snapshot-dependencies/ ./
COPY --from=build /build/extracted/application/ ./
# nicht als root laufen, das Image bringt den User "ubuntu" (1000) schon mit
USER 1000
EXPOSE 8090
# kein curl im Image: die Readiness wird per Bash über /dev/tcp abgefragt
HEALTHCHECK --interval=10s --timeout=5s --start-period=30s --retries=6 \
    CMD bash -c 'exec 3<>/dev/tcp/localhost/8090 && printf "GET /actuator/health/readiness HTTP/1.0\r\nHost: localhost\r\n\r\n" >&3 && grep -q "\"UP\"" <&3'
ENTRYPOINT ["java", "-jar", "application.jar"]
