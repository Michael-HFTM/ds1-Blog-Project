package ch.diamondh3art.blog.boundry.dto;

import ch.diamondh3art.blog.control.BlogHit;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

import java.util.List;
import java.util.Map;

/**
 * One entry of GET /blogs: the blog plus, for a search, the passages that made it match. A blog
 * found through a comment shows the matching comment text here, without the client having to
 * open the detail.
 *
 * @param author     Keycloak username of the creator, null if the blog has no owner
 * @param highlights null without search term (and then left out of the JSON), otherwise per
 *                   matching field ({@code title}, {@code content}, {@code comments}) up to three
 *                   passages. Matched words are wrapped in {@code <em>}, the rest of the text is
 *                   HTML-escaped, so the passages can be inserted into a page as they are.
 */
@Schema(name = "BlogHit")
public record BlogHitDto(Long id, String title, String content, String author,
                         @Schema(example = "{\"comments\": [\"<em>Skill</em> issue.\"]}")
                         Map<String, List<String>> highlights) {

    public static BlogHitDto from(BlogHit hit) {
        // an empty map would only say "nothing to show", leaving the field out says the same
        Map<String, List<String>> highlights = hit.highlights().isEmpty() ? null : hit.highlights();
        return new BlogHitDto(hit.blog().getId(), hit.blog().getTitle(), hit.blog().getContent(),
                hit.blog().getAuthor(), highlights);
    }

    public static List<BlogHitDto> from(List<BlogHit> hits) {
        return hits.stream().map(BlogHitDto::from).toList();
    }
}
