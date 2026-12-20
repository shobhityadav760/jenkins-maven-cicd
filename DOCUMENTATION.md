# Technical Documentation — Jenkins Maven CI/CD Pipeline

This document provides detailed technical documentation for the `jenkins-maven-cicd` repository, covering application design, build configuration, CI/CD pipeline stages, infrastructure layout, verification results, and operational notes.

---

## 1. Application Architecture

### Coordinates
- **Group ID:** `com.devops`
- **Artifact ID:** `jenkins-maven-cicd`
- **Version:** `1.0.5`
- **Packaging:** Executable `jar`
- **Java Version:** `21`

### Source Code
- [`src/main/java/com/devops/App.java`](src/main/java/com/devops/App.java)
  - Uses the JDK built-in `com.sun.net.httpserver.HttpServer` (no external web framework dependencies).
  - `getMessage()` returns `"Hello from Jenkins + Maven + Docker CI/CD Pipeline!"`.
  - `startServer(int port)` binds to `0.0.0.0:<port>` and registers:
    - `/` (`text/plain; charset=UTF-8`) — returns the welcome message with HTTP `200`.
    - `/health` (`application/json`) — returns `{"status":"UP","service":"jenkins-maven-cicd"}` with HTTP `200`.
  - `main(String[] args)` starts the server on port `8081`.
- [`src/test/java/com/devops/AppTest.java`](src/test/java/com/devops/AppTest.java)
  - Uses JUnit 5 (`org.junit.jupiter:junit-jupiter:5.11.4`).
  - Starts the server on an ephemeral port (`0`) before each test and stops it after each test.
  - Tests:
    1. `testGetMessage()` — verifies welcome string.
    2. `testHomeEndpoint()` — sends HTTP GET to `/`, asserts status `200`, `text/plain`, and body.
    3. `testHealthEndpoint()` — sends HTTP GET to `/health`, asserts status `200`, `application/json`, and exact JSON payload.

---

## 2. Maven Build Configuration (`pom.xml`)

Configured plugins:

| Plugin | Version | Purpose |
|--------|---------|---------|
| `maven-compiler-plugin` | `3.13.0` | Compiles Java 21 source and target |
| `maven-surefire-plugin` | `3.5.2` | Runs JUnit 5 test suite and writes XML/text reports to `target/surefire-reports/` |
| `maven-jar-plugin` | `3.4.2` | Sets `Main-Class: com.devops.App` in `META-INF/MANIFEST.MF` so the JAR is executable |
| `jacoco-maven-plugin` | `0.8.12` | Runs `prepare-agent` to record execution data (`target/jacoco.exec`) during tests |

Nexus distribution management:

```xml
<distributionManagement>
    <repository>
        <id>nexus-releases</id>
        <name>Nexus Maven Releases</name>
        <url>http://172.31.9.45:8082/repository/maven-releases/</url>
    </repository>
</distributionManagement>
```

---

## 3. Containerization (`Dockerfile`)

```dockerfile
FROM eclipse-temurin:21-jre

WORKDIR /app

COPY jenkins-maven-cicd-*.jar app.jar

EXPOSE 8081

ENTRYPOINT ["java", "--add-modules", "jdk.httpserver", "-jar", "app.jar"]
```

- Uses the lightweight `eclipse-temurin:21-jre` runtime base image.
- Explicitly enables the `jdk.httpserver` module.
- Exposes container port `8081`, which Jenkins maps to host port `8083` (`-p 8083:8081`).
- Resulting image `jenkins-maven-cicd:1.0.5` is `457MB` on disk (`116MB` compressed content size).

---

## 4. Infrastructure Setup

Three AWS EC2 instances in `us-east-1` running Ubuntu:

| Role | Instance ID | Instance Type | AZ | Private IP / Notes |
|------|-------------|---------------|----|--------------------|
| Jenkins Controller | `i-06dbed802d661b55c` | `c7i-flex.large` | `us-east-1a` | Jenkins `2.580.3`, Maven tool `Maven-3.8.7` |
| SonarQube Server | `i-0b268a3b328974f41` | `m7i-flex.large` | `us-east-1c` | Configured in Jenkins as `SonarQube-Server` |
| Docker & Nexus Host | `i-0f0dbe8d5ddd924a4` | `c7i-flex.large` | `us-east-1a` | `172.31.9.45`; Nexus on `:8082`, App container on `:8083` |

### Jenkins Configuration Prerequisites
- **Tools:** Maven installation named `Maven-3.8.7`.
- **SonarQube Server:** System configuration named `SonarQube-Server` with a webhook pointing back to Jenkins so `waitForQualityGate` receives analysis results.
- **Credentials:** Username/Password credential with ID `nexus-deploy-credentials` for publishing to Nexus `maven-releases`.
- **SSH Key:** Private key stored at `/var/lib/jenkins/.ssh/agent_key` with its public key authorized for `ubuntu@172.31.9.45`.
- **Remote Directory:** `/home/ubuntu/jenkins-maven-cicd/` created on the Docker host with write access for `ubuntu` and Docker permissions enabled.

---

## 5. Pipeline Walkthrough (`Jenkinsfile`)

Environment variables:

| Variable | Value | Purpose |
|----------|-------|---------|
| `DOCKER_HOST_IP` | `172.31.9.45` | Private IP of the Docker EC2 host |
| `DOCKER_USER` | `ubuntu` | SSH user on the Docker EC2 host |
| `APP_NAME` | `jenkins-maven-cicd` | Docker image and container name |
| `APP_PORT` | `8083` | Host port mapped to container port `8081` |
| `IMAGE_TAG` | `1.0.5` | Docker image tag |
| `SSH_KEY` | `/var/lib/jenkins/.ssh/agent_key` | SSH identity file for remote deployment |

### Stage-by-Stage Execution
1. **Checkout:** Runs `checkout scm` to pull the repository from GitHub.
2. **Build:** Runs `mvn clean compile` to clean previous output and compile Java 21 sources.
3. **Test:** Runs `mvn test jacoco:report` to execute JUnit 5 tests and generate JaCoCo XML/HTML reports (`target/site/jacoco/jacoco.xml`).
4. **SonarQube Analysis:** Wraps execution in `withSonarQubeEnv('SonarQube-Server')` and invokes:
   ```bash
   mvn org.sonarsource.scanner.maven:sonar-maven-plugin:5.1.0.4751:sonar \
     -Dsonar.projectKey=jenkins-maven-cicd \
     -Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml
   ```
5. **Quality Gate:** Waits up to `5 MINUTES` via `waitForQualityGate abortPipeline: true`. Any failed condition halts the pipeline before packaging or deployment.
6. **Package:** Runs `mvn package` to build the executable JAR.
7. **Archive Artifact:** Archives `target/*.jar` in Jenkins with fingerprinting enabled.
8. **Deploy to Nexus:**
   - Disables shell tracing (`set +x`) and restricts file permissions (`umask 077`).
   - Registers `trap 'rm -f nexus-settings.xml' EXIT` to ensure credentials are never left on disk.
   - Uses `python3` (`xml.etree.ElementTree`) to build a temporary `nexus-settings.xml` from `NEXUS_USERNAME` / `NEXUS_PASSWORD`.
   - Runs `mvn -s nexus-settings.xml deploy -DskipTests`.
9. **Docker Build:** Transfers `Dockerfile` and `target/jenkins-maven-cicd-*.jar` via `scp` to `/home/ubuntu/jenkins-maven-cicd/`, then builds `jenkins-maven-cicd:1.0.5` over `ssh`.
10. **Docker Deploy:** Force-removes any existing `jenkins-maven-cicd` container (`|| true`) and runs:
    ```bash
    docker run -d \
      --name jenkins-maven-cicd \
      --restart unless-stopped \
      -p 8083:8081 \
      jenkins-maven-cicd:1.0.5
    ```
11. **Docker Health Check:** Waits 5 seconds and executes `curl -fsS http://localhost:8083/health` on the Docker host. Non-2xx responses fail the stage.

### Post Actions
- `always`: Publishes JUnit test results from `target/surefire-reports/*.xml`.
- `success`: Logs `Maven + SonarQube + Nexus + Docker CI/CD pipeline completed successfully!`.
- `failure`: Logs `Pipeline failed. Check the console output.`.

---

## 6. Verified Build Results (Build #17, Version `1.0.5`)

- **Jenkins Status:** `SUCCESS` (duration: `35 sec`, 20 December 2026)
- **JUnit 5 (`com.devops.AppTest`):** `Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.631 s`
- **JaCoCo:** `target/jacoco.exec` generated and imported into SonarQube
- **SonarQube (`Jenkins Maven CI/CD Demo`, key: `jenkins-maven-cicd`):**
  - Quality Gate: **Passed** (`Sonar way`)
  - Lines of code: `111`
  - Issues: `0`
  - Duplications: `0.0%`
  - Coverage: `83.3%`
- **Nexus (`maven-releases`):** `com.devops:jenkins-maven-cicd:1.0.5` published alongside previous releases `1.0.0` – `1.0.4`
- **Docker:** Container `681c3babdaed` running image `jenkins-maven-cicd:1.0.5` (`43c2d313ff9a`), port mapping `0.0.0.0:8083->8081/tcp`
- **Health Check:** `curl http://localhost:8083/health` returned:
  ```json
  {"status":"UP","service":"jenkins-maven-cicd"}
  ```

---

## 7. Repository Commit History (Milestones)

| Commit | Summary |
|--------|---------|
| `b72e3ff` | Initial Java Maven application with JUnit 5 tests |
| `e049691` | Added Jenkins Maven pipeline |
| `681836f` / `e8da985` | Added Nexus `distributionManagement` and Maven release publishing |
| `8db7254` | Release version `1.0.1` |
| `069dfc6` / `8e85c84` | Integrated SonarQube Maven scanner plugin and Quality Gate |
| `435426d` | Release version `1.0.2` |
| `32ef982` | Integrated Maven, SonarQube, Nexus, and Docker CI/CD stages |
| `e7f6379` | Added JaCoCo coverage reporting into the pipeline |
| `64d3b08` | Fixed Docker build artifact copy path |
| `ead3802` | Bumped release version to `1.0.4` |
| `bfe91c1` | Configured executable JAR manifest for Docker deployment (`1.0.5`) |

---

## 8. Potential Enhancements

- Derive `IMAGE_TAG` dynamically from `pom.xml` (avoiding duplicate version updates in `Jenkinsfile` and `pom.xml`).
- Reference `${SSH_KEY}`, `${DOCKER_USER}`, `${DOCKER_HOST_IP}`, `${APP_NAME}`, and `${IMAGE_TAG}` consistently inside the `Docker Build` stage (matching `Docker Deploy` and `Docker Health Check`).
- Add a clean remote directory step before `scp` so stale JARs from prior versions cannot match the `jenkins-maven-cicd-*.jar` glob inside `Dockerfile`.
- Add retry polling in `Docker Health Check` instead of a fixed `sleep 5`.
- Push Docker images to a container registry (e.g., Nexus Docker hosted repo, ECR, or Docker Hub) for reproducible rollbacks.
- Notice `06-sonarqube-dashboard.png` and `13-aws-infrastructure.png` reflect ephemeral AWS EC2 instances; rotate or tear down unused instances when not actively running demos.
