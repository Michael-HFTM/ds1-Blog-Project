package ch.diamondh3art.blogui.boundary;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Form of "new" and "edit". The rules mirror the backend, so most mistakes are reported without a
 * round trip; whatever the backend still rejects is attached to the same fields, see
 * BlogEditController. The messages are the backend's.
 */
public class BlogForm {

    // the backend stores the title as VARCHAR(255)
    @NotBlank(message = "Titel darf nicht leer sein.")
    @Size(max = 255, message = "Titel darf höchstens 255 Zeichen lang sein.")
    private String title;

    @NotBlank(message = "Inhalt darf nicht leer sein.")
    private String content;

    public BlogForm() {
    }

    public BlogForm(String title, String content) {
        this.title = title;
        this.content = content;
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
}
