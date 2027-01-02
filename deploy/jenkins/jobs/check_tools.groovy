// A small job that proves the agent has every tool, and can push to the registry.
pipelineJob('check-tools') {
    displayName('Check the tools')
    description('Run it after changing the agent or the passwords. It does not build FarmSight.')
    definition {
        cps {
            sandbox()
            script('''
                pipeline {
                    agent any
                    options {
                        timeout(time: 5, unit: 'MINUTES')
                        buildDiscarder(logRotator(numToKeepStr: '5'))
                    }
                    stages {
                        stage('Tools') {
                            steps {
                                sh 'java -version && javac -version'
                                sh 'curl --version && unzip -v'
                                sh 'node --version && npm --version'
                                sh 'git --version'
                                sh 'gitleaks version'
                                sh 'trivy --version'
                            }
                        }
                        stage('Docker') {
                            steps {
                                sh 'docker version'
                            }
                        }
                        stage('Registry') {
                            environment {
                                REGISTRY = credentials('registry')
                                IMAGE = 'localhost:5000/check:latest'
                                // The sign-in is forgotten with the workspace.
                                DOCKER_CONFIG = "${WORKSPACE_TMP}/docker"
                            }
                            steps {
                                sh 'echo "$REGISTRY_PSW" | docker login localhost:5000 -u "$REGISTRY_USR" --password-stdin'
                                sh 'printf "FROM scratch\\nLABEL purpose=check\\n" | docker build -q -t "$IMAGE" -'
                                sh 'docker push -q "$IMAGE" && docker rmi "$IMAGE" && docker pull -q "$IMAGE"'
                            }
                            post {
                                always {
                                    sh 'docker rmi "$IMAGE" || true; rm -rf "$DOCKER_CONFIG"'
                                }
                            }
                        }
                    }
                }
            '''.stripIndent())
        }
    }
}
