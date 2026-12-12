pipeline {
    agent any

    stages {
        stage('Checkout') {
            steps {
                checkout scm
                sh 'ls -la'
            }
        }
        stage('Check Tools') {
            steps {
                sh 'git --version'
                sh 'docker --version || echo "Docker not installed"'
                sh 'mvn -version || echo "Maven not installed"'
            }
        }
    }
}
