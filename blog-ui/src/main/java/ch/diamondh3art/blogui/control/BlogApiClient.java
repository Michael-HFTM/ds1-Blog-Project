package ch.diamondh3art.blogui.control;

import ch.diamondh3art.blogui.BlogUiProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Talks to the REST API of the backend. Reading works without login; for writing the access token
 * of the logged-in user is attached by an interceptor of the security configuration (token relay),
 * so this class knows nothing about tokens. Whether a user may write is decided by the backend.
 * <p>
 * Every error status becomes a {@link BackendException} (404 a {@link BlogNotFoundException})
 * with the message and violations of the backend's error body.
 */
@Component
public class BlogApiClient {

    private static final Logger LOG = LoggerFactory.getLogger(BlogApiClient.class);

    private final RestClient restClient;
    private final JsonMapper jsonMapper;

    public BlogApiClient(RestClient.Builder restClientBuilder, BlogUiProperties properties,
                         JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
        this.restClient = restClientBuilder
                .baseUrl(properties.backendUrl())
                .defaultHeader("Accept", MediaType.APPLICATION_JSON_VALUE)
                .defaultStatusHandler(HttpStatusCode::isError, this::throwBackendException)
                .build();
    }

    /**
     * @param searchString full-text search, blank lists all blogs
     * @param author       only blogs of this username, blank for all
     * @param page         zero-based
     */
    public BlogPage search(String searchString, String author, int page, int size) {
        return restClient.get()
                .uri(uriBuilder -> searchUri(uriBuilder, searchString, author, page, size))
                .retrieve()
                .body(BlogPage.class);
    }

    public BlogDetail get(long id) {
        return restClient.get()
                .uri("/blogs/{id}", id)
                .retrieve()
                .body(BlogDetail.class);
    }

    public Blog create(String title, String content) {
        return restClient.post()
                .uri("/blogs")
                .contentType(MediaType.APPLICATION_JSON)
                .body(blogBody(title, content))
                .retrieve()
                .body(Blog.class);
    }

    /** Sends both fields; the backend's PATCH would also accept only one of them. */
    public Blog update(long id, String title, String content) {
        return restClient.patch()
                .uri("/blogs/{id}", id)
                .contentType(MediaType.APPLICATION_JSON)
                .body(blogBody(title, content))
                .retrieve()
                .body(Blog.class);
    }

    public void delete(long id) {
        restClient.delete()
                .uri("/blogs/{id}", id)
                .retrieve()
                .toBodilessEntity();
    }

    private static URI searchUri(UriBuilder uriBuilder, String searchString, String author,
                                 int page, int size) {
        // values as URI variables: only those are fully encoded, a literal "&" or "+" in the
        // search term would otherwise end up unencoded in the query string
        Map<String, Object> variables = new LinkedHashMap<>();
        uriBuilder.path("/blogs");
        // blank parameters are left out, the backend treats them as "not set" anyway
        if (StringUtils.hasText(searchString)) {
            uriBuilder.queryParam("searchString", "{searchString}");
            variables.put("searchString", searchString.strip());
        }
        if (StringUtils.hasText(author)) {
            uriBuilder.queryParam("author", "{author}");
            variables.put("author", author.strip());
        }
        variables.put("page", page);
        variables.put("size", size);
        return uriBuilder
                .queryParam("page", "{page}")
                .queryParam("size", "{size}")
                .build(variables);
    }

    private static Map<String, String> blogBody(String title, String content) {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("title", title);
        body.put("content", content);
        return body;
    }

    private void throwBackendException(HttpRequest request, ClientHttpResponse response) throws IOException {
        HttpStatusCode status = response.getStatusCode();
        ApiError apiError = readError(response);
        String message = apiError != null && StringUtils.hasText(apiError.message())
                ? apiError.message()
                : "Backend antwortete mit " + status.value();
        LOG.debug("{} {} failed with {}: {}", request.getMethod(), request.getURI(), status.value(), message);

        if (status.isSameCodeAs(HttpStatus.NOT_FOUND)) {
            throw new BlogNotFoundException(message);
        }
        throw new BackendException(status, message, apiError == null ? null : apiError.violations());
    }

    /** Null if the body is empty or no ErrorResponse, e.g. an error page of a proxy. */
    private ApiError readError(ClientHttpResponse response) throws IOException {
        byte[] body = response.getBody().readAllBytes();
        if (body.length == 0) {
            return null;
        }
        try {
            return jsonMapper.readValue(body, ApiError.class);
        } catch (JacksonException parseFailure) {
            LOG.debug("Error body is no ErrorResponse: {}", parseFailure.getOriginalMessage());
            return null;
        }
    }
}
