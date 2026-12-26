FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace/app

COPY mvnw .
COPY .mvn .mvn
COPY pom.xml .
COPY checkstyle-rules.xml .
COPY pmd-ruleset.xml .
COPY src src

# Fix executable permissions and line endings
RUN chmod +x ./mvnw && \
    sed -i 's/\r$//' ./mvnw && \
    ./mvnw install -DskipTests

# Unpack the jar into app.jar and its libraries, which starts faster and is required by the class archive below
RUN java -Djarmode=tools -jar target/commerce-*.jar extract --destination target/extracted && \
    mv target/extracted/commerce-*.jar target/extracted/app.jar

FROM eclipse-temurin:21-jre
VOLUME /tmp
WORKDIR /app

# The libraries change less often than the application, so they have their own layer
COPY --from=build /workspace/app/target/extracted/lib lib
COPY --from=build /workspace/app/target/extracted/app.jar app.jar

# Class data sharing: a training run that stops before serving requests archives the loaded classes in app.jsa, so
# the application starts faster. It connects to nothing: the settings only let the context start without a database.
RUN MYSQL_HOST=localhost:3306 MYSQL_USER=none MYSQL_PASSWORD=none \
    java -XX:ArchiveClassesAtExit=app.jsa -Dspring.context.exit=onRefresh -Dspring.profiles.active=cloud \
        -Dspring.jpa.database-platform=org.hibernate.dialect.MySQLDialect \
        -Dspring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false \
        -jar app.jar && \
    test -s app.jsa

# Extra JVM options can be set in the JAVA_TOOL_OPTIONS variable
ENTRYPOINT ["java","-XX:SharedArchiveFile=app.jsa","-jar","app.jar"]
