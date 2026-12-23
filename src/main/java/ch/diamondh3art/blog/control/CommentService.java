package ch.diamondh3art.blog.control;

import ch.diamondh3art.blog.boundry.ResponseException;
import ch.diamondh3art.blog.entity.Blog;
import ch.diamondh3art.blog.entity.Comment;
import io.quarkus.logging.Log;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.util.List;

@ApplicationScoped
public class CommentService {
    @Inject
    CommentRepository commentRepository;
    @Inject
    BlogRepository blogRepository;

    public List<Comment> getComments() {
        var comments = commentRepository.listAll();
        Log.debugf("Returning %d comments", comments.size());
        return comments;
    }

    @Transactional
    public void addComment(Comment comment) {
        if (comment.getBlog() == null || comment.getBlog().getId() == null) {
            throw ResponseException.badRequest("A comment must belong to a stored blog");
        }

        // The caller's blog is usually detached (loaded in an earlier transaction), so its
        // comment list can neither be trusted nor loaded. The managed copy can be both, and
        // adding the comment there lets Hibernate Search reindex the blog with it on commit.
        Long blogId = comment.getBlog().getId();
        Blog blog = blogRepository.findByIdOptional(blogId)
                .orElseThrow(() ->
                        ResponseException.notFound("Blog with id " + blogId + " not found"));
        blog.addComment(comment);

        commentRepository.persist(comment);
        Log.infof("Comment %d added", comment.getId());
    }
}