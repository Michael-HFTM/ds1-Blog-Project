package ch.diamondh3art.blog.boundry.dto;

import ch.diamondh3art.blog.entity.Blog;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

import java.util.List;

/**
 * What GET /blogs/{id} returns: the blog together with its comments, oldest first. The list
 * endpoint stays with {@link BlogDto}, so a page of search hits does not drag all comments along.
 * A client opening a hit found through a comment sees here why it matched.
 *
 * @param author Keycloak username of the creator, null if the blog has no owner
 */
@Schema(name = "BlogDetail")
public record BlogDetailDto(Long id, String title, String content, String author,
                            List<CommentDto> comments) {

    /** Expects the comments to be loaded, see BlogService.getBlogWithComments. */
    public static BlogDetailDto from(Blog blog) {
        return new BlogDetailDto(blog.getId(), blog.getTitle(), blog.getContent(), blog.getAuthor(),
                CommentDto.from(blog.getComments()));
    }
}
