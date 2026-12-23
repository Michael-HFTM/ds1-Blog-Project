# Blog Project DS1 


![Quarkus](https://img.shields.io/badge/quarkus-%234794EB.svg?style=for-the-badge&logo=quarkus&logoColor=white)
![Java](https://img.shields.io/badge/java-%23ED8B00.svg?style=for-the-badge&logo=openjdk&logoColor=white)
![Maven](https://img.shields.io/badge/apachemaven-C71A36.svg?style=for-the-badge&logo=apachemaven&logoColor=white)
![Docker](https://img.shields.io/badge/docker-%230db7ed.svg?style=for-the-badge&logo=docker&logoColor=white)

This is a project for the class 'Distributed Systems 1' at HFTM Grenchen.

---

The currently implemented features are:
- MySQL database in the container `blog-mysql`, data kept across restarts
  - Schema managed by versioned Flyway migrations in `src/main/resources/db/migration`
  - Dev mode and tests get an empty throwaway MySQL from Quarkus Dev Services on every start
- Docker-Compose for the local Keycloak setup
- Some blog entities with corresponding repositories, services and tests 
  - DataInitialization.java inserts some initial data into the database
- Basic CRUD operations for the blog entities
- REST API for the blog entities (see [REST API](docs/rest-api.md) and the [Swagger UI](http://localhost:8080/q/swagger-ui))
  - Full-text search with Hibernate Search and Elasticsearch (see [Full-text search](#full-text-search)):
    relevance ranking, typo tolerance, German word forms and umlauts, title boost, author filter
  - Paging with meta data on the list endpoint
  - Search hits with highlights (the matching passages, comments included), blog detail with all comments
  - Bean Validation and a uniform JSON error format
  - Own request/response DTOs instead of the entity (see [DTOs and mapping](docs/rest-api.md#dtos-and-mapping))
  - CORS enabled for browser clients
- Automated tests: service tests plus an HTTP level test of the API with REST Assured
  - Black box integration tests with `@QuarkusIntegrationTest` against the container image
- Container image published on GitHub Packages: `ghcr.io/michael-hftm/blog-backend:latest` (public)
- Health checks for container probes (`/q/health/live`, `/q/health/ready` incl. database connection and search index) via SmallRye Health
- Consistent logging with `io.quarkus.logging.Log` (system state, business events, errors)
- Own configuration properties (`blog.paging.max-size`, `blog.seed-data.enabled`, `blog.search.reindex-on-start`) and secrets in a git-ignored `.env`
- Web UI `blog-ui/` with Spring Boot, Thymeleaf and htmx on port 8090 (see [Web UI](#web-ui)):
  live search with highlights, blog detail with comments, login over Keycloak, create, edit and
  delete with the user's token relayed to the backend


---
# Getting started

The backend needs three surrounding systems:

| System | How it runs | Configuration |
|--------|-------------|---------------|
| **Keycloak** (OIDC, users and roles) | Container `keycloak` from `docker-compose.yml`, imports the realm `src/blog-realm.json` on start | `quarkus.oidc.auth-server-url=http://keycloak:8180/realms/blog`, admin password from `.env` |
| **Database** | MySQL container `blog-mysql` from `docker-compose.yml` for the backend container, data kept in a volume. Schema from the Flyway migrations, applied on start. Dev mode and tests get an empty throwaway MySQL from Quarkus Dev Services. Sample data from `DataInitialization` whenever the database is empty | `quarkus.datasource.*` in `application.properties`, password from `.env`, `blog.seed-data.enabled` |
| **Search index** (Elasticsearch) | Container `blog-elasticsearch` from `docker-compose.yml`, single node, no volume. The index is a copy of the database and is rebuilt from MySQL on every start. Dev mode and tests get a throwaway Elasticsearch from Quarkus Dev Services | `quarkus.hibernate-search-orm.*` and `quarkus.elasticsearch.devservices.image-name` in `application.properties`, `blog.search.reindex-on-start` |

## 1. One-time preparation

Run everything from the root folder.

1. **Hosts entry.** Keycloak announces itself as `http://keycloak:8180`, the host has to resolve that
   name. Add this line to `C:\Windows\System32\drivers\etc\hosts` (Windows, as administrator) or `/etc/hosts`:

   ```text
   127.0.0.1 keycloak
   ```

2. **Secrets.** Copy the template, the `.env` is ignored by Git. `docker compose` and `./mvnw quarkus:dev`
   both read it. The values match the local realm, use your own in production:

   ```shell script
   cp .env.example .env
   ```

   | Variable | Used by |
   |----------|---------|
   | `QUARKUS_OIDC_CREDENTIALS_SECRET` | Backend, secret of the Keycloak client `backend-service` |
   | `KEYCLOAK_ADMIN_PASSWORD` | Keycloak, password of the Admin Console user `admin` |
   | `MYSQL_ROOT_PASSWORD` | MySQL, password of `root` |
   | `QUARKUS_DATASOURCE_PASSWORD` | MySQL and backend, password of the database user `dbuser` |
   | `BLOG_UI_CLIENT_SECRET` | Web UI, secret of the Keycloak client `blog-ui` |

## 2a. Run the image (production mode)

The image is public on GitHub Packages, building it yourself is **not** needed.
`docker compose` pulls it automatically:

```shell script
docker compose up -d         # pulls the image, starts Keycloak, MySQL, Elasticsearch, the backend and the web UI in the network blog-nw
```

Only after changing the code, build the image locally first (overrides the pulled one):

```shell script
./mvnw package -DskipTests   # builds the JAR and the image ghcr.io/michael-hftm/blog-backend:latest
docker compose up -d
```

The backend waits for the Keycloak, MySQL and Elasticsearch healthchecks and reaches them inside the
network as `keycloak:8180`, `blog-mysql:3306` and `blog-elasticsearch:9200`.
Without `.env`, `docker compose` refuses to start. Details in [Deployment](docs/deployment.md).

## 2b. Run in dev mode (development)

Start only Keycloak, the backend container would block port 8080. The dev mode starts its own
empty MySQL and Elasticsearch via Dev Services (Docker has to be running), the data of `blog-mysql`
stays untouched:

```shell script
docker compose up -d keycloak
./mvnw quarkus:dev
```

Check the stored data of the backend container in the MySQL console (the password comes from the container's environment):

```shell script
docker exec -it blog-mysql sh -c 'mysql -u dbuser -p"$MYSQL_PASSWORD" blogdb -e "SELECT * FROM Blog;"'
```

Either way the API runs on <http://localhost:8080>, the Swagger UI on <http://localhost:8080/q/swagger-ui>.

## 3. Example calls with HTTPie

The realm contains two test users:

| User / password | Role | May |
|-----------------|------|-----|
| `alice` / `alice` | `admin` | create, edit and delete every blog |
| `bob` / `bob` | `author` | create blogs and edit his own, not delete |

**Request a token** via the password grant as client `backend-service` and keep the `access_token`.
A token is valid for a few minutes, request a new one when calls return 401.

```shell script
# bash
BOB=$(http --form --auth backend-service:secret! POST http://keycloak:8180/realms/blog/protocol/openid-connect/token username=bob password=bob grant_type=password | python -c "import sys, json; print(json.load(sys.stdin)['access_token'])")
ALICE=$(http --form --auth backend-service:secret! POST http://keycloak:8180/realms/blog/protocol/openid-connect/token username=alice password=alice grant_type=password | python -c "import sys, json; print(json.load(sys.stdin)['access_token'])")
```

```powershell
# PowerShell
$BOB = (http --form --auth 'backend-service:secret!' POST http://keycloak:8180/realms/blog/protocol/openid-connect/token username=bob password=bob grant_type=password | ConvertFrom-Json).access_token
$ALICE = (http --form --auth 'backend-service:secret!' POST http://keycloak:8180/realms/blog/protocol/openid-connect/token username=alice password=alice grant_type=password | ConvertFrom-Json).access_token
```

**Call the API** with the token as Bearer header (`-A bearer -a <token>`). Each call shows the
expected status, replace `<id>` with the `id` from the `POST` response (the calls work the
same in bash and PowerShell):

```shell script
# reading is public: 200
http :8080/blogs searchString==Jedi page==0 size==10

# full-text search: typo tolerated ("Mastr"), hits ranked by relevance, only blogs of bob
http :8080/blogs searchString=="Jedi Mastr" author==bob

# writing without a token: 401
http POST :8080/blogs title=Hallo content=Welt

# author creates a blog and becomes its owner: 201
http -A bearer -a "$BOB" POST :8080/blogs title=Hallo content=Welt

# author edits their own blog: 200
http -A bearer -a "$BOB" PATCH :8080/blogs/<id> content='Neuer Inhalt'

# author edits a blog of someone else (blog 2 belongs to alice): 403
http -A bearer -a "$BOB" PATCH :8080/blogs/2 content=Gekapert

# author must not delete, not even their own blog: 403
http -A bearer -a "$BOB" DELETE :8080/blogs/<id>

# admin deletes any blog: 204
http -A bearer -a "$ALICE" DELETE :8080/blogs/<id>
```

How to inspect a token and the roles it carries is described in [Keycloak](docs/keycloak.md#testing-access-tokens).

---
# Web UI

`blog-ui/` is a separate Spring Boot service (Thymeleaf, htmx, Pico CSS) with its own `pom.xml` and
Maven wrapper. It keeps no data and only uses the REST API: reading without login, writing after a
login over Keycloak, with the user's access token relayed to the backend (token relay).

```text
Browser ──HTML / htmx──> blog-ui (:8090) ──REST + Bearer token──> blog-backend (:8080)
   └──── OIDC login ────> keycloak (:8180, client blog-ui)
```

```shell script
# with docker compose: builds the image ghcr.io/michael-hftm/blog-ui:latest on first start
docker compose up -d
docker compose up -d --build blog-ui     # after a change of the UI

# dev mode, next to the backend in dev mode (2b)
cd blog-ui
./mvnw spring-boot:run                   # http://localhost:8090
./mvnw test
```

Log in with the users above, `alice` / `alice` (admin: also delete) or `bob` / `bob` (author: create
and edit own blogs). The secret `BLOG_UI_CLIENT_SECRET` comes from the `.env`.

> **Existing Keycloak volume:** `--import-realm` only imports the realm into an empty
> `keycloak_data` volume. If your Keycloak was started before the client `blog-ui` existed, the
> login fails with *Client not found*. Add the client with `kcadm.sh` or re-import the realm, see
> [Keycloak](docs/keycloak.md#client-blog-ui-in-an-existing-setup).

Details on pages, htmx patterns, roles, token relay and security: [Web UI](docs/ui.md).

---
# Full-text search

`GET /blogs?searchString=...` used to be a SQL `LIKE '%term%'` on title and content: no ranking,
no typo tolerance, no word forms. It is now answered by **Elasticsearch** through
**Hibernate Search**, which keeps a search index next to the MySQL database. MySQL stays the
source of truth, the index is only a copy that is optimized for searching.

```mermaid
flowchart LR
    client([Client]) -- "GET /blogs?searchString=" --> backend[blog-backend]
    backend -- "1. query (ids + score)" --> es[(blog-elasticsearch)]
    backend -- "2. load entities by id" --> db[(blog-mysql)]
    backend -- "on commit: write changed blogs" --> es
```

## Setup

Nothing has to be installed besides Docker:

| Mode | Elasticsearch | Address |
|------|---------------|---------|
| `docker compose up -d` | Container `blog-elasticsearch` (`elasticsearch:9.4.10`, single node, security off, 512 MB heap) | `blog-elasticsearch:9200` in `blog-nw`, `localhost:9200` from the host |
| `./mvnw quarkus:dev`, `./mvnw test`, `./mvnw verify -DskipITs=false` | Started by Quarkus Dev Services, same image | Injected automatically |

The image is pinned in `quarkus.elasticsearch.devservices.image-name` and in `docker-compose.yml`, so
all modes run the same version. The container has no volume on purpose: the backend recreates the
index on every start (`quarkus.hibernate-search-orm.schema-management.strategy=drop-and-create`) and
fills it from MySQL, so a mapping or analyzer change can never break the start.

Useful calls against the index while the compose stack runs:

```shell script
curl localhost:9200/blog-read/_count                    # number of indexed blogs
curl localhost:9200/blog-read/_mapping?pretty           # fields and analyzers
curl localhost:9200/_cat/indices?v                      # index blog-000001 with aliases blog-read/blog-write
```

`/q/health/ready` contains `Elasticsearch search index health check` with the number of indexed
blogs; it reports `DOWN` (HTTP 503) as soon as Elasticsearch is not reachable.

## How it works

**Mapping.** Annotations on the entities decide what ends up in the index (`Blog.java`, `Comment.java`):

| Field | Annotation | Purpose |
|-------|------------|---------|
| `Blog` | `@Indexed` | Every blog becomes one document in the index `blog` |
| `title`, `content` | `@FullTextField(analyzer = "german")` | Searched word by word |
| `comments.message` | `@IndexedEmbedded` on `Blog.comments`, `@FullTextField` on `Comment.message` | Comment texts are copied into the blog document, a blog is found by its comments |
| `author` | `@KeywordField(normalizer = "lowercase")` | Exact filter, case-insensitive |
| `id` | `@GenericField(sortable = YES)` | Sort order without search term and tie-breaker |

`Blog.comments` is the inverse side of `Comment.blog` (`mappedBy`, no extra column). Hibernate Search
needs it to embed the comments and to know which blog to reindex when a comment is added.

**German analyzer.** `GermanAnalysisConfigurer` defines how text is split into searchable terms.
The same chain runs when a blog is indexed and when a search term is analyzed, so both sides meet:

| Step | Effect | Example |
|------|--------|---------|
| `standard` tokenizer | Splits into words | `Die Häuser der Jedi-Meister` → `Die`, `Häuser`, `der`, `Jedi`, `Meister` |
| `lowercase` | Case does not matter | `Häuser` → `häuser` |
| `german_stop` (`_german_`) | Drops stop words | `die`, `der` are removed |
| `german_normalization` | Folds umlauts and their spelling with `e` | `häuser`, `haeuser` → `hauser` |
| `light_german` stemmer | Removes inflection endings | `hauser` → `haus`, `meister` → `meist` |

That is why `Haus`, `Häuser`, `Häusern`, `Haeuser` and `HAUS` all find "Die Häuser der Altstadt".

**Keeping the index in sync.**

- *Automatic indexing:* Hibernate Search listens to Hibernate ORM. When a transaction that created,
  changed or deleted a blog (or added a comment) commits, the affected blog documents are rewritten
  in Elasticsearch. Nothing in the services has to call the index explicitly.
- *Mass indexing on start:* `SearchIndexInitializer` runs after `DataInitialization` and calls
  `searchMapping.scope(Blog.class).massIndexer().startAndWait()`. It reads all blogs including their
  comments from MySQL and writes them into the freshly created index. This brings data into the index
  that was stored before, e.g. in the `blog-data` volume. Can be turned off with
  `blog.search.reindex-on-start=false`.
- *Pitfalls:* Bulk HQL statements bypass Hibernate Search. `deleteBlog` still deletes comments in bulk,
  which is safe because comments only live inside the blog document and the blog itself is removed via
  the entity manager. New comments go through `Blog.addComment`, which maintains both sides of the
  association, otherwise the blog would be reindexed without the new comment.
- *Near real time:* Elasticsearch makes new documents searchable after a refresh (about 1 s). In
  production the write waits until the change is stored, not until it is searchable. The tests use
  `indexing.plan.synchronization.strategy=sync`, so a blog is searchable right after the commit.

**The query.** `BlogRepository.search` builds the query, `BlogService.getBlogs` adds the paging
(simplified, the real code leaves out the clauses for an empty search term or author, and selects
the highlights next to the entity):

```java
searchSession.search(Blog.class)
        .where(predicate -> predicate.bool().with(clauses -> {
            clauses.must(predicate.match()
                    .field("title").boost(3f)          // a title hit counts three times
                    .field("content")
                    .field("comments.message")
                    .matching(searchString)
                    .fuzzy(1));                        // one typo per word
            clauses.filter(predicate.match().field("author").matching(author));
        }))
        .sort(sort -> sort.score().then().field("id")) // relevance, ties by id
        .highlighter(highlighter -> highlighter.unified()
                .tag("<em>", "</em>")
                .encoder(HighlighterEncoder.HTML))     // escape the text, then mark
        .fetch(page * size, size);
```

- **Relevance:** Elasticsearch scores every hit with BM25: rare words count more than frequent
  ones, a hit in a short field more than in a long one. Without search term, `matchAll` lists every
  blog by `id`.
- **Typos:** `fuzzy(1)` accepts one inserted, missing, replaced or swapped letter per word
  (`Mastr` → `Master`, `Raumstatoin` → `Raumstation`). Two would also match unrelated short words
  (`Jedi` ↔ `Jade`, `Haus` ↔ `Hand`). Even one edit can do that for very short words (`Haus` ↔
  `Maus`), Lucene weights a fuzzy variant lower than the exact word, so exact hits usually rank
  first.
- **Author filter:** `filter` instead of `must`, so it narrows the hits down without changing
  their score.
- **Paging:** `fetch(offset, limit)` returns the hits of one page and the total hit count of all
  pages. Elasticsearch only pages through the first 10 000 hits (`index.max_result_window`), a page
  beyond that returns `400` as long as there are hits there.
- **Highlights:** Elasticsearch also returns the passages that matched per field, so every hit
  shows why it was found, also when the match is in a comment (`"highlights": {"comments":
  ["<em>Skill</em> issue."]}`). The HTML encoder escapes the text before the `<em>` tags are added,
  markup a user typed into a comment cannot reach a client as markup. Details in
  [REST API](docs/rest-api.md#highlights).
- **Loading:** Elasticsearch returns ids, scores and highlights, Hibernate Search then loads the
  entities from MySQL, so the response always shows the current database state.

## Lucene vs. Elasticsearch

[Lucene](https://lucene.apache.org/) is the search library that does the actual work: it builds the
inverted index (word → documents), runs the analyzers and computes the scores. Elasticsearch is a
server built **around** Lucene: every shard of an Elasticsearch index is a Lucene index.
Hibernate Search can use both as backend with the same mapping annotations.

| | Lucene (embedded) | Elasticsearch |
|--|--|--|
| What it is | Java library, runs inside the application | Separate server, REST/JSON API on port 9200 |
| Where the index lives | Files in the local file system of the application | In the Elasticsearch cluster, split into shards with replicas |
| Several backend instances | Every instance has its own index, they drift apart | All instances share one index |
| Scaling and availability | Bound to one JVM | Cluster with several nodes, replicas take over when a node fails |
| Operation | Nothing extra to run, but the index has to be persisted with the app | One more system to run, monitor and secure (memory, version, TLS) |
| Visibility of changes | As soon as the application refreshes its own index reader, no network involved | Near real time, after the next refresh (about 1 s) |
| Analyzers and queries | Configured in Java | Defined in the index settings, queries as JSON (Query DSL) |
| Tooling | – | Direct REST access, Kibana, `_analyze`, `_explain`, `_cat` APIs |

For this project Elasticsearch is the better fit: the backend runs as a stateless container that
should scale to several instances (Azure Container Apps), and an embedded Lucene index would be lost
with every new container and would differ between instances. Elasticsearch makes the index a
surrounding system of its own, like MySQL and Keycloak. The price is one more container to operate
and the near-real-time delay. For a single-instance desktop or test setup, embedded Lucene would be
simpler.

---
# Documentation

| Topic | Content |
|-------|---------|
| [REST API](docs/rest-api.md) | Endpoints, DTOs, search parameters, paging, validation, error format, CORS |
| [Web UI](docs/ui.md) | Spring Boot UI: pages, htmx patterns, login and token relay, roles, security, tests |
| [Security](docs/security.md) | OWASP API Top 10 assessment and authorization concept (roles, access rules) |
| [Keycloak](docs/keycloak.md) | Setup, realm contents, realm export, access tokens and example API calls |
| [Testing](docs/testing.md) | Service, search and REST Assured tests |
| [Deployment](docs/deployment.md) | MySQL database and production build with Docker |
| [Quarkus](docs/quarkus.md) | Generic Quarkus commands (dev mode, packaging, native build) |
