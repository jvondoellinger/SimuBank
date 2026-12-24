# syntax=docker/dockerfile:1
FROM maven:3.9.15-eclipse-temurin-21 AS dependencies
WORKDIR /build
COPY pom.xml ./
COPY shared/pom.xml shared/
COPY apis/accounts/pom.xml apis/accounts/
COPY apis/authentication/pom.xml apis/authentication/
COPY apis/clients/pom.xml apis/clients/
COPY apis/payments/pom.xml apis/payments/
COPY apis/statements/pom.xml apis/statements/
COPY apis/users/pom.xml apis/users/
COPY application/pom.xml application/
RUN mvn --batch-mode --no-transfer-progress -Pnewrelic dependency:go-offline

FROM dependencies AS package
COPY shared/src shared/src
COPY apis apis
COPY application/src application/src
COPY application/newrelic application/newrelic
RUN mvn --batch-mode --no-transfer-progress -Pnewrelic -pl application -am package -Dmaven.test.skip=true
RUN java -Djarmode=tools -jar application/target/simubank-application-0.0.1-SNAPSHOT.jar \
    extract --layers --destination /layers

FROM gcr.io/distroless/java21-debian12:nonroot AS runtime
WORKDIR /app
COPY deployment/supabase-root-ca.pem /opt/certs/supabase-root-ca.pem
COPY --from=package /build/application/target/newrelic/ /opt/newrelic/
COPY --from=package /layers/dependencies/ ./
COPY --from=package /layers/spring-boot-loader/ ./
COPY --from=package /layers/snapshot-dependencies/ ./
COPY --from=package /layers/application/ ./
USER 65532:65532
EXPOSE 8080
ENTRYPOINT ["/usr/bin/java", "-XX:MaxRAMPercentage=45", "-XX:ActiveProcessorCount=2", "-jar", "simubank-application-0.0.1-SNAPSHOT.jar"]
