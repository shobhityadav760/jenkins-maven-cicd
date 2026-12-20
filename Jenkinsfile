pipeline {
    agent any

    tools {
        maven 'Maven-3.8.7'
    }

    options {
        timestamps()
    }

    environment {
        DOCKER_HOST_IP = '172.31.9.45'
        DOCKER_USER = 'ubuntu'
        APP_NAME = 'jenkins-maven-cicd'
        APP_PORT = '8083'
        IMAGE_TAG = '1.0.3'
        SSH_KEY = '/var/lib/jenkins/.ssh/agent_key'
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
                sh 'mvn test jacoco:report'
            }
        }

        stage('SonarQube Analysis') {
            steps {
                withSonarQubeEnv('SonarQube-Server') {
                    sh 'mvn org.sonarsource.scanner.maven:sonar-maven-plugin:5.1.0.4751:sonar -Dsonar.projectKey=jenkins-maven-cicd -Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml'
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

        stage('Docker Build') {
    steps {
        sh '''
            scp -i /var/lib/jenkins/.ssh/agent_key \
                -o StrictHostKeyChecking=accept-new \
                Dockerfile target/jenkins-maven-cicd-*.jar \
                ubuntu@172.31.9.45:/home/ubuntu/jenkins-maven-cicd/

            ssh -i /var/lib/jenkins/.ssh/agent_key \
                -o StrictHostKeyChecking=accept-new \
                ubuntu@172.31.9.45 \
                'cd /home/ubuntu/jenkins-maven-cicd && docker build -t jenkins-maven-cicd:1.0.3 .'
        '''
    }
}
                                  
       

       stage('Docker Deploy') {
    steps {
        sh '''
            ssh -i ${SSH_KEY} \
                -o BatchMode=yes \
                -o StrictHostKeyChecking=accept-new \
                ${DOCKER_USER}@${DOCKER_HOST_IP} "
                    docker rm -f ${APP_NAME} 2>/dev/null || true

                    docker run -d \
                        --name ${APP_NAME} \
                        --restart unless-stopped \
                        -p ${APP_PORT}:8081 \
                        ${APP_NAME}:${IMAGE_TAG}
                "
        '''
    }
}

                                 

        stage('Docker Health Check') {
            steps {
                sh '''
                    sleep 5

                    ssh -i ${SSH_KEY} \
                        -o BatchMode=yes \
                        ${DOCKER_USER}@${DOCKER_HOST_IP} \
                        "curl -fsS http://localhost:${APP_PORT}/health"
                '''
            }
        }
    }

    post {
        always {
            junit 'target/surefire-reports/*.xml'
        }

        success {
            echo 'Maven + SonarQube + Nexus + Docker CI/CD pipeline completed successfully!'
        }

        failure {
            echo 'Pipeline failed. Check the console output.'
        }
    }
}
