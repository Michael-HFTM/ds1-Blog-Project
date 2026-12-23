package ch.diamondh3art.blogui.boundary;

import ch.diamondh3art.blogui.control.ApiError;
import ch.diamondh3art.blogui.control.BackendException;
import ch.diamondh3art.blogui.control.Blog;
import ch.diamondh3art.blogui.control.BlogApiClient;
import ch.diamondh3art.blogui.control.BlogDetail;
import ch.diamondh3art.blogui.control.BlogNotFoundException;
import ch.diamondh3art.blogui.control.BlogPage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * Writing over the UI and which buttons are shown to whom. The backend is mocked, so its
 * refusals are simulated as BackendException.
 */
@WebMvcTest({BlogEditController.class, BlogController.class})
@Import(WebLayerTestConfig.class)
class BlogEditControllerTest {

    private static final BlogDetail BOBS_BLOG = new BlogDetail(3L, "Bobs Blog", "Inhalt", "bob", List.of());
    private static final BlogDetail ALICES_BLOG = new BlogDetail(4L, "Alices Blog", "Inhalt", "alice", List.of());

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    BlogApiClient blogApiClient;

    @Test
    void newFormIsShownToAnAuthor() throws Exception {
        mockMvc.perform(get("/blogs/new").with(TestUsers.login("bob", "author")))
                .andExpect(status().isOk())
                .andExpect(view().name("blogs/form"))
                .andExpect(content().string(allOf(
                        containsString("Neuer Blog"),
                        containsString("name=\"_csrf\""))));
    }

    @Test
    void validBlogIsCreatedAndRedirectedToItsPage() throws Exception {
        when(blogApiClient.create("Titel", "Inhalt")).thenReturn(new Blog(12L, "Titel", "Inhalt", "bob"));

        mockMvc.perform(post("/blogs/new").with(TestUsers.login("bob", "author")).with(csrf())
                        .param("title", "Titel").param("content", "Inhalt"))
                .andExpect(redirectedUrl("/blogs/12"))
                .andExpect(flash().attribute("flashSuccess", "Blog „Titel“ erstellt."));
    }

    @Test
    void blankFieldsAreReportedWithoutCallingTheBackend() throws Exception {
        mockMvc.perform(post("/blogs/new").with(TestUsers.login("bob", "author")).with(csrf())
                        .param("title", " ").param("content", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("blogs/form"))
                .andExpect(model().attributeHasFieldErrors("blogForm", "title", "content"))
                .andExpect(content().string(allOf(
                        containsString("Titel darf nicht leer sein."),
                        containsString("Inhalt darf nicht leer sein."),
                        containsString("aria-invalid=\"true\""))));

        verify(blogApiClient, never()).create(anyString(), anyString());
    }

    @Test
    void violationsOfTheBackendAreAttachedToTheField() throws Exception {
        when(blogApiClient.create(any(), any())).thenThrow(new BackendException(HttpStatus.BAD_REQUEST,
                "Validation failed", List.of(new ApiError.Violation("title", "Titel ist schon vergeben."))));

        mockMvc.perform(post("/blogs/new").with(TestUsers.login("bob", "author")).with(csrf())
                        .param("title", "Doppelt").param("content", "Inhalt"))
                .andExpect(view().name("blogs/form"))
                .andExpect(model().attributeHasFieldErrorCode("blogForm", "title", "backend"))
                .andExpect(content().string(allOf(
                        containsString("Titel ist schon vergeben."),
                        // what was typed stays in the form
                        containsString("value=\"Doppelt\""))));
    }

    @Test
    void refusalOfTheBackendBecomesAFlashMessage() throws Exception {
        when(blogApiClient.create(any(), any())).thenThrow(new BackendException(HttpStatus.FORBIDDEN,
                "Forbidden", null));

        mockMvc.perform(post("/blogs/new").with(TestUsers.login("reader", "reader")).with(csrf())
                        .param("title", "Titel").param("content", "Inhalt"))
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("flashError", "Keine Berechtigung: Forbidden"));
    }

    @Test
    void ownBlogOpensPrefilledInTheEditForm() throws Exception {
        when(blogApiClient.get(3)).thenReturn(BOBS_BLOG);

        mockMvc.perform(get("/blogs/3/edit").with(TestUsers.login("bob", "author")))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Blog bearbeiten"),
                        containsString("value=\"Bobs Blog\""),
                        containsString("action=\"/blogs/3/edit\""))));
    }

    @Test
    void foreignBlogIsNotOfferedForEditing() throws Exception {
        when(blogApiClient.get(4)).thenReturn(ALICES_BLOG);

        mockMvc.perform(get("/blogs/4/edit").with(TestUsers.login("bob", "author")))
                .andExpect(redirectedUrl("/blogs/4"))
                .andExpect(flash().attribute("flashError", "Du darfst nur deine eigenen Blogs bearbeiten."));
    }

    @Test
    void updateIsSavedAndRedirectedToTheBlog() throws Exception {
        mockMvc.perform(post("/blogs/3/edit").with(TestUsers.login("bob", "author")).with(csrf())
                        .param("title", "Neu").param("content", "Neuer Inhalt"))
                .andExpect(redirectedUrl("/blogs/3"))
                .andExpect(flash().attribute("flashSuccess", "Änderungen gespeichert."));

        verify(blogApiClient).update(3, "Neu", "Neuer Inhalt");
    }

    @Test
    void forbiddenUpdateReturnsToTheBlogWithTheReason() throws Exception {
        when(blogApiClient.update(4, "Neu", "Inhalt")).thenThrow(new BackendException(HttpStatus.FORBIDDEN,
                "Du darfst nur deine eigenen Blogs bearbeiten", null));

        mockMvc.perform(post("/blogs/4/edit").with(TestUsers.login("bob", "author")).with(csrf())
                        .param("title", "Neu").param("content", "Inhalt"))
                .andExpect(redirectedUrl("/blogs/4"))
                .andExpect(flash().attribute("flashError",
                        "Keine Berechtigung: Du darfst nur deine eigenen Blogs bearbeiten"));
    }

    @Test
    void adminDeletesAndGoesBackToTheList() throws Exception {
        mockMvc.perform(post("/blogs/3/delete").with(TestUsers.login("alice", "admin", "author")).with(csrf()))
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("flashSuccess", "Blog gelöscht."));

        verify(blogApiClient).delete(3);
    }

    @Test
    void deletingAVanishedBlogSaysSo() throws Exception {
        doThrow(new BlogNotFoundException("weg")).when(blogApiClient).delete(9);

        mockMvc.perform(post("/blogs/9/delete").with(TestUsers.login("alice", "admin")).with(csrf()))
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("flashError", "Diesen Blog gibt es nicht mehr."));
    }

    @Test
    void flashMessageIsShownOnTheNextPage() throws Exception {
        when(blogApiClient.get(3)).thenReturn(BOBS_BLOG);

        mockMvc.perform(get("/blogs/3").flashAttr("flashSuccess", "Änderungen gespeichert."))
                .andExpect(content().string(containsString("Änderungen gespeichert.")));
    }

    @Test
    void authorSeesEditOnlyOnOwnBlogAndNeverDelete() throws Exception {
        when(blogApiClient.get(3)).thenReturn(BOBS_BLOG);
        when(blogApiClient.get(4)).thenReturn(ALICES_BLOG);

        mockMvc.perform(get("/blogs/3").with(TestUsers.login("bob", "author")))
                .andExpect(content().string(allOf(
                        containsString("href=\"/blogs/3/edit\""),
                        not(containsString("Löschen")))));
        mockMvc.perform(get("/blogs/4").with(TestUsers.login("bob", "author")))
                .andExpect(content().string(allOf(
                        not(containsString("/blogs/4/edit")),
                        not(containsString("Löschen")))));
    }

    @Test
    void adminSeesEditAndDeleteWithConfirmation() throws Exception {
        when(blogApiClient.get(3)).thenReturn(BOBS_BLOG);

        mockMvc.perform(get("/blogs/3").with(TestUsers.login("alice", "admin", "author")))
                .andExpect(content().string(allOf(
                        containsString("href=\"/blogs/3/edit\""),
                        containsString("action=\"/blogs/3/delete\""),
                        containsString("hx-confirm=\"Blog „Bobs Blog“ wirklich löschen?\""))));
    }

    @Test
    void anonymousVisitorSeesNoWriteButtons() throws Exception {
        when(blogApiClient.get(3)).thenReturn(BOBS_BLOG);
        when(blogApiClient.search(any(), any(), anyInt(), anyInt()))
                .thenReturn(new BlogPage(List.of(), new BlogPage.PageMeta(0, 0, 0, 10, 0)));

        mockMvc.perform(get("/blogs/3"))
                .andExpect(content().string(allOf(not(containsString("Bearbeiten")), not(containsString("Löschen")))));
        mockMvc.perform(get("/"))
                .andExpect(content().string(not(containsString("Neuer Blog"))));
    }

    @Test
    void newButtonOnlyForAuthorsAndAdmins() throws Exception {
        when(blogApiClient.search(any(), any(), anyInt(), anyInt()))
                .thenReturn(new BlogPage(List.of(), new BlogPage.PageMeta(0, 0, 0, 10, 0)));

        mockMvc.perform(get("/").with(TestUsers.login("bob", "author")))
                .andExpect(content().string(containsString("href=\"/blogs/new\"")));
        mockMvc.perform(get("/").with(TestUsers.login("reader", "reader")))
                .andExpect(content().string(not(containsString("href=\"/blogs/new\""))));
    }
}
