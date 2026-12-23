package ch.diamondh3art.blogui.boundary;

import org.springframework.util.StringUtils;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What the search page was asked for, and the links that keep it: pager and author filter build
 * their URLs here, so blank parameters are left out and the search term is encoded completely
 * ("c++ & jedi" must survive a click on "next page").
 *
 * @param searchString null if not searched
 * @param author       null if not filtered
 * @param page         zero-based
 */
public record SearchQuery(String searchString, String author, int page) {

    public SearchQuery {
        searchString = StringUtils.hasText(searchString) ? searchString.strip() : null;
        author = StringUtils.hasText(author) ? author.strip() : null;
        page = Math.max(page, 0);
    }

    public boolean isSearch() {
        return searchString != null;
    }

    public boolean isFiltered() {
        return author != null;
    }

    public String urlForPage(int targetPage) {
        return url(searchString, author, targetPage);
    }

    /** Same search, only the blogs of this author, from the first page. */
    public String urlForAuthor(String targetAuthor) {
        return url(searchString, targetAuthor, 0);
    }

    public String urlWithoutAuthor() {
        return url(searchString, null, 0);
    }

    private static String url(String searchString, String author, int page) {
        UriComponentsBuilder uriBuilder = UriComponentsBuilder.fromPath("/");
        // values as URI variables, only those are encoded completely ("&", "+", "=")
        Map<String, Object> variables = new LinkedHashMap<>();
        if (searchString != null) {
            uriBuilder.queryParam("searchString", "{searchString}");
            variables.put("searchString", searchString);
        }
        if (author != null) {
            uriBuilder.queryParam("author", "{author}");
            variables.put("author", author);
        }
        if (page > 0) {
            uriBuilder.queryParam("page", "{page}");
            variables.put("page", page);
        }
        return uriBuilder.encode().buildAndExpand(variables).toUriString();
    }
}
