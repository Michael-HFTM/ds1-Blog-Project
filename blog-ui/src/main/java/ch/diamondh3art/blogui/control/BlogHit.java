package ch.diamondh3art.blogui.control;

import java.util.List;
import java.util.Map;

/**
 * One entry of GET /blogs.
 *
 * @param author     Keycloak username of the creator, null for a blog without owner
 * @param highlights only with search term: per field ({@code title}, {@code content},
 *                   {@code comments}) the matching passages. The backend has already HTML-escaped
 *                   them and only wraps the matched words in {@code <em>}, so the templates may
 *                   insert them unescaped. Every other field must be escaped as usual.
 */
public record BlogHit(Long id, String title, String content, String author,
                      Map<String, List<String>> highlights) {

    public List<String> highlightsOf(String field) {
        if (highlights == null) {
            return List.of();
        }
        return highlights.getOrDefault(field, List.of());
    }

    public boolean hasHighlights() {
        return highlights != null && !highlights.isEmpty();
    }
}
