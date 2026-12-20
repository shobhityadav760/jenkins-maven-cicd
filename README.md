# Jenkins Maven CI/CD Pipeline

An end-to-end Java CI/CD automation project demonstrating how modern DevOps tools integrate to build, test, analyze, package, publish, and deploy a Java application using **Jenkins** and **AWS EC2**.

The pipeline automates the complete software delivery lifecycle — from source code checkout to Docker container deployment — with automated code quality enforcement and application health verification.

---

## Project Overview

This project implements a multi-stage CI/CD pipeline integrating:

- **Jenkins** – Pipeline orchestration and automation
- **Maven** – Java build and dependency management
- **JUnit 5** – Automated unit and integration testing
- **JaCoCo** – Code coverage generation and reporting
- **SonarQube** – Static code analysis and quality assessment
- **SonarQube Quality Gate** – Automated quality enforcement
- **Nexus Repository** – Versioned Maven artifact management
- **Docker** – Application containerization
- **AWS EC2** – Distributed infrastructure and remote deployment
- **GitHub** – Source code management

---

## Architecture

```text
GitHub Repository
        │
        ▼
Jenkins Controller (EC2)
        │
        ├── Checkout (SCM)
        ├── Maven Build & Test (JUnit 5 + JaCoCo)
        ├── SonarQube Analysis & Quality Gate
        ├── Maven Packaging & Artifact Archiving
        └── Deploy Release JAR to Nexus Repository
        │
        ▼  (SSH / SCP)
Docker Host (EC2)
        │
        ├── Docker Build (eclipse-temurin:21-jre)
        ├── Docker Deploy (-p 8083:8081)
        └── Health Check (HTTP :8083/health)
```

---

## CI/CD Pipeline Stages

| # | Stage | Description |
|---|-------|-------------|
| 1 | **Checkout** | Jenkins retrieves the application source code from GitHub (`checkout scm`). |
| 2 | **Build** | Maven compiles the Java 21 application (`mvn clean compile`). |
| 3 | **Test** | JUnit 5 executes automated unit and HTTP endpoint tests, and JaCoCo generates coverage reports (`mvn test jacoco:report`). |
| 4 | **SonarQube Analysis** | Source code and JaCoCo XML coverage report are analyzed by SonarQube using `sonar-maven-plugin:5.1.0.4751`. |
| 5 | **Quality Gate** | Pipeline waits up to 5 minutes for SonarQube Quality Gate approval and aborts on failure (`abortPipeline: true`). |
| 6 | **Package** | Maven packages the executable JAR with `com.devops.App` as `Main-Class` (`mvn package`). |
| 7 | **Archive Artifact** | Jenkins archives and fingerprints `target/*.jar`. |
| 8 | **Deploy to Nexus** | Generates a temporary `nexus-settings.xml` using Jenkins credentials (`nexus-deploy-credentials`), publishes the versioned JAR to Nexus `maven-releases`, and removes the file via `trap`. |
| 9 | **Docker Build** | Copies `Dockerfile` and the JAR to the remote Docker EC2 host over SCP and builds `jenkins-maven-cicd:1.0.5`. |
| 10 | **Docker Deploy** | Replaces any existing container and launches the new container detached with `--restart unless-stopped` mapping `8083:8081`. |
| 11 | **Docker Health Check** | Waits 5 seconds and verifies availability via `curl -fsS http://localhost:8083/health`. |

Post-build actions always publish JUnit XML reports (`target/surefire-reports/*.xml`) and log pipeline success or failure status.

---

## Infrastructure

The project uses separate AWS EC2 instances in `us-east-1`:

| Server | Instance Type | Availability Zone | Responsibility |
|--------|---------------|-------------------|----------------|
| **Jenkins EC2** | `c7i-flex.large` | `us-east-1a` | CI/CD orchestration (Jenkins 2.580.3, Maven 3.8.7) |
| **SonarQube EC2** | `m7i-flex.large` | `us-east-1c` | Static code analysis & Quality Gate enforcement |
| **Docker EC2** | `c7i-flex.large` | `us-east-1a` | Nexus Repository (`:8082`) and Docker container deployment (`:8083`) |

Jenkins communicates with the Docker host over SSH using key-based authentication (`/var/lib/jenkins/.ssh/agent_key`) to transfer artifacts, build Docker images, deploy containers, and verify service health.

---

## Application Endpoints

The application uses the built-in JDK `com.sun.net.httpserver.HttpServer`, listening on port `8081` inside the container and exposed on host port `8083`.

| Endpoint | Content-Type | Purpose |
|----------|--------------|---------|
| `/` | `text/plain; charset=UTF-8` | Returns `Hello from Jenkins + Maven + Docker CI/CD Pipeline!` |
| `/health` | `application/json` | Returns application health status JSON |

Health check response:

```json
{"status":"UP","service":"jenkins-maven-cicd"}
```

---

## Project Screenshots

The following screenshots capture the actual implementation and successful execution of build **#17** (version **1.0.5**).

### 1. Jenkins CI/CD Pipeline Stages
![Jenkins CI/CD Pipeline Stages](screenshots/01-jenkins-pipeline.png)

### 2. Jenkins Successful Build Console
![Jenkins Successful Build Console](screenshots/02-jenkins-console-success.png)

### 3. Jenkinsfile Pipeline Configuration
![Jenkinsfile Pipeline Configuration](screenshots/03-jenkinsfile-stages.png)

### 4. Maven Build and Test Results
![Maven Build and Test Results](screenshots/04-maven-build-test.png)

### 5. JaCoCo Coverage Execution Data
![JaCoCo Coverage Execution Data](screenshots/05-jacoco-coverage.png)

### 6. SonarQube Project Dashboard
![SonarQube Project Dashboard](screenshots/06-sonarqube-dashboard.png)

### 7. SonarQube Quality Gate & Project Information
![SonarQube Quality Gate](screenshots/07-quality-gate.png)

### 8. Nexus Repository (`maven-releases`)
![Nexus Repository](screenshots/08-nexus-repository.png)

### 9. Nexus Maven Artifact Version 1.0.5
![Nexus Maven Artifact Version 1.0.5](screenshots/09-nexus-artifact-details.png)

### 10. Docker Image
![Docker Image](screenshots/10-docker-image.png)

### 11. Running Docker Container
![Running Docker Container](screenshots/11-docker-container.png)

### 12. Application Health Check
![Application Health Check](screenshots/12-application-health.png)

### 13. AWS EC2 Infrastructure
![AWS EC2 Infrastructure](screenshots/13-aws-infrastructure.png)

### 14. GitHub Repository
![GitHub Repository](screenshots/14-github-repository.png)

### 15. Jenkins Dashboard
![Jenkins Dashboard](screenshots/15-jenkins-dashboard.png)

---

## Key Features

- End-to-end automated CI/CD pipeline (`Jenkinsfile`)
- Distributed 3-node AWS EC2 infrastructure
- Automated Java 21 compilation and JUnit 5 unit/endpoint testing
- JaCoCo code coverage integrated with SonarQube (**83.3% coverage**, **0 issues**, **0.0% duplications**)
- SonarQube Quality Gate enforcement (`abortPipeline: true`)
- Credential-safe, versioned Maven release publishing to Nexus (`1.0.0` – `1.0.5`)
- Remote Docker image build and zero-manual-step container deployment over SSH/SCP
- Automated HTTP health verification post-deployment

---

## Technology Stack

`Java 21` | `Maven` | `JUnit 5` | `JaCoCo` | `Jenkins` | `SonarQube` | `Nexus Repository` | `Docker` | `AWS EC2` | `Ubuntu` | `Git` | `GitHub`

---

## Repository Structure

```text
jenkins-maven-cicd/
├── src/
│   ├── main/
│   │   └── java/com/devops/
│   │       └── App.java
│   └── test/
│       └── java/com/devops/
│           └── AppTest.java
├── screenshots/
│   ├── 01-jenkins-pipeline.png
│   ├── 02-jenkins-console-success.png
│   ├── 03-jenkinsfile-stages.png
│   ├── 04-maven-build-test.png
│   ├── 05-jacoco-coverage.png
│   ├── 06-sonarqube-dashboard.png
│   ├── 07-quality-gate.png
│   ├── 08-nexus-repository.png
│   ├── 09-nexus-artifact-details.png
│   ├── 10-docker-image.png
│   ├── 11-docker-container.png
│   ├── 12-application-health.png
│   ├── 13-aws-infrastructure.png
│   ├── 14-github-repository.png
│   └── 15-jenkins-dashboard.png
├── Jenkinsfile
├── Dockerfile
├── pom.xml
├── .gitignore
├── README.md
└── DOCUMENTATION.md
```

---

## Local Build & Verification

Run locally with Java 21 and Maven:

```bash
mvn clean test jacoco:report package
java --add-modules jdk.httpserver -jar target/jenkins-maven-cicd-1.0.5.jar
```

Verify the deployed application:

```bash
curl http://localhost:8083/health
```

Expected response:

```json
{"status":"UP","service":"jenkins-maven-cicd"}
```

For full technical setup, configuration details, troubleshooting notes, and release history, see [DOCUMENTATION.md](DOCUMENTATION.md).

---

## Learning Outcomes

This project demonstrates practical experience with:

- Declarative Jenkins pipeline engineering and credential handling
- Maven lifecycle automation, plugin configuration, and executable JAR packaging
- Automated JUnit 5 testing and JaCoCo coverage reporting
- SonarQube static analysis and Quality Gate gating
- Versioned artifact release management with Sonatype Nexus
- Lightweight Docker containerization with Eclipse Temurin JRE 21
- Multi-instance AWS EC2 networking and SSH-based remote deployment
- Post-deployment health verification

---

## Author

**Shobhit Yadav**  
DevOps & Cloud Engineer  
GitHub: [@shobhityadav760](https://github.com/shobhityadav760)

If you find this project useful, consider giving the repository a ⭐.
