package ch.diamondh3art.blogui.control;

/** What POST and PATCH /blogs return. */
public record Blog(Long id, String title, String content, String author) {
}
