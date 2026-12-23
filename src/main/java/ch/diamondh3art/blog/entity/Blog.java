package ch.diamondh3art.blog.entity;

import ch.diamondh3art.blog.control.search.GermanAnalysisConfigurer;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.validation.constraints.NotBlank;
import org.hibernate.search.engine.backend.types.Sortable;
import org.hibernate.search.mapper.pojo.mapping.definition.annotation.FullTextField;
import org.hibernate.search.mapper.pojo.mapping.definition.annotation.GenericField;
import org.hibernate.search.mapper.pojo.mapping.definition.annotation.Indexed;
import org.hibernate.search.mapper.pojo.mapping.definition.annotation.IndexedEmbedded;
import org.hibernate.search.mapper.pojo.mapping.definition.annotation.KeywordField;

import java.util.ArrayList;
import java.util.List;

// not part of the API surface - clients see the DTOs in boundry.dto instead
// @Indexed: Hibernate Search mirrors every blog into the Elasticsearch index "blog" on commit
@Entity
@Indexed
public class Blog {

    // @Id already becomes the document id, the extra field allows sorting by id
    // (listing without search term, tie-breaker between equally relevant hits)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @GenericField(sortable = Sortable.YES)
    private Long id;

    @NotBlank(message = "Titel darf nicht leer sein.")
    @FullTextField(analyzer = GermanAnalysisConfigurer.GERMAN)
    private String title;

    @NotBlank(message = "Inhalt darf nicht leer sein.")
    @FullTextField(analyzer = GermanAnalysisConfigurer.GERMAN)
    private String content;

    // username of the creator; null means no owner, so only an admin can edit the blog.
    // Keyword instead of full text: it is filtered on as a whole, never searched word by word
    @KeywordField(normalizer = GermanAnalysisConfigurer.LOWERCASE)
    private String author;

    // Inverse side of Comment.blog, no extra column. Hibernate Search needs it in two ways:
    // to copy the comment texts into the blog document, and to know which blog to reindex
    // when a comment changes.
    // oldest first, both in GET /blogs/{id} and in the search document
    @OneToMany(mappedBy = "blog")
    @OrderBy("id")
    @IndexedEmbedded(includePaths = "message")
    private List<Comment> comments = new ArrayList<>();

    public Blog() {
    }

    public Blog(String title, String content) {
        this.content = content;
        this.title = title;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = author;
    }

    public List<Comment> getComments() {
        return comments;
    }

    /**
     * Attaches a comment on both sides of the association. Hibernate Search builds the blog
     * document from this object, so a comment that only points to the blog (Comment.blog) but is
     * missing in {@link #comments} would not be searchable until the next full reindex.
     */
    public void addComment(Comment comment) {
        comment.setBlog(this);
        comments.add(comment);
    }
}
