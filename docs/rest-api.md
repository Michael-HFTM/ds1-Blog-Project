# REST API

All endpoints live under `/blogs`, consume and produce `application/json`, and are implemented in `BlogResource`.<br>
Every method returns a Jakarta REST `Response`, so status codes and headers are set explicitly.<br>
An interactive version of this overview is available in the [Swagger UI](http://localhost:8080/q/swagger-ui).

| Method   | Path          | Success            | Description                                              |
|----------|---------------|--------------------|----------------------------------------------------------|
| `GET`    | `/blogs`      | `200`              | List blogs, paged, optionally as full-text search and filtered by author |
| `GET`    | `/blogs/{id}` | `200`              | A single blog with its comments                           |
| `POST`   | `/blogs`      | `201` + `Location` | Create a blog                                        |
| `PATCH`  | `/blogs/{id}` | `200`              | Partial update; only the fields present in the body change |
| `DELETE` | `/blogs/{id}` | `204`              | Delete a blog and its comments                           |

## DTOs and mapping

The REST layer never hands out the JPA entity. Each endpoint has its own record in
`ch.diamondh3art.blog.boundry.dto`, so the persistence model can change without breaking clients
and no field leaks into the API by accident:

| DTO             | Used by                     | Fields                      |
|-----------------|-----------------------------|-----------------------------|
| `NewBlogDto`    | Request body of `POST`      | `title`, `content` (both required) |
| `UpdateBlogDto` | Request body of `PATCH`     | `title`, `content` (both optional) |
| `BlogDto`       | Response of `POST` and `PATCH` | `id`, `title`, `content`, `author` |
| `BlogHitDto`    | Element of the list `GET /blogs` | `id`, `title`, `content`, `author`, `highlights` (only with search term) |
| `BlogDetailDto` | Response of `GET /blogs/{id}` | `id`, `title`, `content`, `author`, `comments` |
| `CommentDto`    | Element of `BlogDetailDto.comments` | `id`, `message`, `author` (name of the user) |

What is released: `BlogDto` exposes `id`, `title`, `content` and `author`. `author` is the Keycloak
username of the creator (e.g. `bob`), `null` for a blog without owner. It is released on purpose: a
client such as the [web UI](ui.md) shows who wrote a blog and offers "edit" only on the user's own
blogs (the backend still decides, see [Authorization concept](security.md#authorization-concept)).
The same name already works as the `author` filter, see below. The search also finds blogs through their comments, so
a search hit (`BlogHitDto`) shows the matching passages as `highlights`, a comment included, see
[Highlights](#highlights). The complete comments, oldest first, are only part of the detail view
`BlogDetailDto`, so a page of hits does not drag all of them along. Of the commenting user only the
name is released, the email address stays internal. Comments cannot be created over the API yet,
there is no endpoint for them.

The request DTOs drop `id` and `author` on purpose, both are set by the server, so a client cannot
set or overwrite them.

The mapping is written by hand, one static factory per direction, no mapping framework:

- `NewBlogDto.toBlog()` and `UpdateBlogDto.toBlogPatch()` turn a request body into a `Blog` that is
  passed on to `BlogService`. The patch carrier is an unmanaged `Blog` whose null fields mean
  "not sent, keep the stored value", the merge itself happens in `BlogService.updateBlog`.
- `BlogDto.from(Blog)` maps a stored blog to the response of `POST` and `PATCH`.
- `BlogHitDto.from(List<BlogHit>)` maps the search hits of the list, so `GET /blogs` re-wraps the
  `PagedResponse` with mapped items and the unchanged `meta`. A `BlogHit` is the blog plus its
  highlights, both come out of one search query.
- `BlogDetailDto.from(Blog)` expects the comments to be loaded: `BlogService.getBlogWithComments`
  reads the blog, its comments and their users with one `join fetch` query instead of one extra
  query per comment.

Validation stays on the entity (`@NotBlank`): `POST` validates the mapped `Blog`, `PATCH` validates
the merged one, so both paths share one set of rules.

## Listing, searching and paging

`GET /blogs` accepts four optional query parameters:

| Parameter      | Default | Meaning                                                              |
|----------------|---------|----------------------------------------------------------------------|
| `searchString` | –       | Full-text search in title, content and comments, ranked by relevance (see below) |
| `author`       | –       | Only blogs of this username, case-insensitive                         |
| `page`         | `0`     | Zero-based page index                                                 |
| `size`         | `20`    | Records per page, between 1 and 100                                   |

The search runs in Elasticsearch, see [Full-text search](../README.md#full-text-search) for setup
and internals. What a client notices:

- Several words are combined with **or**, a blog matching more of them ranks higher.
- A hit in the **title** weighs three times as much as one in the content or a comment.
- **German word forms and umlauts** match each other: `Haus`, `Häuser`, `Haeuser` find the same blog.
  Stop words like `der`, `und` are ignored.
- **One typo per word** is tolerated: `Jedi Mastr` finds `Jedi Master`.
- A blank `searchString` counts as missing.

The records are wrapped in a `data` property so that the response can carry meta data alongside
them, without it a client could not tell how many records exist in total:

```http
GET /blogs?searchString=jedi&author=bob&page=1&size=5
```
```json
{
  "data": [ { "id": 6, "title": "...", "content": "...", "author": "bob", "highlights": { "title": ["The <em>Jedi</em> Order"] } } ],
  "meta": { "totalCount": 42, "pageCount": 9, "page": 1, "size": 5, "count": 5 }
}
```

`totalCount` and `pageCount` refer to the *filtered* result, so they stay correct when
`searchString` or `author` is used.<br>
A page beyond the last one returns an empty `data` array rather than a 404. Only the first 10 000 hits
can be paged through (a limit of Elasticsearch), a deeper page that would still contain hits returns
`400`.<br>
With `searchString` the records are ordered by relevance, equally relevant ones by `id`, so paging
stays stable. Without it they are ordered by `id`.

### Highlights

With `searchString`, every hit shows **why** it matched. `highlights` maps each matching field to up
to three passages, the words the search matched are wrapped in `<em>`. Fields without a match are left
out, and without search term the whole property is missing:

```http
GET /blogs?searchString=skill
```
```json
{
  "data": [ {
    "id": 2, "title": "I was denied the title of Jedi Master.", "content": "They say im not ready. ...",
    "author": "alice",
    "highlights": { "comments": ["<em>Skill</em> issue."] }
  } ],
  "meta": { "totalCount": 1, "pageCount": 1, "page": 0, "size": 20, "count": 1 }
}
```

| Key        | Source                                  |
|------------|-----------------------------------------|
| `title`    | Title of the blog                       |
| `content`  | Content of the blog                     |
| `comments` | Texts of the comments, one passage per matching comment |

The marks follow the search, not the literal input: word forms and typos are marked as well, a
search for `Lichtschwert` marks `<em>Lichtschwerter</em>`. The passages are HTML-escaped before the
`<em>` tags are added, so markup that a user typed (`<b>`) arrives as text (`&lt;b&gt;`) and the
passages can be inserted into a web page as they are. A passage does not say which comment it came
from, the complete comments are in `GET /blogs/{id}`.

## Creating a blog

`POST /blogs` returns the created record and, per REST convention, its URI in the `Location`
header, the id is generated by the server, so the client cannot know it beforehand:

```http
HTTP/1.1 201 Created
Location: http://localhost:8080/blogs/7
```

## Deleting a blog

`DELETE /blogs/{id}` removes the blog and its comments. Only `admin` may call it, see
[Authorization concept](security.md#authorization-concept) below; this replaces the shared-secret mechanism
that used to guard this endpoint.

## Validation

`title` and `content` must not be blank (`@NotBlank` on the `Blog` entity).<br>
`POST` validates the request body via `@Valid`.<br>
`PATCH` validates the *merged* entity in `BlogService`, so a partial body like `{"content":"..."}` stays valid while a blank title is still rejected.<br>
An invalid update
is rolled back, the stored blog keeps its previous values.

## Error responses

Every error uses the same shape, so a client needs only one code path.<br>
The message is repeated in an `info` header. `violations` is only present for validation errors:

```json
{
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "violations": [ { "field": "title", "message": "Titel darf nicht leer sein." } ]
}
```

| Status | When                                                                      |
|--------|---------------------------------------------------------------------------|
| `400`  | Failed validation, missing request body, `page`/`size` out of range, malformed JSON |
| `401`  | Write endpoint called without a login                                      |
| `403`  | Logged in, but the required role is missing or the blog belongs to someone else |
| `404`  | No blog with the given id                                                  |
| `500`  | Unexpected server error (logged, no internal details in the body)          |

Errors are produced by `ResponseException`, which carries the whole response, and by three mappers:<br>
`ValidationExceptionMapper` for `@Valid` failures, `SecurityExceptionMappers` for failed role checks
and `RestExceptionMapper` as a safety net for everything raised outside our own code.<br>
One exception: an invalid or expired token is rejected by Quarkus before the REST layer, so that
`401` has an empty body, and it also hits the public `GET` endpoints.

## CORS

Browser clients are served from a different origin than the API, so CORS is enabled in
`application.properties`:

```properties
quarkus.http.cors.enabled=true
quarkus.http.cors.origins=*
```

Quarkus then answers the preflight `OPTIONS` request and adds the `Access-Control-Allow-Origin`
header to the responses. `*` is fine here because the API runs locally only and there are no
cookie-based sessions yet; a deployment would replace it with the concrete frontend origin, and
once OIDC tokens are sent as a `Bearer` header rather than a cookie, no
`access-control-allow-credentials` is needed either.
