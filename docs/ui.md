# Web UI (`blog-ui`)

A server-rendered web interface for the blog: **Spring Boot 4.2** with **Thymeleaf** and **htmx 2**,
styled with Pico CSS. It is its own service in the folder `blog-ui/` (own `pom.xml`, own Maven
wrapper, no multi-module build) and keeps no data: everything it shows and changes goes through the
REST API of the Quarkus backend.

```text
Browser ──HTML / htmx──> blog-ui (Spring Boot, :8090) ──REST + Bearer token──> blog-backend (Quarkus, :8080)
   │                          │
   └──── OIDC login ─────> keycloak (:8180, realm blog, client blog-ui)
```

| Page | URL | Login |
|------|-----|-------|
| Search and list, live search, author filter, paging | `/?searchString=&author=&page=` | no |
| Blog with comments | `/blogs/{id}` | no |
| New blog | `/blogs/new` | yes (`author`/`admin`, decided by the backend) |
| Edit blog | `/blogs/{id}/edit` | yes (owner or `admin`) |
| Delete blog | `POST /blogs/{id}/delete` | yes (`admin`) |
| Health for container probes | `/actuator/health`, `/actuator/health/readiness` | no |

## Running it

**Dev mode**, against the backend in dev mode (README, *2b*):

```shell script
docker compose up -d keycloak    # realm with the client blog-ui, see "Keycloak client" below
./mvnw quarkus:dev               # backend on :8080 (root folder)
cd blog-ui
./mvnw spring-boot:run           # UI on http://localhost:8090
# with templates and CSS reloaded on every request:
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

The UI reads `BLOG_UI_CLIENT_SECRET` from the `.env` in the root folder (`spring.config.import`
of `.env` and `../.env`), like the backend does. Without it, reading works but the login fails.

**Docker Compose**: the service `blog-ui` is built from `blog-ui/Dockerfile` (multi-stage: Maven
build, then `eclipse-temurin:25-jre` with Spring Boot's layered jar, non-root, readiness
healthcheck). `docker compose up -d` builds the image `ghcr.io/michael-hftm/blog-ui:latest` on first
start; after a change of the UI rebuild it:

```shell script
docker compose up -d --build blog-ui
```

Inside `blog-nw` the UI talks to `http://blog-backend:8080` and `http://keycloak:8180`.

**Tests** (no backend, Keycloak or Docker needed):

```shell script
cd blog-ui
./mvnw test
```

## Configuration

| Property | Environment variable | Default | Meaning |
|----------|----------------------|---------|---------|
| `server.port` | `SERVER_PORT` | `8090` | 8080 is the backend, 8081 the Quarkus test port, 8180 Keycloak |
| `blog.backend-url` | `BLOG_BACKEND_URL` | `http://localhost:8080` | Base URL of the REST API |
| `blog.page-size` | `BLOG_PAGESIZE` (relaxed binding drops the dash) | `10` | Hits per page |
| `blog.keycloak.issuer` | `BLOG_KEYCLOAK_ISSUER` | `http://keycloak:8180/realms/blog` | Realm, must be the issuer the backend trusts |
| `blog.keycloak.client-id` | – | `blog-ui` | Client in the realm |
| `blog.keycloak.client-secret` | `BLOG_UI_CLIENT_SECRET` | – | Secret of that client, from `.env` |

The browser and the container both have to reach Keycloak under the issuer name, which is why the
hosts entry `127.0.0.1 keycloak` from the README is needed for the UI as well.

## Structure

Package `ch.diamondh3art.blogui`, split like the backend (BCE):

| Package | Content |
|---------|---------|
| `boundary` | `BlogController` (search, detail), `BlogEditController` (forms), `BlogForm`, `SearchQuery` (links of pager and filter), `ErrorPageAdvice` |
| `control` | `BlogApiClient` (Spring `RestClient`), records mirroring the JSON of the API (`BlogPage`, `BlogHit`, `BlogDetail`, `Blog`, `ApiError`), `BackendException`, `BlogNotFoundException` |
| `security` | `SecurityConfig`, `KeycloakClientConfig` (OAuth2 client registration), `KeycloakOidcUserService` and `KeycloakRoles` (roles), `TokenRelayConfig`, `BlogPermissions` |

Templates: `layout.html` (shared frame with header, login state, flash messages), `blogs/list.html`
with the fragment `results`, `blogs/detail.html`, `blogs/form.html`, `error/404.html`,
`error/backend.html` and `error/error.html` (replaces the whitelabel page).

## htmx patterns

- **One URL, page or fragment.** `GET /` renders the full page; a request of htmx aimed at the hits
  (header `HX-Target: results`) only gets the fragment `blogs/list :: results`. The response
  carries `Vary: HX-Request, HX-Target`, so a cache keeps both apart. A history restore
  (`HX-History-Restore-Request`) and other htmx requests (e.g. a boosted form redirected to `/`)
  get the full page.
- **Live search.** The search form has
  `hx-get="/" hx-target="#results" hx-push-url="true"` and
  `hx-trigger="input changed delay:300ms from:#searchString, search from:#searchString, submit"`:
  one request after a typing pause, the URL in the address bar stays shareable.
- **Author filter in the fragment.** The hidden `author` field sits inside `#results` and belongs to
  the form through `form="search-form"`. Each swap sets or removes it, so the filter survives typing.
- **Links work without JavaScript.** Pager and author links have `href` and `hx-get` with the same
  URL. `SearchQuery` builds them with URI variables, so `c++ & jedi` is encoded completely.
- **Delete with confirmation.** The delete form has `hx-boost="true"` and `hx-confirm`; htmx sends
  it as AJAX, follows the redirect and swaps in the list with the flash message. Without JavaScript
  it is a plain POST form.

## Login, roles and token relay

- **Login** is the OIDC authorization code flow with PKCE (`oauth2Login`). The client registration
  is built in `KeycloakClientConfig` from the fixed Keycloak endpoints instead of `issuer-uri`:
  with `issuer-uri` Spring fetches the discovery document on startup, and neither the UI nor any
  test context could start without a running Keycloak. The logout endpoint goes into the
  registration's metadata for the OIDC logout.
- **Roles.** Keycloak writes `realm_access.roles` only into the access token. `KeycloakOidcUserService`
  loads the user like Spring's `OidcUserService`, decodes the access token (signature and issuer
  checked against the realm keys) and adds `ROLE_admin`, `ROLE_author`, `ROLE_reader`. The name of
  the user is `preferred_username`, the same name the backend stores as `author`.
- **Token relay.** `TokenRelayConfig` adds Spring Security's `OAuth2ClientHttpRequestInterceptor` to
  the `RestClient`: requests of a logged-in user carry `Authorization: Bearer <access token>`, an
  expired token is renewed with the refresh token. For anonymous visitors no registration is
  resolved, so the request goes out without token; reading is public in the API.
- **Logout** (`POST /logout`) ends the Spring session and, through
  `OidcClientInitiatedLogoutSuccessHandler`, the Keycloak session; Keycloak sends the browser back
  to `http://localhost:8090/`.

## Authorization: the backend decides

The UI repeats the backend's rules only to decide which buttons it shows (`BlogPermissions`):

| Button | Shown to |
|--------|----------|
| *Neuer Blog* | `author`, `admin` |
| *Bearbeiten* | `admin`, or `author` on their own blog |
| *Löschen* | `admin` |

Every write goes to the backend with the user's token, and the backend checks it again. A refusal
(403, 404) comes back as a flash message, e.g. *Keine Berechtigung: Du darfst nur deine eigenen Blogs
bearbeiten*. `SecurityConfig` only requires a login for the form pages and every non-GET request.

## Security notes

- **XSS.** Everything is rendered with `th:text` (escaped). The only exception are the
  **highlights**, inserted with `th:utext`: the backend HTML-escapes the passages itself and only adds
  `<em>` around matched words (see [Highlights](rest-api.md#highlights)). A comment in
  `blogs/list.html` points this out; `BlogControllerTest` checks that a title like `<script>` comes
  out escaped while the `<em>` of a highlight stays.
- **CSRF** protection stays on. Forms with `th:action` carry the token as hidden field; htmx requests
  send it as header via `hx-headers` on `<body>`, read from the meta tags `_csrf`/`_csrf_header`.
  The meta tags are only rendered for logged-in users, so readers get no session.
- **Tokens stay on the server.** The browser only holds the session cookie of the UI; access and
  refresh token live in the UI's `OAuth2AuthorizedClientService` (in memory, so a restart of the UI
  logs everybody out).
- **Errors.** An unreachable backend or a backend error shows a short message, no stack trace; the
  whitelabel page is replaced by `error/error.html`.

## Keycloak client

`src/blog-realm.json` contains the confidential client `blog-ui`:

| Setting | Value |
|---------|-------|
| Flow | standard flow (authorization code), PKCE `S256` required, no direct access grants |
| Redirect URI | `http://localhost:8090/login/oauth2/code/keycloak` |
| Post logout redirect URI | `http://localhost:8090/` |
| Secret | `blog-ui-secret!` (`BLOG_UI_CLIENT_SECRET` in `.env.example`) |

`--import-realm` only imports the realm while the `keycloak_data` volume is **empty**. An existing
setup therefore does not know the client yet, see [Keycloak](keycloak.md#client-blog-ui-in-an-existing-setup)
for the two ways to add it.

## Tests

| Test | Checks |
|------|--------|
| `BlogApiClientTest` (`@RestClientTest`, `MockRestServiceServer`) | Query parameters incl. encoding, mapping of the JSON, 404 → `BlogNotFoundException`, violations, error body that is no `ErrorResponse` |
| `TokenRelayTest` | Anonymous request without `Authorization`, logged-in user with `Bearer` token |
| `BlogControllerTest` (`@WebMvcTest`) | Page vs. fragment, history restore, boosted request, highlights unescaped, everything else escaped, pager links, empty result, unreachable backend |
| `BlogDetailTest` | Detail with comments in backend order, *Anonym*, 404 page, backend errors |
| `BlogEditControllerTest` | Create, edit, delete, PRG with flash messages, field errors from `@NotBlank` and from the backend, 403/404, visibility of the buttons per role |
| `SecurityTest` | Login link, user name and CSRF meta tags when logged in, redirect to the login, CSRF required, logout at Keycloak |
| `KeycloakRolesTest`, `SearchQueryTest` | Role mapping, links of pager and filter |
| `BlogUiApplicationTest` (`@SpringBootTest`) | The whole context starts without backend and Keycloak |
