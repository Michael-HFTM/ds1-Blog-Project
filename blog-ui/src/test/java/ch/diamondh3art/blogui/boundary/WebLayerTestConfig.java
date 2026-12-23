package ch.diamondh3art.blogui.boundary;

import ch.diamondh3art.blogui.BlogUiProperties;
import ch.diamondh3art.blogui.security.KeycloakClientConfig;
import ch.diamondh3art.blogui.security.KeycloakOidcUserService;
import ch.diamondh3art.blogui.security.SecurityConfig;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;

/**
 * What a {@code @WebMvcTest} of the UI needs besides the controller: the real security chain
 * with the Keycloak registration (no network, see KeycloakClientConfig) and the own properties.
 */
@Import({SecurityConfig.class, KeycloakClientConfig.class, KeycloakOidcUserService.class})
@EnableConfigurationProperties(BlogUiProperties.class)
class WebLayerTestConfig {
}
