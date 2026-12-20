FROM eclipse-temurin:21-jre

WORKDIR /app

COPY jenkins-maven-cicd-*.jar app.jar

EXPOSE 8081

ENTRYPOINT ["java", "--add-modules", "jdk.httpserver", "-jar", "app.jar"]
