package ch.diamondh3art.blogui.boundary;

import ch.diamondh3art.blogui.control.BlogApiClient;
import ch.diamondh3art.blogui.control.BlogHit;
import ch.diamondh3art.blogui.control.BlogPage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.ResourceAccessException;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/** The search page with a mocked backend client: page vs. htmx fragment, highlights, errors. */
@WebMvcTest(BlogController.class)
@Import(WebLayerTestConfig.class)
class BlogControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    BlogApiClient blogApiClient;

    @Test
    void fullPageWithoutHtmxHeader() throws Exception {
        when(blogApiClient.search(isNull(), isNull(), anyInt(), anyInt())).thenReturn(page(
                new BlogHit(1L, "Erster Blog", "Inhalt", "bob", null)));

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("blogs/list"))
                .andExpect(header().string("Vary", containsString("HX-Request")))
                .andExpect(content().string(allOf(
                        containsString("<html"),
                        containsString("id=\"search-form\""),
                        containsString("Erster Blog"),
                        containsString("1 Blog<"),
                        containsString("von"))));
    }

    @Test
    void htmxRequestGetsOnlyTheResultsFragment() throws Exception {
        when(blogApiClient.search("jedi", "bob", 0, 10)).thenReturn(page(
                new BlogHit(1L, "Jedi", "Inhalt", "bob", Map.of("title", List.of("<em>Jedi</em>")))));

        mockMvc.perform(get("/").param("searchString", "jedi").param("author", "bob")
                        .header("HX-Request", "true").header("HX-Target", "results"))
                .andExpect(status().isOk())
                .andExpect(view().name("blogs/list :: results"))
                .andExpect(content().string(allOf(
                        not(containsString("<html")),
                        containsString("id=\"results\""),
                        // the author filter travels with the fragment
                        containsString("name=\"author\" form=\"search-form\" value=\"bob\""))));
    }

    @Test
    void historyRestoreGetsTheFullPage() throws Exception {
        when(blogApiClient.search(isNull(), isNull(), anyInt(), anyInt())).thenReturn(page());

        mockMvc.perform(get("/").header("HX-Request", "true").header("HX-Target", "results")
                        .header("HX-History-Restore-Request", "true"))
                .andExpect(view().name("blogs/list"));
    }

    @Test
    void boostedRequestWithoutResultsTargetGetsTheFullPage() throws Exception {
        // e.g. the boosted delete form, redirected to "/" with the htmx headers kept
        when(blogApiClient.search(isNull(), isNull(), anyInt(), anyInt())).thenReturn(page());

        mockMvc.perform(get("/").header("HX-Request", "true").header("HX-Boosted", "true"))
                .andExpect(view().name("blogs/list"));
    }

    @Test
    void highlightsAreInsertedAsTheyAreEverythingElseIsEscaped() throws Exception {
        // Arrange: the backend escapes highlights itself, plain fields arrive raw
        BlogHit hit = new BlogHit(5L, "<script>alert('titel')</script>", "<b>roh</b>", "<i>mallory</i>",
                Map.of("content", List.of("&lt;b&gt; <em>Jedi</em>"),
                        "comments", List.of("<em>Skill</em> issue.")));
        when(blogApiClient.search("jedi", null, 0, 10)).thenReturn(page(hit));

        // Act & Assert
        mockMvc.perform(get("/").param("searchString", "jedi"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("&lt;script&gt;alert(&#39;titel&#39;)&lt;/script&gt;"),
                        not(containsString("<script>alert")),
                        containsString("&lt;i&gt;mallory&lt;/i&gt;"),
                        containsString("&lt;b&gt; <em>Jedi</em>"),
                        containsString("<em>Skill</em> issue."),
                        containsString("1 Treffer für „jedi“"))));
    }

    @Test
    void pagerKeepsSearchAndFilter() throws Exception {
        when(blogApiClient.search("c++", "bob", 1, 10)).thenReturn(new BlogPage(
                List.of(new BlogHit(1L, "T", "C", "bob", null)),
                new BlogPage.PageMeta(25, 3, 1, 10, 10)));

        mockMvc.perform(get("/").param("searchString", "c++").param("author", "bob").param("page", "1"))
                .andExpect(content().string(allOf(
                        containsString("href=\"/?searchString=c%2B%2B&amp;author=bob\""),
                        containsString("href=\"/?searchString=c%2B%2B&amp;author=bob&amp;page=2\""),
                        containsString("Seite 2 von 3"))));
    }

    @Test
    void emptyResultShowsAHint() throws Exception {
        when(blogApiClient.search("nichts", null, 0, 10)).thenReturn(page());

        mockMvc.perform(get("/").param("searchString", "nichts"))
                .andExpect(content().string(containsString("Keine Treffer")));
    }

    @Test
    void unreachableBackendShowsAMessageInsteadOfAnErrorPage() throws Exception {
        when(blogApiClient.search(isNull(), isNull(), anyInt(), anyInt()))
                .thenThrow(new ResourceAccessException("Connection refused"));

        mockMvc.perform(get("/").header("HX-Request", "true").header("HX-Target", "results"))
                .andExpect(status().isOk())
                .andExpect(view().name("blogs/list :: results"))
                .andExpect(content().string(containsString("nicht erreichbar")));
    }

    @Test
    void negativePageIsTreatedAsFirstPage() throws Exception {
        when(blogApiClient.search(isNull(), isNull(), anyInt(), anyInt())).thenReturn(page());

        mockMvc.perform(get("/").param("page", "-4"));

        verify(blogApiClient).search(null, null, 0, 10);
    }

    private static BlogPage page(BlogHit... hits) {
        return new BlogPage(List.of(hits), new BlogPage.PageMeta(hits.length, 1, 0, 10, hits.length));
    }
}
