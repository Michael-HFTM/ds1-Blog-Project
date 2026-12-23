package ch.diamondh3art.blogui.boundary;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * A user logged in over Keycloak, as KeycloakOidcUserService builds it: name from
 * {@code preferred_username}, realm roles as {@code ROLE_*}.
 */
final class TestUsers {

    private TestUsers() {
    }

    static RequestPostProcessor login(String username, String... roles) {
        List<GrantedAuthority> authorities = Arrays.stream(roles)
                .<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
        OidcIdToken idToken = new OidcIdToken("id-token", Instant.now(), Instant.now().plusSeconds(300),
                Map.of("sub", "id-of-" + username, "preferred_username", username));
        return SecurityMockMvcRequestPostProcessors.oidcLogin()
                .oidcUser(new DefaultOidcUser(authorities, idToken, "preferred_username"));
    }
}
