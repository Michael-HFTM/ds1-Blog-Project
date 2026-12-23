package ch.diamondh3art.blogui;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Own settings under {@code blog.*}, see application.yml.
 *
 * @param backendUrl base URL of the Quarkus backend, e.g. {@code http://localhost:8080}
 * @param pageSize   number of search hits per page
 */
@ConfigurationProperties(prefix = "blog")
public record BlogUiProperties(String backendUrl, int pageSize) {
}
