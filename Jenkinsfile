// Compila, prueba y empaqueta el backend y el frontend. Cómo crear el servidor: jenkins/README.md
pipeline {
    agent any

    triggers {
        // Revisa cada 5 minutos si hay cambios en alguno de los dos repositorios
        pollSCM('H/5 * * * *')
    }

    options {
        skipDefaultCheckout()
        disableConcurrentBuilds()
        timeout(time: 30, unit: 'MINUTES')
    }

    stages {
        stage('Obtener el código') {
            steps {
                deleteDir()
                dir('backend') {
                    checkout scm
                }
                dir('frontend') {
                    // La misma rama y las mismas credenciales del backend
                    checkout scmGit(
                        branches: scm.branches,
                        userRemoteConfigs: [[
                            url: scm.userRemoteConfigs[0].url.replace('FarmaRed-Backend', 'FarmaRed-Frontend'),
                            credentialsId: scm.userRemoteConfigs[0].credentialsId
                        ]]
                    )
                }
            }
        }

        stage('Compilar') {
            parallel {
                stage('Backend') {
                    steps {
                        dir('backend') {
                            sh 'mvn -B -ntp test-compile'
                        }
                    }
                }
                stage('Frontend') {
                    steps {
                        dir('frontend') {
                            // Instala las versiones exactas de package-lock.json
                            sh 'npm ci --no-audit --no-fund'
                            sh 'npm run build'
                        }
                    }
                }
            }
        }

        stage('Pruebas unitarias') {
            parallel {
                stage('JUnit') {
                    steps {
                        dir('backend') {
                            sh 'mvn -B -ntp test'
                        }
                    }
                }
                stage('Angular') {
                    steps {
                        dir('frontend') {
                            sh 'npm test -- --watch=false --reporters=default --reporters=junit --output-file=coverage/junit.xml'
                        }
                    }
                }
            }
            post {
                always {
                    junit 'backend/target/surefire-reports/*.xml, frontend/coverage/junit.xml'
                }
            }
        }

        stage('Reporte de cobertura') {
            steps {
                // mvn test ya generó el reporte de JaCoCo
                recordCoverage(
                    tools: [[parser: 'JACOCO', pattern: 'backend/target/site/jacoco/jacoco.xml']],
                    sourceDirectories: [[path: 'backend/src/main/java']]
                )
                archiveArtifacts 'backend/target/site/jacoco/**'
            }
        }

        stage('Verificar la cobertura') {
            steps {
                dir('backend') {
                    // El mínimo está en pom.xml, para que sea el mismo al ejecutar mvn verify
                    sh 'mvn -B -ntp jacoco:check@verificar'
                }
            }
        }

        stage('Empaquetar') {
            steps {
                dir('backend') {
                    sh 'mvn -B -ntp package -DskipTests'
                }
                sh 'tar -czf farmared-frontend.tar.gz -C frontend/dist/farmared-frontend browser'
                archiveArtifacts artifacts: 'backend/target/*.jar, farmared-frontend.tar.gz', fingerprint: true
            }
        }
    }
}
