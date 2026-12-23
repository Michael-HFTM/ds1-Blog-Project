# Tests

The services are covered by plain `@QuarkusTest` classes, the REST layer by `BlogResourceTest`,
which drives the API over HTTP with **REST Assured** (`io.rest-assured:rest-assured`, test scope in
`pom.xml`). Those tests never touch a service or entity class, they send JSON and assert on status
codes, headers and the response body, which is exactly what a client sees:

```java
RestAssured
    .given()
        .body(requestBody)
        .contentType(MediaType.APPLICATION_JSON)
    .when()
        .post("/blogs")
    .then()
        .statusCode(Status.CREATED.getStatusCode())
        .extract().header("Location");
```

`@QuarkusTest` starts the application once and Quarkus points REST Assured at the test port (8081),
so no base URI has to be configured. Covered are the CRUD happy paths, validation errors, paging and
search meta data, the `Location` header and the role and ownership rules. `@TestSecurity`
(`quarkus-test-security`) sets the caller per test, so these tests need no token.

They run against an empty throwaway MySQL and Elasticsearch that Quarkus Dev Services starts via
Testcontainers, so only Docker has to be running:

```shell script
./mvnw test
```

## Search tests

The full-text search has two test classes of its own:

| Class | Covers |
|-------|--------|
| `BlogSearchTest` | Title hit ranks above content hit, one typo is tolerated but not two, German word forms and umlauts (parameterized: `Haus`, `Häuser`, `Häusern`, `Haeuser`, ...), stop words, author filter, stable and complete paging through equally relevant hits, highlights (only the matching field, word forms marked, HTML escaped, none without search term) |
| `SearchIndexSyncTest` | The index follows the database: a new comment makes its blog findable, a changed title replaces the old one, a deleted blog disappears together with its comments |

The database and the index are shared by all tests of a run. Every test therefore writes its blogs
under a random author of its own (or with a random marker word) and filters by it, so common words
like `Haus` only ever meet the blogs of the running test. The test profile sets
`indexing.plan.synchronization.strategy=sync`, so a blog is searchable as soon as the service
method returns, no waiting or retrying is needed. `BlogResourceTest` checks the ranking, the
`author` parameter, the typo tolerance and the highlights of a comment hit once more over HTTP.

## Black box tests against the packaged application

`PublicBlogResourceIT` extends `PublicBlogResourceTest` and is annotated with
`@QuarkusIntegrationTest`, so the same REST Assured tests run against the finished artifact instead
of the test profile. Since `quarkus.container-image.build=true` is set, Maven first builds the
Docker image and Quarkus starts it as a container in the `prod` profile. Dev Services start a separate
MySQL and Elasticsearch for it as well and hand their addresses and credentials to the container:

```shell script
./mvnw verify -DskipITs=false
```

Only the tests without a logged-in user are part of it. `@TestSecurity` and `@Inject` only work
inside `@QuarkusTest`, against the packaged application the protected endpoints would need a real
Keycloak token. Those cases stay in `BlogResourceTest`.
