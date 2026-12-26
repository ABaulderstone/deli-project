# syntax=docker/dockerfile:1
#
# The API's container image. Three stages:
#   build    compiles the jar (tests are CI's job, not the image's) and splits it into layers
#   dev      the JDK plus the mounted source, for the root compose.yaml's `backend` service
#   runtime  (the default, last stage) what Azure Container Apps runs: JRE only, non-root
#
#   docker build -t deli-api backend/          # the runtime image
#   docker run --rm -p 8080:8080 -e SPRING_PROFILES_ACTIVE=prod -e SITE_DOMAIN=... deli-api
#
# There's no default profile (config/ProfileGuard), so the container needs SPRING_PROFILES_ACTIVE.

ARG JAVA_VERSION=21

# The official Maven image, not the wrapper: ./mvnw would download and untar Maven during the
# build, and that untar fails on some builders (ACR quick builds, amd64 emulation on ARM Macs).
FROM maven:3.9-eclipse-temurin-${JAVA_VERSION} AS build
WORKDIR /build
# dependencies first, so a source-only change reuses this layer
COPY pom.xml ./
RUN mvn -B -q dependency:go-offline
COPY src/ src/
RUN mvn -B -q package -DskipTests \
    && cp target/*.jar application.jar \
    && java -Djarmode=tools -jar application.jar extract --layers --destination extracted


# Local development only (see compose.yaml at the repo root). The source is bind-mounted at /app
# and run with spring-boot:run, so `docker compose restart backend` recompiles it.
FROM eclipse-temurin:${JAVA_VERSION}-jdk AS dev
# socat: see the CMD. curl: the compose healthcheck.
RUN apt-get update \
    && apt-get install -y --no-install-recommends socat curl \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /app
EXPOSE 8080
# The dev profile talks to Azurite at 127.0.0.1:10000, and that address also ends up in image and
# upload URLs that the browser opens on the host (where the port is published). Forwarding the
# container's own 127.0.0.1:10000 to the azurite service keeps one address that works on both sides.
# 10001 is Azurite's queue service (enquiries), which UseDevelopmentStorage=true also expects there.
CMD ["sh", "-c", "socat TCP-LISTEN:10000,fork,reuseaddr,bind=127.0.0.1 TCP:azurite:10000 & socat TCP-LISTEN:10001,fork,reuseaddr,bind=127.0.0.1 TCP:azurite:10001 & exec ./mvnw -B spring-boot:run -Dspring-boot.run.profiles=dev"]


FROM eclipse-temurin:${JAVA_VERSION}-jre AS runtime
RUN useradd --system --uid 10001 --no-create-home --shell /usr/sbin/nologin deli
WORKDIR /app
# least-changing layers first, so a code change only replaces the last one.
# The RUN true lines work around a bug in Docker's legacy builder (used by ACR quick builds):
# consecutive COPYs where one layer is empty fail with "layer does not exist".
COPY --from=build /build/extracted/dependencies/ ./
RUN true
COPY --from=build /build/extracted/spring-boot-loader/ ./
RUN true
COPY --from=build /build/extracted/snapshot-dependencies/ ./
RUN true
COPY --from=build /build/extracted/application/ ./
USER 10001
EXPOSE 8080
# The JVM's default heap is 25% of the container's memory, too little for decoding photos (see
# "JVM heap" in backend/CLAUDE.md). The container app can still override this.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
ENTRYPOINT ["java", "-jar", "application.jar"]