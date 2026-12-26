pipeline {
    agent any

    stages {
        stage('Check Java') {
            steps {
                sh 'java -version'
            }
        }

        stage('Compile') {
            steps {
                sh 'bash ./mvnw -B compile'
            }
        }
    }
}
