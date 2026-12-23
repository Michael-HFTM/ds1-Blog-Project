package ch.diamondh3art.blog.control;

import ch.diamondh3art.blog.entity.Blog;

import java.util.List;
import java.util.Map;

/**
 * One search hit: the blog plus the passages that made it match.
 *
 * @param highlights field name ({@code title}, {@code content}, {@code comments}) to the matching
 *                   passages, matched words wrapped in {@code <em>}. Only fields that matched are
 *                   present, the map is empty when the list was requested without search term.
 */
public record BlogHit(Blog blog, Map<String, List<String>> highlights) {
}
