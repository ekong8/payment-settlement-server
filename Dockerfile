FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src src
RUN mvn -q -B package -DskipTests \
 && java -Djarmode=tools -jar target/*.jar extract --destination out \
 && mv out/*.jar out/app.jar

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/out .

# 메모리 512MB, 느린 CPU의 무료 서버에 맞춘 설정입니다.
ENV JAVA_OPTS="-XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xmx160m -Xss512k -XX:ReservedCodeCacheSize=48m"

# DB 없이 한 번 켰다 끄면서 불러온 클래스를 저장해 둡니다(CDS). 다음부터 더 빨리 시작합니다.
RUN java $JAVA_OPTS -XX:ArchiveClassesAtExit=app.jsa \
      -Dspring.context.exit=onRefresh \
      -Dspring.flyway.enabled=false \
      -Dspring.jpa.hibernate.ddl-auto=none \
      -Dspring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false \
      -Dspring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MySQLDialect \
      -jar app.jar

USER nobody
CMD ["sh", "-c", "exec java $JAVA_OPTS -XX:SharedArchiveFile=app.jsa -jar app.jar"]
