# Deployment

## Database
The application uses MySQL (`quarkus-jdbc-mysql`) in the container `blog-mysql` from `docker-compose.yml`,
the data lives in the volume `blog-data`. The backend container reaches it via `blog-mysql:3306` in the
network `blog-nw`, the host via `localhost:3307`. The password of `dbuser` comes from
`QUARKUS_DATASOURCE_PASSWORD` in the `.env`.

The schema belongs to Flyway: the versioned scripts in `src/main/resources/db/migration`
(`V<version>__<description>.sql`) are applied on start (`quarkus.flyway.migrate-at-start`), Flyway records them
in the table `flyway_schema_history`. Hibernate does not touch the schema (`strategy=none`). A script that has
run once must never change, Flyway checks the checksum and aborts the start; schema changes go into a new
script with a higher version. In the container the data survives restarts of the backend and the database,
`DataInitialization` inserts the initial data only when the database is empty.

Dev mode and tests never touch it: Quarkus Dev Services starts an empty throwaway MySQL (`mysql:8.4`)
for them on every start, see [Testing](testing.md).

## Search index
Elasticsearch runs in the container `blog-elasticsearch` from `docker-compose.yml` (single node, security
off, reachable from the host on `localhost:9200`). The backend container reaches it via
`blog-elasticsearch:9200` (`%prod.quarkus.hibernate-search-orm.elasticsearch.hosts`) and waits for its
healthcheck. There is no volume: the index is recreated on every start of the backend and filled from
MySQL by `SearchIndexInitializer`, so losing the container loses nothing. Details in
[Full-text search](../README.md#full-text-search).

---
## Production build with Docker
In production mode the application runs as a container next to Keycloak, both in the Docker network `blog-nw`.
Quarkus runs with the `prod` profile there: no Dev Services and no hot reload.

1. **Build the JAR and the image.** The extension `quarkus-container-image-docker` together with
   `quarkus.container-image.build=true` builds the image `ghcr.io/michael-hftm/blog-backend:latest` during `package`
   with `src/main/docker/Dockerfile.jvm`:

   ```shell script
   ./mvnw package -DskipTests
   ```

   The first build downloads the base image and therefore takes a while without showing any progress.

2. **Provide the secrets.** `docker compose` reads the `.env` in the project folder (see
   [Getting started](../README.md#getting-started)) and hands `QUARKUS_OIDC_CREDENTIALS_SECRET` to the
   backend container. The image itself contains no secret. Without the variables `docker compose` refuses to start.

3. **Start Keycloak, MySQL and the backend:**

   ```shell script
   docker compose up -d
   ```

   `blog-backend` waits until the Keycloak and MySQL healthchecks succeed (`depends_on` with `service_healthy`).
   Inside the network the backend reaches Keycloak at `http://keycloak:8180`, the same URL as in
   `quarkus.oidc.auth-server-url`, so no extra configuration is needed.

The API runs on <http://localhost:8080>, the Swagger UI is included in production as well
(`quarkus.swagger-ui.always-include=true`). After a code change, run `./mvnw package -DskipTests` again and recreate
the container with `docker compose up -d blog-backend`.
