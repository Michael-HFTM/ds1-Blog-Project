package ch.diamondh3art.blog.control;

import ch.diamondh3art.blog.entity.Blog;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.hibernate.search.engine.search.highlighter.dsl.HighlighterEncoder;
import org.hibernate.search.engine.search.query.SearchQuery;
import org.hibernate.search.mapper.orm.session.SearchSession;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@ApplicationScoped
public class BlogRepository implements PanacheRepository<Blog> {

    /** A hit in the title counts three times as much as one in the content or a comment. */
    static final float TITLE_BOOST = 3f;
    /**
     * One typo per word is tolerated ("Jedi Mastr" finds "Jedi Master"). Two would also match
     * unrelated short words, e.g. "Jedi" and "Jade" or "Haus" and "Hand".
     */
    static final int MAX_EDIT_DISTANCE = 1;
    /** Passages per field and hit, enough to show why a blog matched without sending its text. */
    static final int MAX_FRAGMENTS = 3;

    @Inject
    SearchSession searchSession;

    /**
     * Loads a blog together with its comments and their users in one query. Mapping the comments
     * later would otherwise run one extra query per comment (N+1) and fail outside a session.
     * Single instead of first result: a row limit cannot be combined with a collection fetch,
     * Hibernate would then load every row and cut in memory (warning HHH90003004).
     */
    public Optional<Blog> findByIdWithComments(Long id) {
        return find("from Blog b left join fetch b.comments c left join fetch c.author"
                + " where b.id = ?1", id).singleResultOptional();
    }

    /**
     * Builds the full-text query for the blog list, answered by Elasticsearch instead of MySQL.
     * Returns a {@link SearchQuery} instead of a List so that the caller decides about paging.
     * Hibernate Search loads the hits from the database afterwards, so callers get managed
     * entities just like from a Panache query. Every hit carries the passages that matched,
     * so a blog found through a comment shows that comment.
     *
     * @param searchString words to look for in title, content and comments; empty lists everything
     * @param author       only blogs of this username, matched regardless of case
     */
    public SearchQuery<BlogHit> search(Optional<String> searchString, Optional<String> author) {
        Optional<String> term = searchString.map(String::strip)
                .filter(stripped -> !stripped.isEmpty());
        Optional<String> authorFilter = author.map(String::strip)
                .filter(stripped -> !stripped.isEmpty());

        return searchSession.search(Blog.class)
                // the entity comes from MySQL, the highlights from Elasticsearch
                .select(projection -> projection.composite()
                        .from(projection.entity(),
                                projection.composite()
                                        .from(projection.highlight("title"),
                                                projection.highlight("content"),
                                                projection.highlight("comments.message"))
                                        .as(BlogRepository::highlights))
                        .as(BlogHit::new))
                .where(predicate -> predicate.bool().with(clauses -> {
                    // must: decides about the hit and contributes to the score
                    clauses.must(term.isPresent()
                            ? predicate.match()
                                    .field("title").boost(TITLE_BOOST)
                                    .field("content")
                                    .field("comments.message")
                                    .matching(term.get())
                                    .fuzzy(MAX_EDIT_DISTANCE)
                            : predicate.matchAll());
                    // filter: narrows the hits down without changing their score
                    authorFilter.ifPresent(name ->
                            clauses.filter(predicate.match().field("author").matching(name)));
                }))
                // without a search term every hit scores the same, so only the id gives an order.
                // With one, the id breaks ties between equally relevant blogs - otherwise their
                // order depends on Lucene segments and blogs could jump between pages
                .sort(sort -> term.isPresent()
                        ? sort.score().then().field("id")
                        : sort.field("id"))
                // HTML encoder: the text is escaped first and only then wrapped in <em>, so markup
                // a user typed into a comment reaches the client as harmless text
                .highlighter(highlighter -> highlighter.unified()
                        .tag("<em>", "</em>")
                        .encoder(HighlighterEncoder.HTML)
                        .numberOfFragments(MAX_FRAGMENTS))
                .toQuery();
    }

    /** Keeps only the fields that matched, under the names the API uses. */
    private static Map<String, List<String>> highlights(List<String> title, List<String> content,
                                                        List<String> comments) {
        Map<String, List<String>> highlights = new LinkedHashMap<>();
        putIfMatched(highlights, "title", title);
        putIfMatched(highlights, "content", content);
        putIfMatched(highlights, "comments", comments);
        return highlights;
    }

    private static void putIfMatched(Map<String, List<String>> highlights, String field,
                                     List<String> passages) {
        if (!passages.isEmpty()) {
            highlights.put(field, passages);
        }
    }
}
