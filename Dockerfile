FROM maven:3.9-eclipse-temurin-21 AS compilacion
WORKDIR /app
COPY pom.xml .
COPY src src
# La caché conserva las dependencias entre construcciones, aunque cambie el pom.xml.
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp package -DskipTests \
	&& java -Djarmode=tools -jar target/calculadora-pedido.jar extract --layers --launcher --destination capas

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=compilacion /app/capas/dependencies/ ./
COPY --from=compilacion /app/capas/spring-boot-loader/ ./
COPY --from=compilacion /app/capas/snapshot-dependencies/ ./
COPY --from=compilacion /app/capas/application/ ./
RUN useradd --system --no-create-home app
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "org.springframework.boot.loader.launch.JarLauncher"]
