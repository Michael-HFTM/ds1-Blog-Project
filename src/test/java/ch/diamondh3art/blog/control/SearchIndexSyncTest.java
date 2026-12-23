package ch.diamondh3art.blog.control;

import ch.diamondh3art.blog.entity.Blog;
import ch.diamondh3art.blog.entity.Comment;
import ch.diamondh3art.blog.entity.User;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The search index is only a copy of the database. These tests check that writes through the
 * services keep that copy in sync, including the comments embedded in the blog documents.
 */
@QuarkusTest
class SearchIndexSyncTest {

    @Inject
    BlogService blogService;
    @Inject
    CommentService commentService;
    @Inject
    UserService userService;

    @Test
    void addedCommentMakesItsBlogFindable() {
        // Arrange
        String marker = marker();
        Blog blog = blogService.addBlog(new Blog("Blog ohne Marker", "Auch der Inhalt hat keinen"));

        // Act
        commentService.addComment(new Comment("Kommentar mit " + marker, blog, newUser()));

        // Assert
        assertEquals(1, hitsFor(marker));
    }

    @Test
    void updatedTitleReplacesTheOldOneInTheIndex() {
        // Arrange
        String oldMarker = marker();
        String newMarker = marker();
        Blog blog = blogService.addBlog(new Blog(oldMarker, "Der Titel wird gleich geändert"));

        // Act: a patch only carries the changed field
        blogService.updateBlog(blog.getId(), new Blog(newMarker, null));

        // Assert
        assertEquals(0, hitsFor(oldMarker));
        assertEquals(1, hitsFor(newMarker));
    }

    @Test
    void deletedBlogDisappearsTogetherWithItsComments() {
        // Arrange
        String titleMarker = marker();
        String commentMarker = marker();
        Blog blog = blogService.addBlog(new Blog(titleMarker, "Wird gleich gelöscht"));
        commentService.addComment(new Comment("Kommentar mit " + commentMarker, blog, newUser()));

        // Act
        blogService.deleteBlog(blog.getId());

        // Assert
        assertEquals(0, hitsFor(titleMarker));
        assertEquals(0, hitsFor(commentMarker));
    }

    private long hitsFor(String searchString) {
        return blogService.getBlogs(Optional.of(searchString), Optional.empty(), 0, 20)
                .meta().totalCount();
    }

    private User newUser() {
        User user = new User("Sync Test User", "sync.test@mail.com");
        userService.addUser(user);
        return user;
    }

    // unique per test run, the database is shared between all tests
    private static String marker() {
        return "Marker" + UUID.randomUUID().toString().replace("-", "");
    }
}
