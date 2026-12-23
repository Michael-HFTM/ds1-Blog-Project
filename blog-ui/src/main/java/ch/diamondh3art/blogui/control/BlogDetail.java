package ch.diamondh3art.blogui.control;

import java.util.List;

/**
 * GET /blogs/{id}: the blog with its comments, oldest first.
 *
 * @param author Keycloak username of the creator, null for a blog without owner
 */
public record BlogDetail(Long id, String title, String content, String author, List<Comment> comments) {

    /**
     * @param author name of the commenting user, null if the comment has no user
     */
    public record Comment(Long id, String message, String author) {
    }
}
