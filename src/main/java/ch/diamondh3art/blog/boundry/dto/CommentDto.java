package ch.diamondh3art.blog.boundry.dto;

import ch.diamondh3art.blog.entity.Comment;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

import java.util.List;

/**
 * A comment as part of a blog detail. Of the commenting user only the name is released, the email
 * address stays internal.
 *
 * @param author name of the commenting user, null if the comment has no user
 */
@Schema(name = "Comment")
public record CommentDto(Long id, String message, String author) {

    public static CommentDto from(Comment comment) {
        String author = comment.getAuthor() == null ? null : comment.getAuthor().getName();
        return new CommentDto(comment.getId(), comment.getMessage(), author);
    }

    public static List<CommentDto> from(List<Comment> comments) {
        return comments.stream().map(CommentDto::from).toList();
    }
}
