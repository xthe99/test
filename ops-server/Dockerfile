FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
COPY src ./src
RUN mvn -q -DskipTests package

FROM eclipse-temurin:21-jre-jammy
WORKDIR /app
RUN apt-get update && apt-get install -y --no-install-recommends wget \
  && rm -rf /var/lib/apt/lists/*
COPY --from=build /src/target/ops-server-*.jar /app/ops-server.jar
COPY vault-secrets.json /app/vault-secrets.json
EXPOSE 8088
ENV OPS_DEMO_ENABLED=true \
    OPS_SSO_MODE=local \
    OPS_PORTAL_BASE_URL=http://192.168.0.99
VOLUME ["/app/data"]
ENTRYPOINT ["sh", "-c", "java ${JAVA_OPTS:-} -jar /app/ops-server.jar"]
