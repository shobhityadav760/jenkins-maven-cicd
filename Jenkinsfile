pipeline {

    agent any

    tools {
        maven 'Maven-3.8.7'
    }

    options {
        timestamps()
    }

    stages {

        stage('Checkout') {
            steps {
                checkout scm
            }
        }

        stage('Build') {
            steps {
                sh 'mvn clean compile'
            }
        }

        stage('Test') {
            steps {
                sh 'mvn test'
            }
        }

        stage('SonarQube Analysis') {
            steps {
                withSonarQubeEnv('SonarQube-Server') {
                    sh 'mvn org.sonarsource.scanner.maven:sonar-maven-plugin:5.1.0.4751:sonar -Dsonar.projectKey=jenkins-maven-cicd'
                }
            }
        }

        stage('Quality Gate') {
            steps {
                timeout(time: 5, unit: 'MINUTES') {
                    waitForQualityGate abortPipeline: true
                }
            }
        }

        stage('Package') {
            steps {
                sh 'mvn package'
            }
        }

        stage('Archive Artifact') {
            steps {
                archiveArtifacts artifacts: 'target/*.jar',
                                 fingerprint: true
            }
        }

        stage('Deploy to Nexus') {
            steps {
                withCredentials([usernamePassword(
                    credentialsId: 'nexus-deploy-credentials',
                    usernameVariable: 'NEXUS_USERNAME',
                    passwordVariable: 'NEXUS_PASSWORD'
                )]) {
                    sh '''
                        set +x
                        umask 077
                        trap 'rm -f nexus-settings.xml' EXIT

                        python3 - <<'PY'
import os
import xml.etree.ElementTree as ET

settings = ET.Element("settings")
servers = ET.SubElement(settings, "servers")
server = ET.SubElement(servers, "server")

ET.SubElement(server, "id").text = "nexus-releases"
ET.SubElement(server, "username").text = os.environ["NEXUS_USERNAME"]
ET.SubElement(server, "password").text = os.environ["NEXUS_PASSWORD"]

ET.ElementTree(settings).write(
    "nexus-settings.xml",
    encoding="utf-8",
    xml_declaration=True
)
PY

                        mvn -s nexus-settings.xml deploy -DskipTests
                    '''
                }
            }
        }
    }

    post {
        always {
            junit 'target/surefire-reports/*.xml'
        }

        success {
            echo 'Maven + SonarQube + Nexus pipeline completed successfully!'
        }

        failure {
            echo 'Pipeline failed. Check the console output.'
        }
    }
}
