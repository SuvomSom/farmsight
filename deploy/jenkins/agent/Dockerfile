# The machine that runs the pipeline: Java, and the tools that the stages need.
# The scanners see every secret of a build, so they are pinned by their content and not by a name
# that someone could move. Trivy's Docker images were replaced by harmful ones in March 2026.
FROM aquasec/trivy:0.77.0@sha256:6c905f47039ccead7e05e9c452b9a880e02d5a410d7eb6b70fa71fd9f7f54a36 AS trivy
FROM zricethezav/gitleaks:v8.30.1@sha256:c00b6bd0aeb3071cbcb79009cb16a60dd9e0a7c60e2be9ab65d25e6bc8abbb7f AS gitleaks
FROM node:24.22.3-trixie-slim AS node
FROM docker:29.10.2-cli-alpine3.25 AS docker

FROM eclipse-temurin:25.0.5.1_2-jdk-noble AS jdk

FROM jenkins/ssh-agent:9.11.0-jdk25

# The Maven wrapper needs both. Without unzip it downloads another archive than the one we checked.
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl unzip \
    && rm -rf /var/lib/apt/lists/* /opt/java/openjdk
# This base image has no Java compiler, so its Java is replaced.
COPY --from=jdk /opt/java/openjdk /opt/java/openjdk

COPY --from=trivy /usr/local/bin/trivy /usr/local/bin/
COPY --from=gitleaks /usr/bin/gitleaks /usr/local/bin/
COPY --from=docker /usr/local/bin/docker /usr/local/bin/
COPY --from=docker /usr/local/libexec/docker/cli-plugins/docker-buildx /usr/local/libexec/docker/cli-plugins/
COPY --from=node /usr/local/bin/node /usr/local/bin/
COPY --from=node /usr/local/lib/node_modules /usr/local/lib/node_modules
RUN ln -s ../lib/node_modules/npm/bin/npm-cli.js /usr/local/bin/npm \
    && ln -s ../lib/node_modules/npm/bin/npx-cli.js /usr/local/bin/npx

COPY start.sh /usr/local/bin/start-agent
ENTRYPOINT ["sh", "/usr/local/bin/start-agent"]
