package ch.diamondh3art.blogui.control;

import org.springframework.http.HttpStatus;

import java.util.List;

/** The backend does not know the blog (404). */
public class BlogNotFoundException extends BackendException {

    public BlogNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, message, List.of());
    }
}
