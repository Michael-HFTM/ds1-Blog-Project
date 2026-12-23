package ch.diamondh3art.blogui.boundary;

import ch.diamondh3art.blogui.BlogUiProperties;
import ch.diamondh3art.blogui.control.BackendException;
import ch.diamondh3art.blogui.control.BlogApiClient;
import ch.diamondh3art.blogui.control.BlogPage;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.ResourceAccessException;

/**
 * Pages for reading: the search on {@code /} and the detail of a blog.
 * <p>
 * htmx pattern: the same URL serves the full page and, for a request of htmx (header
 * {@code HX-Request}), only the fragment with the hits. Without JavaScript every form and link
 * still works as a normal page load.
 */
@Controller
public class BlogController {

    private static final Logger LOG = LoggerFactory.getLogger(BlogController.class);

    static final String HX_REQUEST = "HX-Request";
    // htmx asks for the full page when it restores a history entry that is not in its cache
    static final String HX_HISTORY_RESTORE_REQUEST = "HX-History-Restore-Request";

    private final BlogApiClient blogApiClient;
    private final BlogUiProperties properties;

    public BlogController(BlogApiClient blogApiClient, BlogUiProperties properties) {
        this.blogApiClient = blogApiClient;
        this.properties = properties;
    }

    @GetMapping("/")
    public String list(@RequestParam(required = false) String searchString,
                       @RequestParam(required = false) String author,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestHeader(value = HX_REQUEST, required = false) String htmxRequest,
                       @RequestHeader(value = HX_HISTORY_RESTORE_REQUEST, required = false) String historyRestore,
                       Model model, HttpServletResponse response) {
        SearchQuery searchQuery = new SearchQuery(searchString, author, page);
        model.addAttribute("query", searchQuery);
        try {
            BlogPage blogPage = blogApiClient.search(searchQuery.searchString(), searchQuery.author(),
                    searchQuery.page(), properties.pageSize());
            model.addAttribute("blogPage", blogPage);
        } catch (ResourceAccessException unreachable) {
            LOG.warn("Backend not reachable: {}", unreachable.getMessage());
            model.addAttribute("backendError", "Die Blog-API ist gerade nicht erreichbar. Bitte später nochmals versuchen.");
        } catch (BackendException backendError) {
            // e.g. 400 for a page size the backend rejects; shown inside the page, so htmx swaps it
            model.addAttribute("backendError", "Die Suche ist fehlgeschlagen: " + backendError.getMessage());
        }

        // the same URL answers with page or fragment, a cache must keep them apart
        response.addHeader("Vary", HX_REQUEST);
        boolean fragmentOnly = htmxRequest != null && historyRestore == null;
        return fragmentOnly ? "blogs/list :: results" : "blogs/list";
    }

    /**
     * A blog with its comments. An unknown id ends on the 404 page, see {@link ErrorPageAdvice};
     * a non-numeric id does not match and gets the same page from Spring Boot's error handling.
     */
    @GetMapping("/blogs/{id:\\d+}")
    public String detail(@PathVariable long id, Model model) {
        model.addAttribute("blog", blogApiClient.get(id));
        return "blogs/detail";
    }
}
