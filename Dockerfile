# syntax=docker/dockerfile:1

# ----------------------------------------------------------------------------
# Stage 1 — build the fat JAR (backend only; UI is profile-gated with -Pwith-ui)
# ----------------------------------------------------------------------------
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /workspace

# Cache backend deps + UI npm deps first (manifests only), then build sources.
COPY pom.xml ./
COPY mail-platform/pom.xml mail-platform/pom.xml
COPY mail-admin-ui/package.json mail-admin-ui/package-lock.json mail-admin-ui/
RUN --mount=type=cache,target=/root/.m2 \
    mvn -q -f mail-platform/pom.xml -DskipUI dependency:go-offline || true

COPY mail-admin-ui mail-admin-ui
COPY mail-platform/src mail-platform/src
# -Pwith-ui runs the Angular build (frontend-maven-plugin) and bundles it into the JAR's static/.
RUN --mount=type=cache,target=/root/.m2 \
    mvn -q -f mail-platform/pom.xml -Pwith-ui -DskipTests clean package

# ----------------------------------------------------------------------------
# Stage 2 — slim runtime image
# ----------------------------------------------------------------------------
FROM eclipse-temurin:25-jre AS runtime
WORKDIR /app

# Run as a non-root user (RBI/operational hardening).
RUN groupadd --system mailauto && useradd --system --gid mailauto --home /app mailauto

COPY --from=build /workspace/mail-platform/target/mail-automation-*.jar /app/mail-automation.jar
RUN mkdir -p /var/log/mail-automation && chown -R mailauto:mailauto /app /var/log/mail-automation

USER mailauto
EXPOSE 8080
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0"

HEALTHCHECK --interval=15s --timeout=4s --start-period=60s --retries=10 \
  CMD ["bash","-c","exec 3<>/dev/tcp/127.0.0.1/8080 && echo -e 'GET /actuator/health HTTP/1.0\\r\\n\\r\\n' >&3 && grep -q UP <&3"]

ENTRYPOINT ["sh","-c","exec java $JAVA_OPTS -jar /app/mail-automation.jar"]
