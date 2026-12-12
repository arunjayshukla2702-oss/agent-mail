pipeline {
    agent any

    environment {
        IMAGE = "agent-mail"
        TAG   = "${env.GIT_COMMIT.take(7)}"
    }

    stages {
        stage('Build and Test') {
            steps {
                sh 'mvn -B clean verify'
            }
        }
        stage('Docker Build') {
            steps {
                sh 'docker build -t $IMAGE:$TAG .'
            }
        }
    }

    post {
        always {
            junit allowEmptyResults: true, testResults: '**/target/surefire-reports/*.xml'
        }
    }
}
