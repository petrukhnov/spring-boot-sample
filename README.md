
# Run services, PostgreSQL, and RabbitMQ

```shell
docker compose --profile auth --profile inventory-api --profile notification-service up --build -d
docker compose --profile auth --profile inventory-api --profile notification-service down
```

Or alternatively with podman:

```shell
podman-compose --profile auth --profile inventory-api --profile notification-service up --build -d
podman-compose --profile auth --profile inventory-api --profile notification-service down
```

# test scenarios

[manual-test-scenarios.md](manual-test-scenarios.md)

[manual-tests](docs/manual-tests) - to run them with Intellij IDEA



# Inventory microservices

This repository contains three independently runnable Spring Boot services. Each service has its own PostgreSQL database, Docker image build target, and Helm release. Inventory publishes notification deliveries to RabbitMQ; the notification service consumes them. See the [service communication diagram](docs/service-communication.md).

## Services

| Service | Gradle project | Local HTTP port | Local PostgreSQL port | Kubernetes Service |
| --- | --- | ---: | ---: | --- |
| Auth | `cit-auth` | 8081 | 5433 | `auth` |
| Inventory API | `cit-inventory` | 8082 | 5434 | `inventory-api` |
| Notification service | `cit-notification` | 8083 | 5435 | `notification-service` |
| RabbitMQ | — | 5672 (AMQP), 15672 (management) | — | — |

Each application exposes Spring Boot Actuator health checks at `/actuator/health`. Its database connection can be overridden with `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD`.

## Run one service with Docker Compose

Auth requires an RSA signing key pair. Generate local development keys before starting any profile:

```shell
mkdir -p secrets/auth
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out secrets/auth/private-key.pem
openssl pkey -in secrets/auth/private-key.pem -pubout -out secrets/auth/public-key.pem
chmod 600 secrets/auth/private-key.pem
```

These keys are ignored by Git and are for local development only.


Check health at `http://localhost:8081/actuator/health`, `http://localhost:8082/actuator/health`, or `http://localhost:8083/actuator/health`. RabbitMQ management is available at `http://localhost:15672` with the configured broker credentials. Stop the selected profile with `docker compose --profile auth down` (replace `auth` with the profile you started).

To run an app directly with Gradle, first start only its database, then run its project. For example:

```shell
docker compose --profile auth up -d auth-db
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5433/auth \
SPRING_DATASOURCE_USERNAME=auth_user \
SPRING_DATASOURCE_PASSWORD=auth_password \
./gradlew :cit-auth:bootRun
```

Use the matching database service and Gradle project for the other two applications. Run all service tests with `./gradlew test`.

## Build a Docker image

The root `Dockerfile` accepts a Gradle project name as its `SERVICE` build argument:

```shell
docker build --build-arg SERVICE=cit-auth -t inventory-auth:local .
docker build --build-arg SERVICE=cit-inventory -t inventory-api:local .
docker build --build-arg SERVICE=cit-notification -t notification-service:local .
```

## Deploy with Helm

The reusable chart in `deploy/helm/microservice` follows the configuration pattern in [sanderv/one-chart](https://github.com/sanderv/one-chart): each release's values provide `springConfig`, which the Deployment supplies to Spring Boot through `SPRING_APPLICATION_JSON`. Each release also creates its own PostgreSQL StatefulSet, Service, Secret, and persistent volume claim.

Build and publish (or otherwise make available to the Kubernetes nodes) the corresponding image first, then install only the desired service:

```shell
helm upgrade --install auth deploy/helm/microservice -f deploy/helm/values/auth.yaml
helm upgrade --install inventory-api deploy/helm/microservice -f deploy/helm/values/inventory-api.yaml
helm upgrade --install notification-service deploy/helm/microservice -f deploy/helm/values/notification-service.yaml
```

The values use local image names and development-only database passwords. For a real cluster, set `image.repository` and `image.tag` to pushed images, and provide database credentials through an appropriate secret-management mechanism. Set a cluster-supported `postgresql.persistence.storageClass` if the default storage class is not suitable.

The services use Kubernetes Service DNS names `auth`, `inventory-api`, and `notification-service` on port 80. The equivalent Compose services share a network when started under the same Compose project; their internal HTTP port is 8080. RabbitMQ is configured for Docker Compose and must be provided separately for Helm deployments.
