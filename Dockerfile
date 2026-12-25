# Stage 1: build the application with Maven
FROM eclipse-temurin:25-jdk AS build
WORKDIR /build

COPY mvnw mvnw.cmd pom.xml ./
COPY .mvn .mvn
COPY openapi openapi
COPY payments-persistence/pom.xml payments-persistence/pom.xml
COPY payments-services/pom.xml payments-services/pom.xml
COPY payments-api/pom.xml payments-api/pom.xml

RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw -B dependency:go-offline -DskipTests

COPY payments-persistence/src payments-persistence/src
COPY payments-services/src payments-services/src
COPY payments-api/src payments-api/src

RUN ./mvnw -B package -DskipTests

# Stage 2: lean runtime image
FROM registry.access.redhat.com/ubi9/openjdk-25-runtime:1.24 AS runtime

COPY --from=build --chown=185 /build/payments-api/target/quarkus-app/lib/ /deployments/lib/
COPY --from=build --chown=185 /build/payments-api/target/quarkus-app/*.jar /deployments/
COPY --from=build --chown=185 /build/payments-api/target/quarkus-app/app/ /deployments/app/
COPY --from=build --chown=185 /build/payments-api/target/quarkus-app/quarkus/ /deployments/quarkus/

EXPOSE 8083
USER 185
ENV JAVA_OPTS_APPEND="-Dquarkus.http.host=0.0.0.0 -Djava.util.logging.manager=org.jboss.logmanager.LogManager"
ENV JAVA_APP_JAR="/deployments/quarkus-run.jar"

ENTRYPOINT [ "/opt/jboss/container/java/run/run-java.sh" ]