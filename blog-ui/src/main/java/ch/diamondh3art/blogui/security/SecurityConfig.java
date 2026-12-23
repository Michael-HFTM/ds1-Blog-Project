package ch.diamondh3art.blogui.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.client.oidc.web.logout.OidcClientInitiatedLogoutSuccessHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Login over Keycloak (OIDC authorization code flow), logout at Keycloak too.
 * <p>
 * Reading is public like the API: every GET except the two form pages. The forms and every
 * POST need a login. Which user may do what (own blogs only, delete only as admin) stays the
 * backend's decision; the UI only hides what would fail anyway.
 * <p>
 * CSRF protection stays on. Forms rendered with {@code th:action} carry the token as hidden
 * field, htmx requests send it as header, see layout.html.
 */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, KeycloakOidcUserService oidcUserService,
                                            ClientRegistrationRepository clientRegistrationRepository) throws Exception {
        http.authorizeHttpRequests(requests -> requests
                        // order matters: "/blogs/new" would also match a GET pattern below
                        .requestMatchers("/blogs/new", "/blogs/*/edit").authenticated()
                        .requestMatchers(HttpMethod.GET, "/**").permitAll()
                        // Spring Boot renders error pages for every method under /error
                        .requestMatchers("/error").permitAll()
                        .anyRequest().authenticated())
                .oauth2Login(login -> login
                        .userInfoEndpoint(userInfo -> userInfo.oidcUserService(oidcUserService)))
                .logout(logout -> logout
                        .logoutSuccessHandler(keycloakLogout(clientRegistrationRepository)));
        return http.build();
    }

    /** Ends the Keycloak session as well, otherwise the next login would happen silently. */
    private static OidcClientInitiatedLogoutSuccessHandler keycloakLogout(
            ClientRegistrationRepository clientRegistrationRepository) {
        OidcClientInitiatedLogoutSuccessHandler logoutSuccessHandler =
                new OidcClientInitiatedLogoutSuccessHandler(clientRegistrationRepository);
        // must be registered as post logout redirect URI of the client blog-ui
        logoutSuccessHandler.setPostLogoutRedirectUri("{baseUrl}/");
        return logoutSuccessHandler;
    }
}
