FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /app
# Use the documented Google Cloud Maven Central mirror for cloud builds.
RUN mkdir -p /root/.m2 && printf '%s\n' '<settings><mirrors><mirror><id>google-maven-central</id><name>Cloud Storage Maven Central mirror</name><url>https://maven-central.storage-download.googleapis.com/maven2/</url><mirrorOf>central</mirrorOf></mirror></mirrors></settings>' > /root/.m2/settings.xml
COPY pom.xml .
COPY src ./src
RUN mvn -B -DskipTests package
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN groupadd --system app && useradd --system --gid app app
COPY --from=build /app/target/helpdesk-1.0.0.jar /app/helpdesk.jar
USER app
ENV JAVA_TOOL_OPTIONS="-Xmx280m -XX:MaxMetaspaceSize=128m -XX:+UseSerialGC"
EXPOSE 8080
ENTRYPOINT ["java","-jar","/app/helpdesk.jar"]
