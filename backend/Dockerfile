FROM maven:3.10.3-amazoncorretto-21-alpine AS build
WORKDIR /workspace/app

COPY pom.xml .
COPY src src
RUN mvn package -DskipTests
RUN mkdir -p target/dependency && (cd target/dependency; jar -xf ../*.jar)

FROM eclipse-temurin:21.0.12_8-jdk-alpine-3.23

# Check the runtime JDK itself: the Maven build stage and CI use separate JDKs.
COPY checks/VerifyTimezone.java /tmp/VerifyTimezone.java
RUN java /tmp/VerifyTimezone.java && rm /tmp/VerifyTimezone.java

ENV HOME=/tmp \
    XDG_CACHE_HOME=/tmp/.cache

# Refresh runtime packages that predate security fixes in the pinned JDK image.
RUN apk upgrade --no-cache \
    && apk add --no-cache font-dejavu \
    && adduser -D -s /bin/sh spring
RUN mkdir -p /logs
RUN chown -R spring:spring /logs
RUN chmod 755 /logs
USER spring
VOLUME /tmp
ARG DEPENDENCY=/workspace/app/target/dependency
COPY --from=build ${DEPENDENCY}/BOOT-INF/lib /app/lib
COPY --from=build ${DEPENDENCY}/META-INF /app/META-INF
COPY --from=build ${DEPENDENCY}/BOOT-INF/classes /app

HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=5 \
  CMD wget -q -O /dev/null http://127.0.0.1:8080/actuator/health/liveness || exit 1

# Java 21 is container-aware. Deployments can replace JAVA_TOOL_OPTIONS when a different heap split
# is required; these defaults retain native/Jasper headroom within the pod memory limit.
ENV JAVA_TOOL_OPTIONS="-XX:InitialRAMPercentage=20.0 -XX:MaxRAMPercentage=60.0"

# Log timestamps and other JVM default-zone consumers use the TZ environment
# variable set by openshift.deploy.yml. The JDK includes the named-zone data,
# so no OS tzdata package is required on this Alpine image. Do not add
# -Duser.timezone here because it would override the deployment setting.
# Keep the full tiered JIT (no -XX:TieredStopAtLevel=1): report rendering, XML parsing and
# attachment inspection are CPU-bound and run while holding pooled Oracle connections.
ENTRYPOINT ["java","-Duser.name=LEXIS-API","-Duser.home=/tmp","-Djava.io.tmpdir=/tmp","-Djava.awt.headless=true","-XX:+UseParallelGC","-XX:MinHeapFreeRatio=20","-XX:MaxHeapFreeRatio=40","-XX:GCTimeRatio=4","-XX:AdaptiveSizePolicyWeight=90","-XX:ParallelGCThreads=2","-Djava.util.concurrent.ForkJoinPool.common.parallelism=8","-XX:CICompilerCount=2","-XX:+ExitOnOutOfMemoryError","-Djava.security.egd=file:/dev/./urandom","-cp","app:app/lib/*","ca.bc.gov.mof.lexis.LexisApiApplication"]
