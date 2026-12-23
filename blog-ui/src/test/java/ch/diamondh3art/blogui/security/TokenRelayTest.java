package ch.diamondh3art.blogui.security;

import ch.diamondh3art.blogui.BlogUiProperties;
import ch.diamondh3art.blogui.control.BlogApiClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.restclient.test.autoconfigure.RestClientTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * The client together with the token relay: anonymous requests go out without token, those of a
 * logged-in user carry the user's access token.
 */
@RestClientTest(components = {BlogApiClient.class, TokenRelayConfig.class, KeycloakClientConfig.class},
        properties = "blog.backend-url=http://backend.test")
@EnableConfigurationProperties(BlogUiProperties.class)
class TokenRelayTest {

    private static final String EMPTY_PAGE = """
            { "data": [], "meta": { "totalCount": 0, "pageCount": 0, "page": 0, "size": 10, "count": 0 } }
            """;

    @Autowired
    BlogApiClient blogApiClient;
    @Autowired
    MockRestServiceServer backend;
    @Autowired
    ClientRegistrationRepository clientRegistrationRepository;
    @Autowired
    OAuth2AuthorizedClientService authorizedClientService;

    @BeforeEach
    void bindServletRequest() {
        // the authorized client manager looks up the current request, as it would in a controller
        RequestContextHolder.setRequestAttributes(
                new ServletRequestAttributes(new MockHttpServletRequest(), new MockHttpServletResponse()));
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void anonymousRequestHasNoToken() {
        backend.expect(requestTo("http://backend.test/blogs?page=0&size=10"))
                .andExpect(headerDoesNotExist(HttpHeaders.AUTHORIZATION))
                .andRespond(withSuccess(EMPTY_PAGE, MediaType.APPLICATION_JSON));

        blogApiClient.search(null, null, 0, 10);

        backend.verify();
    }

    @Test
    void loggedInUserRelaysTheAccessToken() {
        // Arrange: bob is logged in and his tokens are stored, as after the OIDC login
        OAuth2User bob = new DefaultOAuth2User(Set.of(new SimpleGrantedAuthority("ROLE_author")),
                Map.of("preferred_username", "bob"), "preferred_username");
        OAuth2AuthenticationToken authentication = new OAuth2AuthenticationToken(bob, bob.getAuthorities(),
                KeycloakClientConfig.REGISTRATION_ID);
        SecurityContextHolder.getContext().setAuthentication(authentication);
        OAuth2AccessToken accessToken = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER,
                "access-token-of-bob", Instant.now(), Instant.now().plusSeconds(300), Set.of("openid"));
        authorizedClientService.saveAuthorizedClient(new OAuth2AuthorizedClient(
                clientRegistrationRepository.findByRegistrationId(KeycloakClientConfig.REGISTRATION_ID),
                "bob", accessToken), authentication);

        backend.expect(requestTo("http://backend.test/blogs/3"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer access-token-of-bob"))
                .andRespond(withSuccess("""
                        { "id": 3, "title": "T", "content": "C", "author": "bob" }
                        """, MediaType.APPLICATION_JSON));

        // Act
        blogApiClient.delete(3);

        // Assert
        backend.verify();
    }
}
