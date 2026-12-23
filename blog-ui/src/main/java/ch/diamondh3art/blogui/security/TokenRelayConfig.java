package ch.diamondh3art.blogui.security;

import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.client.web.client.OAuth2ClientHttpRequestInterceptor;

/**
 * Token relay: every call of the {@code RestClient} to the backend carries the access token of
 * the logged-in user as {@code Authorization: Bearer}. For an anonymous visitor no client
 * registration is resolved, the interceptor then leaves the request alone and it goes out without
 * token, which is all reading needs.
 */
@Configuration
public class TokenRelayConfig {

    @Bean
    RestClientCustomizer tokenRelay(OAuth2AuthorizedClientManager authorizedClientManager,
                                    OAuth2AuthorizedClientRepository authorizedClientRepository) {
        OAuth2ClientHttpRequestInterceptor interceptor = new OAuth2ClientHttpRequestInterceptor(authorizedClientManager);
        interceptor.setClientRegistrationIdResolver(request -> registrationIdOfCurrentUser());
        // a 401 with "invalid_token" from the backend throws the stored token away
        interceptor.setAuthorizationFailureHandler(
                OAuth2ClientHttpRequestInterceptor.authorizationFailureHandler(authorizedClientRepository));
        return restClientBuilder -> restClientBuilder.requestInterceptor(interceptor);
    }

    private static String registrationIdOfCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof OAuth2AuthenticationToken oauth2Authentication) {
            return oauth2Authentication.getAuthorizedClientRegistrationId();
        }
        return null;
    }
}
