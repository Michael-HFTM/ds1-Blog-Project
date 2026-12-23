package ch.diamondh3art.blog.entity;

import ch.diamondh3art.blog.control.search.GermanAnalysisConfigurer;
import jakarta.persistence.*;
import org.hibernate.search.mapper.pojo.mapping.definition.annotation.FullTextField;

@Entity
public class Comment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // not indexed on its own, Blog embeds it so a blog is found by its comments too
    @FullTextField(analyzer = GermanAnalysisConfigurer.GERMAN)
    private String message;

    @ManyToOne
    private Blog blog;
    @ManyToOne
    private User author;

    public Comment() {
    }

    public Comment(String message, Blog blog, User author) {
        this.message = message;
        this.blog = blog;
        this.author = author;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Blog getBlog() {
        return blog;
    }

    public void setBlog(Blog blog) {
        this.blog = blog;
    }

    public User getAuthor() {
        return author;
    }

    public void setAuthor(User author) {
        this.author = author;
    }
}
