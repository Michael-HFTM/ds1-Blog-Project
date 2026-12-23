package ch.diamondh3art.blogui.control;

import ch.diamondh3art.blogui.BlogUiProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.restclient.test.autoconfigure.RestClientTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * The client against a mocked backend: which request goes out and how the JSON of the backend,
 * errors included, is mapped.
 */
@RestClientTest(components = BlogApiClient.class, properties = "blog.backend-url=" + BlogApiClientTest.BACKEND)
@EnableConfigurationProperties(BlogUiProperties.class)
class BlogApiClientTest {

    static final String BACKEND = "http://backend.test";

    @Autowired
    BlogApiClient blogApiClient;

    @Autowired
    MockRestServiceServer backend;

    @Test
    void searchSendsEncodedParametersAndMapsHitsWithHighlights() {
        // Arrange: "&" and "+" must not break the query string
        backend.expect(requestTo(BACKEND + "/blogs?searchString=c%2B%2B%20%26%20jedi&author=bob&page=2&size=5"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(queryParam("searchString", "c%2B%2B%20%26%20jedi"))
                .andRespond(withSuccess("""
                        {
                          "data": [ {
                            "id": 2, "title": "Jedi", "content": "Inhalt", "author": "bob",
                            "highlights": { "comments": ["<em>Skill</em> issue."] },
                            "addedLater": "unknown fields are ignored"
                          } ],
                          "meta": { "totalCount": 11, "pageCount": 3, "page": 2, "size": 5, "count": 1 }
                        }
                        """, MediaType.APPLICATION_JSON));

        // Act
        BlogPage blogPage = blogApiClient.search(" c++ & jedi ", "bob", 2, 5);

        // Assert
        backend.verify();
        BlogHit hit = blogPage.data().getFirst();
        assertThat(hit.author()).isEqualTo("bob");
        assertThat(hit.highlightsOf("comments")).containsExactly("<em>Skill</em> issue.");
        assertThat(hit.highlightsOf("title")).isEmpty();
        assertThat(blogPage.meta().totalCount()).isEqualTo(11);
        assertThat(blogPage.meta().hasPrevious()).isTrue();
        assertThat(blogPage.meta().hasNext()).isFalse();
    }

    @Test
    void searchWithoutTermLeavesOutBlankParametersAndHasNoHighlights() {
        backend.expect(requestTo(BACKEND + "/blogs?page=0&size=10"))
                .andRespond(withSuccess("""
                        { "data": [ { "id": 1, "title": "T", "content": "C" } ],
                          "meta": { "totalCount": 1, "pageCount": 1, "page": 0, "size": 10, "count": 1 } }
                        """, MediaType.APPLICATION_JSON));

        BlogPage blogPage = blogApiClient.search("  ", "", 0, 10);

        backend.verify();
        assertThat(blogPage.data().getFirst().hasHighlights()).isFalse();
        assertThat(blogPage.data().getFirst().author()).isNull();
    }

    @Test
    void getMapsDetailWithComments() {
        backend.expect(requestTo(BACKEND + "/blogs/7"))
                .andRespond(withSuccess("""
                        { "id": 7, "title": "T", "content": "C", "author": "alice",
                          "comments": [ { "id": 1, "message": "Erster", "author": "Bob" },
                                        { "id": 2, "message": "Anonym" } ] }
                        """, MediaType.APPLICATION_JSON));

        BlogDetail blogDetail = blogApiClient.get(7);

        assertThat(blogDetail.author()).isEqualTo("alice");
        assertThat(blogDetail.comments()).extracting(BlogDetail.Comment::author)
                .containsExactly("Bob", null);
    }

    @Test
    void notFoundBecomesBlogNotFoundException() {
        backend.expect(requestTo(BACKEND + "/blogs/99"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                { "status": 404, "error": "Not Found", "message": "Blog 99 nicht gefunden" }
                                """));

        assertThatThrownBy(() -> blogApiClient.get(99))
                .isInstanceOf(BlogNotFoundException.class)
                .hasMessage("Blog 99 nicht gefunden");
    }

    @Test
    void validationErrorCarriesTheViolations() {
        backend.expect(requestTo(BACKEND + "/blogs"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        { "title": "", "content": "Inhalt" }
                        """))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                { "status": 400, "error": "Bad Request", "message": "Validation failed",
                                  "violations": [ { "field": "title", "message": "Titel darf nicht leer sein." } ] }
                                """));

        assertThatThrownBy(() -> blogApiClient.create("", "Inhalt"))
                .isInstanceOfSatisfying(BackendException.class, backendException -> {
                    assertThat(backendException.getStatus().value()).isEqualTo(400);
                    assertThat(backendException.isValidationError()).isTrue();
                    assertThat(backendException.getViolations())
                            .containsExactly(new ApiError.Violation("title", "Titel darf nicht leer sein."));
                });
    }

    @Test
    void forbiddenKeepsTheMessageOfTheBackend() {
        backend.expect(requestTo(BACKEND + "/blogs/3"))
                .andExpect(method(HttpMethod.PATCH))
                .andExpect(header("Content-Type", MediaType.APPLICATION_JSON_VALUE))
                .andRespond(withStatus(HttpStatus.FORBIDDEN).contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                { "status": 403, "error": "Forbidden", "message": "Du darfst nur deine eigenen Blogs bearbeiten" }
                                """));

        assertThatThrownBy(() -> blogApiClient.update(3, "Titel", "Inhalt"))
                .isInstanceOfSatisfying(BackendException.class, backendException -> {
                    assertThat(backendException.getStatus().value()).isEqualTo(403);
                    assertThat(backendException.getMessage()).isEqualTo("Du darfst nur deine eigenen Blogs bearbeiten");
                    assertThat(backendException.getViolations()).isEmpty();
                });
    }

    @Test
    void errorWithoutErrorResponseGetsAGenericMessage() {
        backend.expect(requestTo(BACKEND + "/blogs/3"))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withStatus(HttpStatus.BAD_GATEWAY).contentType(MediaType.TEXT_HTML)
                        .body("<html>proxy error</html>"));

        assertThatThrownBy(() -> blogApiClient.delete(3))
                .isInstanceOf(BackendException.class)
                .hasMessage("Backend antwortete mit 502");
    }

    @Test
    void createAndDeleteSucceed() {
        backend.expect(requestTo(BACKEND + "/blogs"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                { "id": 12, "title": "Neu", "content": "Inhalt", "author": "bob" }
                                """));
        backend.expect(requestTo(BACKEND + "/blogs/12"))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withStatus(HttpStatus.NO_CONTENT));

        Blog created = blogApiClient.create("Neu", "Inhalt");
        blogApiClient.delete(created.id());

        backend.verify();
        assertThat(created).isEqualTo(new Blog(12L, "Neu", "Inhalt", "bob"));
    }
}
