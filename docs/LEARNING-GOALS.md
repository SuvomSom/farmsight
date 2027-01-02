# Learning goals

FarmSight is also a learning project. This page lists its 51 goals and links each one to the code and evidence that show it.

**Status values:** *Not started*, *In progress*, *Done*. A goal is *Done* only when it has a link to code, evidence and a short explanation. Until then, the evidence column shows what is planned.

**Progress: 0 of 51 done.**

## Profiling

| # | Goal | Phase | Evidence | Status |
|---|---|---|---|---|
| 1 | What profiling is, when to profile, and how it differs from monitoring and benchmarking | 3 | Written guide with examples from this project | Not started |
| 2 | Types of profiling: CPU, memory, I/O, network and concurrency | 3 | Written guide, with a lab for each type | Not started |
| 3 | Profiling tools (Java) | 3 | Java Flight Recorder, JDK Mission Control, async-profiler | Not started |
| 4 | CPU profiling: sampling and instrumentation, hot paths, expensive functions | 4 | CPU hot path lab | Not started |
| 5 | Memory profiling: heap usage, allocations, memory leaks | 4 | Leaking simulation cache lab | Not started |
| 6 | I/O and database profiling: slow queries and expensive I/O | 2 | Slow query lab with `EXPLAIN ANALYZE` | Not started |
| 7 | Reading profiler output: call trees, flame graphs, hotspots | 3 | First flame graph lab | Not started |
| 8 | Identifying bottlenecks from profiler data | 4 | Lab results before and after each fix | Not started |
| 9 | Common performance anti-patterns: N+1 queries, unnecessary allocations, blocking calls | 5 | N+1 query lab and blocking price-model call lab | Not started |

## Application deployment

| # | Goal | Phase | Evidence | Status |
|---|---|---|---|---|
| 10 | Deployment strategies | 6 | Blue/green release, one service at a time | Not started |
| 11 | Deployment tools and technologies | 6 | Docker Compose, Jenkins, Kubernetes | Not started |
| 12 | Cloud deployment | 6 | `price-model` on a free cloud plan, with sample data | Not started |
| 13 | On-premises deployment | 3 | The whole system on one PC, with a public link | Not started |
| 14 | Continuous integration and continuous deployment | 1 | Jenkins pipeline | Not started |
| 15 | Containerization and orchestration | 6 | Docker images and a small Kubernetes demo | Not started |
| 16 | Monitoring and logging | 6 | Prometheus, Grafana and Loki | Not started |
| 17 | Security in application deployment | 1 | Secret scan, image scan, separate database logins | Not started |
| 18 | Rollback and disaster recovery | 6 | Automatic rollback and a restore drill | Not started |
| 19 | Best practices for application deployment | 6 | Guides for deploy, rollback and restore | Not started |
| 20 | Jenkins: basics | 1 | [Jenkins in Docker](../deploy/compose.ci.yml), with builds on a [separate agent](../deploy/jenkins/agent/Dockerfile) | In progress |
| 21 | Jenkins: freestyle project | 6 | Nightly backup job | Not started |
| 22 | Jenkins: pipeline project | 1 | `Jenkinsfile` | Not started |
| 23 | Jenkins: configuration | 1 | [Every setting in one file](../deploy/jenkins/jenkins.yml), and [fixed plugin versions](../deploy/jenkins/controller/plugins.txt) | In progress |
| 24 | Docker: optimizing images | 1 | One small multi-stage Dockerfile for the Java services | Not started |
| 25 | Docker: security | 1 | Non-root images and an image scan | Not started |
| 26 | Docker: resource management | 1 | CPU and memory limits for the [core](../deploy/compose.core.yml) and [CI](../deploy/compose.ci.yml) groups, then measurements | In progress |
| 27 | Docker: custom registries | 1 | [Private registry with a password](../deploy/compose.ci.yml), then the project's images | In progress |

## Debugging techniques

| # | Goal | Phase | Evidence | Status |
|---|---|---|---|---|
| 28 | Conditional breakpoints and actions | 2 | Breakpoint that stops only on large withdrawals | Not started |
| 29 | Attach to process | 1 | Debugger attached to a service in Docker | Not started |
| 30 | Debugging child processes | 5 | Python training started as a child process | Not started |
| 31 | Debugging mixed code bases | 5 | One request followed through Next.js, Java and Python | Not started |
| 32 | Debugging multi-threaded applications | 2 | Deadlock found with a thread dump | Not started |
| 33 | Core dump analysis | 7 | Crash in a small C library | Not started |
| 34 | Reproducing an issue from a different environment | 2 | Timezone bug that changes the month of a withdrawal limit | Not started |

## Logging

| # | Goal | Phase | Evidence | Status |
|---|---|---|---|---|
| 35 | Introduction to logging | 1 | Written guide | Not started |
| 36 | Basic logging concepts | 1 | Written guide and the shared logging setup | Not started |
| 37 | Different log types | 1 | An [audit log](../services/identity-service/src/main/java/com/farmsight/identity/approval/ApprovalService.java) of who approved, blocked or signed in, apart from the application log | In progress |
| 38 | Log levels | 1 | Rules for each level, and changing a level while running | Not started |
| 39 | Logging objects | 1 | [Masking](../common/src/main/java/com/farmsight/common/logging/SensitiveData.java) of private values in every log line | In progress |
| 40 | Log rotation and retention | 6 | Rotation and retention settings | Not started |
| 41 | Structured logging | 1 | [One JSON object per line](../common/src/main/resources/logback-spring.xml) with service name and request ID | In progress |
| 42 | Logging frameworks and libraries | 1 | SLF4J and Logback, [set up once](../common/src/main/resources/logback-spring.xml) for all services | In progress |
| 43 | Asynchronous logging | 1 | [Async log writer](../common/src/main/resources/logback-spring.xml) that never drops a line | In progress |
| 44 | Distributed logging | 6 | One request ID searched across REST and Kafka | Not started |

## Operating system

| # | Goal | Phase | Evidence | Status |
|---|---|---|---|---|
| 45 | Advanced shell scripting | 1 | [Start and set up the CI group](../deploy/scripts/start-ci.sh), and check [core](../deploy/scripts/check-core.sh) and [CI](../deploy/scripts/check-ci.sh), with error handling | In progress |
| 46 | Service and system management | 3 | systemd services and timers in Ubuntu | Not started |
| 47 | Security and troubleshooting | 3 | Firewall, SSH, permissions and a troubleshooting guide | Not started |

## Unit testing

| # | Goal | Phase | Evidence | Status |
|---|---|---|---|---|
| 48 | Test-driven development | 2 | Money rules written test first, visible in the commit history | Not started |
| 49 | Testing asynchronous and multi-threaded code | 3 | [Same event in eight threads](../common/src/test/java/com/farmsight/common/idempotency/ProcessedEventsIT.java), [two Super Admins blocking each other](../services/identity-service/src/test/java/com/farmsight/identity/approval/ApprovalIT.java), [eight requests that share one answer](../services/gateway-service/src/test/java/com/farmsight/gateway/security/TokenCheckTest.java), then simultaneous withdrawals | In progress |
| 50 | Code coverage and metrics | 1 | 80% coverage check for each service | Not started |
| 51 | Continuous integration and test automation | 1 | Every test runs in the pipeline | Not started |
