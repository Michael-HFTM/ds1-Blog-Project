package ch.diamondh3art.blogui.boundary;

import ch.diamondh3art.blogui.control.BlogApiClient;
import ch.diamondh3art.blogui.control.BlogPage;
import ch.diamondh3art.blogui.security.KeycloakClientConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Login state in the header, access protection and logout at Keycloak. */
@WebMvcTest(BlogController.class)
@Import(WebLayerTestConfig.class)
class SecurityTest {

    @Autowired
    MockMvc mockMvc;
    @Autowired
    ClientRegistrationRepository clientRegistrationRepository;

    @MockitoBean
    BlogApiClient blogApiClient;

    @BeforeEach
    void emptyList() {
        when(blogApiClient.search(any(), any(), anyInt(), anyInt()))
                .thenReturn(new BlogPage(List.of(), new BlogPage.PageMeta(0, 0, 0, 10, 0)));
    }

    @Test
    void anonymousVisitorReadsAndSeesTheLoginLink() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("href=\"/oauth2/authorization/keycloak\""),
                        not(containsString("Abmelden")),
                        // no session token for readers
                        not(containsString("name=\"_csrf\"")))));
    }

    @Test
    void loggedInUserSeesNameLogoutAndCsrfToken() throws Exception {
        mockMvc.perform(get("/").with(TestUsers.login("bob", "author")))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString(">bob<"),
                        containsString("Abmelden"),
                        containsString("<meta name=\"_csrf\""),
                        not(containsString("href=\"/oauth2/authorization/keycloak\"")))));
    }

    @Test
    void formPagesAndWritesNeedALogin() throws Exception {
        mockMvc.perform(get("/blogs/new"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/oauth2/authorization/keycloak"));
        mockMvc.perform(get("/blogs/3/edit"))
                .andExpect(redirectedUrl("/oauth2/authorization/keycloak"));
        mockMvc.perform(post("/blogs/3/delete").with(csrf()))
                .andExpect(redirectedUrl("/oauth2/authorization/keycloak"));
    }

    @Test
    void postWithoutCsrfTokenIsRejected() throws Exception {
        mockMvc.perform(post("/blogs/3/delete").with(oidcLogin().clientRegistration(keycloak())))
                .andExpect(status().isForbidden());
    }

    @Test
    void logoutEndsTheKeycloakSessionToo() throws Exception {
        mockMvc.perform(post("/logout").with(csrf()).with(oidcLogin().clientRegistration(keycloak())))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("http://keycloak:8180/realms/blog/protocol/openid-connect/logout"
                        + "?id_token_hint=id-token&post_logout_redirect_uri=http://localhost/"));
    }

    private ClientRegistration keycloak() {
        return clientRegistrationRepository.findByRegistrationId(KeycloakClientConfig.REGISTRATION_ID);
    }
}
