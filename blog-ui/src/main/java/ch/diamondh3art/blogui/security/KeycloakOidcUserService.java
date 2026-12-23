package ch.diamondh3art.blogui.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Loads the logged-in user like Spring's {@link OidcUserService} and adds the realm roles.
 * <p>
 * Keycloak writes {@code realm_access.roles} only into the access token, not into the ID token
 * Spring builds the user from. So the access token is decoded here, with signature and issuer
 * checked against the realm's keys. The roles only decide what the UI shows; the backend checks
 * the same token again for every write.
 */
@Component
public class KeycloakOidcUserService implements OAuth2UserService<OidcUserRequest, OidcUser> {

    private final OidcUserService delegate = new OidcUserService();
    private final JwtDecoder accessTokenDecoder;

    public KeycloakOidcUserService(KeycloakProperties keycloak) {
        NimbusJwtDecoder jwtDecoder = NimbusJwtDecoder.withJwkSetUri(keycloak.endpoint("certs")).build();
        jwtDecoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(keycloak.issuer()));
        this.accessTokenDecoder = jwtDecoder;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {
        OidcUser oidcUser = delegate.loadUser(userRequest);
        Jwt accessToken = decode(userRequest.getAccessToken().getTokenValue());

        Set<GrantedAuthority> authorities = new LinkedHashSet<>(oidcUser.getAuthorities());
        authorities.addAll(KeycloakRoles.authoritiesFrom(accessToken.getClaims()));

        String userNameAttribute = userRequest.getClientRegistration().getProviderDetails()
                .getUserInfoEndpoint().getUserNameAttributeName();
        return new DefaultOidcUser(authorities, oidcUser.getIdToken(), oidcUser.getUserInfo(), userNameAttribute);
    }

    private Jwt decode(String tokenValue) {
        try {
            return accessTokenDecoder.decode(tokenValue);
        } catch (JwtException invalidToken) {
            throw new OAuth2AuthenticationException(
                    new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN, "Access token not readable", null), invalidToken);
        }
    }
}
