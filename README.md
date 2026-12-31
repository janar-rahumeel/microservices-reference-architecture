# Microservices Reference Architecture (Work in Progress)

Reference implementation of production-grade microservices
architecture patterns. Spring Boot services follow hexagonal architecture and
domain-driven design. An Angular SPA calls them through an API gateway
behind Traefik and authenticates against Keycloak via OIDC. Services
talk to each other over versioned REST APIs (HTTP service clients) and
publish domain events via RabbitMQ. The setup also covers
centralized feature flags (Togglz), observability (Grafana stack, Elastic),
a Harbor container registry with Trivy vulnerability scanning and GitLab
CI pipelines with SonarQube quality gates on merge requests

All services, shared libraries and the UI live in this one repository, a monorepo,
yet every module is built, verified, released and deployed on its own

The services and the UI live under `apps`, the shared libraries under `libs`

See [CI/CD Strategy](etc/docs/ci-cd-strategy.md) for how changes are built, released and deployed

## 🧱 Monorepo Build (Nx)

Nx runs the build of every module and reuses the results of builds whose inputs did not change

Install Nx and the Node it runs on:

```bash
make nx-bootstrap
```

Verify every module, only modules with changed inputs run, the others are taken from the cache:

```bash
make nx ARGS="run-many -t verify"
```

> ⚠️ **Note:** The Nx Maven plugin is still experimental. A run can stop making progress when the plugin loses the result of a finished task ([nrwl/nx#38232](https://github.com/nrwl/nx/issues/38232)), cancel it and run it again, finished tasks are taken from the cache. Until the Maven plugin is stable, Gradle with the stable Nx Gradle plugin is the mature alternative for Nx in a JVM monorepo

## Local Environment Setup

This repository includes a complete local environment setup guide
covering TLS, certificates, identity, messaging, observability, and
service configuration

### 🔐 Security & TLS

[Local TLS Setup](etc/docs/local-tls-setup.md) - Step CA setup, local certificate authority, and HTTPS configuration for all services

> ⚠️ **Demo vs. PRODUCTION Security Considerations**
>
> This setup demonstrates:
> - **Client Credentials Flow (M2M):** External service-to-service authentication
> - **Authorization Code Flow with PKCE:** User authentication for the Angular SPA
> - **TLS and Basic Auth:** Internal service-to-service communication security
>
> For **demo purposes**, the configuration is intentionally simplified to make local setup and testing easier.
>
> For **production**, see [Security Considerations](etc/docs/security-considerations.md).

### 🌐 Ingress & Routing

Traefik provides the HTTP entry point for the MRA infrastructure and routes requests to internal services based on the requested host and path

Start Traefik:

```bash
make deploy-traefik
```

The configured local domains include:

* `https://ui.mra.local:8443` → Angular UI
* `https://api.mra.local:8443` → API Gateway
* `https://kc.mra.local:8443` → Keycloak
* `https://feature.mra.local:8443` → Togglz Console
* `https://registry.mra.local:8443` → Harbor container registry
* `https://gitlab.mra.local:8443` → GitLab source control and CI
* `https://sonar.mra.local:8443` → SonarQube code quality

### 🔑 Identity & Authentication

Start Keycloak infrastructure:

```bash
make deploy-keycloak-db
make deploy-keycloak
```

URL: https://kc.mra.local:8443 (credentials mra:mra123)

### 📦 Container Registry (Harbor + Trivy)

Harbor is the private container registry for the MRA images. Trivy scans every pushed image and generates its SBOM; images with **High** or **Critical** vulnerabilities cannot be pulled

Start Harbor:

```bash
make deploy-harbor
```

URL: https://registry.mra.local:8443 (login via Keycloak mra-demo:mra-demo, local fallback admin:mra123)

### 🦊 Source Control & CI (GitLab)

GitLab hosts a copy of the repository and contains the build, release and deployment pipelines

Deployment to the local Docker environment is for demo purposes only, a real environment would run on Kubernetes or another cluster platform

Start GitLab:

```bash
make deploy-gitlab
make push-gitlab
```

URL: https://gitlab.mra.local:8443 (credentials mra:Mra12345)

### 🔍 Code Quality (SonarQube)

SonarQube analyses every module as its own project (`mra-<module>`) on branch and merge request pipelines and nightly on master

Start SonarQube:

```bash
make deploy-sonarqube
```

URL: https://sonar.mra.local:8443 (credentials mra:Mra12345Mra!)

### 🐘 Database

Start PostgreSQL (credentials mra:mra123):

```bash
make deploy-mra-db
```

The databases of the core, feature and worker services are created together with the volume. If the volume is older than the worker database, see [Rollout](etc/docs/reliable-messaging.md#8-rollout)

### 🐇 Messaging (RabbitMQ)

RabbitMQ provides asynchronous communication between microservices. Services publish and consume domain events using exchanges and routing keys, enabling reliable, loosely coupled, event-driven workflows

Events are published through a transactional outbox and consumed idempotently, messages that keep failing end up in a dead letter queue. See [Reliable Messaging](etc/docs/reliable-messaging.md)

> 💡 **Note:** The outbox uses the Spring Modulith event publication registry. Once [Namastack Outbox](https://github.com/namastack/namastack-outbox) is mature enough, it can be adopted through the Spring Modulith integration (`spring.modulith.events.externalization.mode=outbox`). It would add event ordering per key and coordination between several service instances, and replace the custom publisher and resubmission code

Start RabbitMQ:

```bash
make deploy-rabbitmq
```

Management UI: http://localhost:15672

### 📈 Observability

Start the observability stack:

```bash
make deploy-grafana
make deploy-elastic-agent
```

#### Grafana

URL: http://localhost:9445 (credentials mra:mra123)

Grafana provides dashboards for application metrics, distributed traces, and infrastructure monitoring

#### Prometheus

URL: http://localhost:9444

Prometheus scrapes metrics exposed by Spring Boot Actuator endpoints and Blackbox Exporter and
stores them for visualization and alerting in Grafana

#### Blackbox Exporter

Blackbox Exporter performs external endpoint and service health probes and exposes the probe results as Prometheus metrics

#### Tempo

Tempo receives distributed traces from Spring Boot applications via
OpenTelemetry, enabling end-to-end tracing across services

#### Kibana

URL: http://localhost:9446 (credentials mra:mra123)

Kibana provides log exploration, search, and visualization for logs stored in Elasticsearch

#### Elasticsearch

Elasticsearch stores structured application logs in ECS format and
provides the backend for log search and analysis

#### Elastic Agent

Elastic Agent collects Spring Boot ECS-structured application logs and forwards them to Elasticsearch

### 🧩 Build & Start Applications

```bash
make release-images
make deploy-applications
```

> ⚠️ **Warning:** `make release-images` builds all images locally and pushes them to Harbor's snapshot project. Deployment always pulls the images from Harbor, so wait for the Trivy scan of a fresh push to finish first

#### UI

URL: https://ui.mra.local:8443

#### API Gateway

URL: https://api.mra.local:8443

Swagger UI: https://api.mra.local:8443/swagger-ui/index.html

#### Core Microservice

No public URL (accessible through the API Gateway)

#### Feature Microservice

Togglz Console: https://feature.mra.local:8443

#### Worker Microservice

No public URL

#### Token Microservice (experimental)

This service explores a backend-mediated OAuth2/OIDC approach where valid access and refresh tokens are kept out of the browser. The token microservice manages the tokens server-side and exposes only a secure session to the SPA

The existing SPA OAuth2 Authorization Code Flow remains fully supported and works as before. This allows both approaches to be evaluated side by side without changing the existing SPA authentication flow

```bash
make deploy-token-experimental
```

No public URL

Dependencies:

```bash
make deploy-traefik-experimental
make deploy-redis-experimental
```

### 🔄 Reset to Initial State

To reset the local infrastructure and remove all Docker volumes created by this project:

```bash
make reset
```

This removes the containers and their associated named volumes, including persisted data for services such as PostgreSQL, Elasticsearch, RabbitMQ, etc.

> ⚠️ **Warning:** This permanently deletes all data stored in the Compose volumes. Configuration files and other files mounted from the project directory are not affected

## Architecture

The architecture is maintained as **Architecture as Code** using LikeC4

```bash
make start-c4
```

Viewer URL: http://localhost:5173

The diagrams include product, operational platform, RabbitMQ, and runtime dependency views

The LikeC4 model is defined in `etc/c4/architecture.c4`
