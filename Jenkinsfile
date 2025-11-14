pipeline {
    agent any
    
    parameters {
        choice(
            name: 'DEPLOY_ENV',
            choices: ['dev', 'staging', 'prod'],
            description: 'Выберите окружение для деплоя'
        )
        booleanParam(
            name: 'SKIP_TESTS',
            defaultValue: true,
            description: 'Пропустить выполнение тестов'
        )
    }
    
    environment {
        DOCKER_IMAGE = 'sales-monitor'
        DOCKER_TAG = "${env.BUILD_NUMBER}-${env.DEPLOY_ENV}"
    }
    
    stages {
        stage('Checkout') {
            steps {
                checkout scm
            }
        }
        
        stage('Build') {
            steps {
                script {
                    sh """
                    mvn clean package \
                    -DskipTests=${SKIP_TESTS}
                    """
                }
            }
        }
        
        stage('Docker Build') {
            steps {
                script {
                    sh """
                    docker build \
                    -t ${DOCKER_IMAGE}:${DOCKER_TAG} \
                    -t ${DOCKER_IMAGE}:latest \
                    .
                    """
                }
            }
        }
        
        stage('Test') {
            steps {
                script {
                    sh """
                    docker run -d --name test-sales-monitor \
                    -p 8081:8080 \
                    ${DOCKER_IMAGE}:${DOCKER_TAG}
                    
                    sleep 30
                    
                    curl -f http://localhost:8081/api/monitoring/health || exit 1
                    
                    docker stop test-sales-monitor
                    docker rm test-sales-monitor
                    """
                }
            }
        }
        
        stage('Deploy') {
            steps {
                script {
                    sh """
                    docker-compose down || true
                    docker-compose up -d
                    
                    sleep 15
                    
                    curl -f http://localhost:8080/api/monitoring/health
                    """
                }
            }
        }
    }
    
    post {
        always {
            sh 'docker rm -f test-sales-monitor || true'
            sh 'docker image prune -f || true'
        }
    }
}