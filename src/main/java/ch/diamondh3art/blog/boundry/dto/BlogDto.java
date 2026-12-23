package ch.diamondh3art.blog.boundry.dto;

import ch.diamondh3art.blog.entity.Blog;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

/**
 * What the API returns for a blog. Keeping this separate from the entity means the persistence
 * model can change without breaking clients.
 *
 * @param author Keycloak username of the creator, null if the blog has no owner
 */
@Schema(name = "Blog")
public record BlogDto(Long id, String title, String content, String author) {

    public static BlogDto from(Blog blog) {
        return new BlogDto(blog.getId(), blog.getTitle(), blog.getContent(), blog.getAuthor());
    }
}
