package ch.diamondh3art.blog.control;

import ch.diamondh3art.blog.boundry.PagedResponse;
import ch.diamondh3art.blog.entity.Blog;
import ch.diamondh3art.blog.entity.Comment;
import ch.diamondh3art.blog.entity.User;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Behaviour of the full-text search behind GET /blogs. The database and the index are shared by
 * all tests, so every test writes its blogs under an author of its own and filters by it - that
 * way common words like "Haus" only ever meet the blogs of the running test.
 */
@QuarkusTest
class BlogSearchTest {

    @Inject
    BlogService blogService;
    @Inject
    CommentService commentService;
    @Inject
    UserService userService;

    @Test
    void titleHitRanksAboveContentHit() {
        // Arrange: the content hit is stored first, so the id alone would put it on top
        String author = uniqueAuthor();
        Blog contentHit = addBlog(author, "Ein Abend im Orden", "Er zog sein Lichtschwert");
        Blog titleHit = addBlog(author, "Das Lichtschwert", "Eine Waffe der Jedi");

        // Act
        List<BlogHit> hits = search("Lichtschwert", author).data();

        // Assert
        assertEquals(List.of(titleHit.getId(), contentHit.getId()), ids(hits));
    }

    @Test
    void oneTypoPerWordIsTolerated() {
        // Arrange
        String author = uniqueAuthor();
        Blog blog = addBlog(author, "Das Lichtschwert", "Eine Waffe der Jedi");

        // Act: one substituted letter
        List<BlogHit> hits = search("Lichtschwerd", author).data();

        // Assert
        assertEquals(List.of(blog.getId()), ids(hits));
    }

    @Test
    void twoTyposInOneWordAreNotTolerated() {
        // Arrange
        String author = uniqueAuthor();
        addBlog(author, "Das Lichtschwert", "Eine Waffe der Jedi");

        // Act: an edit distance of 2 is beyond BlogRepository.MAX_EDIT_DISTANCE
        long total = search("Lichtschwrd", author).meta().totalCount();

        // Assert
        assertEquals(0, total);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Haus", "HAUS", "Häuser", "Häusern", "Haeuser", "Hauser"})
    void germanWordFormsAndUmlautsFindTheSameBlog(String searchString) {
        // Arrange
        String author = uniqueAuthor();
        Blog blog = addBlog(author, "Bauen in Bern", "Die Häuser der Altstadt sind alt");

        // Act
        List<BlogHit> hits = search(searchString, author).data();

        // Assert
        assertEquals(List.of(blog.getId()), ids(hits));
    }

    @Test
    void stopWordsAloneFindNothing() {
        // Arrange
        String author = uniqueAuthor();
        addBlog(author, "Der Orden und die Jedi", "Das ist der Inhalt");

        // Act
        long total = search("der und die", author).meta().totalCount();

        // Assert
        assertEquals(0, total);
    }

    @Test
    void highlightsShowWhyABlogMatched() {
        // Arrange: the word only occurs in a comment, title and content stay without it
        String author = uniqueAuthor();
        Blog blog = addBlog(author, "Ein Abend im Orden", "Nichts Besonderes passiert");
        User user = new User("Highlight User", "highlight.user@mail.com");
        userService.addUser(user);
        commentService.addComment(new Comment("Die Lichtschwerter leuchteten", blog, user));

        // Act: singular, while the comment has the plural
        Map<String, List<String>> highlights = search("Lichtschwert", author).data().get(0)
                .highlights();

        // Assert: only the comment is listed, with the matched word marked
        assertEquals(Map.of("comments", List.of("Die <em>Lichtschwerter</em> leuchteten")),
                highlights);
    }

    @Test
    void highlightsMarkTitleAndContentAndEscapeHtml() {
        // Arrange: markup typed by a user must not reach the client as markup
        String author = uniqueAuthor();
        addBlog(author, "Raumschiff <b>Falke</b>", "Das Raumschiff fliegt");

        // Act
        Map<String, List<String>> highlights = search("Raumschiff", author).data().get(0)
                .highlights();

        // Assert
        assertEquals(List.of("<em>Raumschiff</em> &lt;b&gt;Falke&lt;&#x2F;b&gt;"),
                highlights.get("title"));
        assertEquals(List.of("Das <em>Raumschiff</em> fliegt"), highlights.get("content"));
    }

    @Test
    void listingWithoutSearchTermHasNoHighlights() {
        // Arrange
        String author = uniqueAuthor();
        addBlog(author, "Ohne Suche", "Wird nur aufgelistet");

        // Act
        List<BlogHit> hits = blogService.getBlogs(Optional.empty(), Optional.of(author), 0, 20)
                .data();

        // Assert
        assertTrue(hits.get(0).highlights().isEmpty());
    }

    @Test
    void authorFilterIgnoresCaseAndOtherAuthors() {
        // Arrange: same word for both authors
        String author = uniqueAuthor();
        String otherAuthor = uniqueAuthor();
        Blog own = addBlog(author, "Mein Raumschiff", "Fliegt schnell");
        addBlog(otherAuthor, "Sein Raumschiff", "Fliegt langsam");

        // Act
        List<BlogHit> withTerm = search("Raumschiff", author.toUpperCase()).data();
        List<BlogHit> withoutTerm = blogService
                .getBlogs(Optional.empty(), Optional.of(author), 0, 20).data();

        // Assert
        assertEquals(List.of(own.getId()), ids(withTerm));
        assertEquals(List.of(own.getId()), ids(withoutTerm));
    }

    @Test
    void pagingThroughEquallyRelevantHitsIsStableAndComplete() {
        // Arrange: identical texts score identically, only the id tie-breaker orders them
        String author = uniqueAuthor();
        List<Long> stored = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            stored.add(addBlog(author, "Gleicher Titel", "Gleicher Inhalt").getId());
        }

        // Act
        PagedResponse<BlogHit> first = searchPage("Titel", author, 0, 2);
        PagedResponse<BlogHit> second = searchPage("Titel", author, 1, 2);
        PagedResponse<BlogHit> last = searchPage("Titel", author, 2, 2);

        // Assert: meta data over all pages, every blog exactly once, in id order
        assertEquals(5, first.meta().totalCount());
        assertEquals(3, first.meta().pageCount());
        assertEquals(1, last.meta().count());
        List<Long> paged = new ArrayList<>();
        paged.addAll(ids(first.data()));
        paged.addAll(ids(second.data()));
        paged.addAll(ids(last.data()));
        assertEquals(stored, paged);
    }

    private Blog addBlog(String author, String title, String content) {
        Blog blog = new Blog(title, content);
        blog.setAuthor(author);
        return blogService.addBlog(blog);
    }

    private PagedResponse<BlogHit> search(String searchString, String author) {
        return searchPage(searchString, author, 0, 20);
    }

    private PagedResponse<BlogHit> searchPage(String searchString, String author, int page,
                                              int size) {
        return blogService.getBlogs(Optional.of(searchString), Optional.of(author), page, size);
    }

    private static List<Long> ids(List<BlogHit> hits) {
        return hits.stream().map(hit -> hit.blog().getId()).toList();
    }

    private static String uniqueAuthor() {
        return "author-" + UUID.randomUUID();
    }
}
