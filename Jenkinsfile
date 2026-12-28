pipeline {
    agent any

    stages {
        stage('Check Java') {
            steps {
                sh 'java -version'
            }
        }

        stage('Verify') {
            environment {
                TZ = 'Asia/Seoul'
                DB_URL = 'jdbc:mysql://127.0.0.1:3307/moadakku'
                SMTP_HOST = 'localhost'
                SMTP_USERNAME = 'ci-placeholder'
                SMTP_PASSWORD = 'ci-placeholder'
                KAKAO_CLIENT_ID = 'ci-placeholder'
                KAKAO_CLIENT_SECRET = 'ci-placeholder'
            }
            steps {
                withCredentials([usernamePassword(
                    credentialsId: 'moadakku-ci-db',
                    usernameVariable: 'DB_USERNAME',
                    passwordVariable: 'DB_PASSWORD'
                )]) {
                    sh 'bash ./mvnw -B clean verify'
                }
            }
            post {
                always {
                    junit testResults: 'target/surefire-reports/*.xml', allowEmptyResults: true
                }
            }
        }
    }
}
