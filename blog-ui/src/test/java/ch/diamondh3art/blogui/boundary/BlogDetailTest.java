package ch.diamondh3art.blogui.boundary;

import ch.diamondh3art.blogui.BlogUiProperties;
import ch.diamondh3art.blogui.control.BackendException;
import ch.diamondh3art.blogui.control.BlogApiClient;
import ch.diamondh3art.blogui.control.BlogDetail;
import ch.diamondh3art.blogui.control.BlogNotFoundException;
import ch.diamondh3art.blogui.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.ResourceAccessException;

import java.util.List;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/** The detail page: blog, comments in the order of the backend, 404 and backend errors. */
@WebMvcTest(BlogController.class)
@Import(SecurityConfig.class)
@EnableConfigurationProperties(BlogUiProperties.class)
class BlogDetailTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    BlogApiClient blogApiClient;

    @Test
    void showsBlogAndCommentsOldestFirst() throws Exception {
        when(blogApiClient.get(2)).thenReturn(new BlogDetail(2L, "Jedi Master", "<b>Inhalt</b>", "alice",
                List.of(new BlogDetail.Comment(1L, "Skill issue.", "Bob"),
                        new BlogDetail.Comment(2L, "Später", null))));

        mockMvc.perform(get("/blogs/2"))
                .andExpect(status().isOk())
                .andExpect(view().name("blogs/detail"))
                .andExpect(content().string(allOf(
                        containsString("Jedi Master"),
                        containsString("&lt;b&gt;Inhalt&lt;/b&gt;"),
                        not(containsString("<b>Inhalt")),
                        containsString("Kommentare (2)"),
                        containsString("Anonym"))))
                .andExpect(content().string(matchesPattern("(?s).*Skill issue.*Bob.*Später.*Anonym.*")));
    }

    @Test
    void unknownBlogGetsTheNotFoundPage() throws Exception {
        when(blogApiClient.get(99)).thenThrow(new BlogNotFoundException("Blog 99 nicht gefunden"));

        mockMvc.perform(get("/blogs/99"))
                .andExpect(status().isNotFound())
                .andExpect(view().name("error/404"))
                .andExpect(content().string(containsString("Diesen Blog gibt es nicht")));
    }

    @Test
    void unreachableBackendGetsAnErrorPage() throws Exception {
        when(blogApiClient.get(1)).thenThrow(new ResourceAccessException("Connection refused"));

        mockMvc.perform(get("/blogs/1"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().string(containsString("nicht erreichbar")));
    }

    @Test
    void otherBackendErrorShowsTheMessageOfTheBackend() throws Exception {
        when(blogApiClient.get(1)).thenThrow(
                new BackendException(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected server error", null));

        mockMvc.perform(get("/blogs/1"))
                .andExpect(status().isBadGateway())
                .andExpect(content().string(containsString("Unexpected server error")));
    }
}
