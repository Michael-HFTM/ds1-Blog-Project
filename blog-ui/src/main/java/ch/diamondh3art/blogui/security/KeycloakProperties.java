package ch.diamondh3art.blogui.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Connection to the Keycloak realm, under {@code blog.keycloak.*}.
 *
 * @param issuer       realm URL, the same the backend trusts ({@code quarkus.oidc.auth-server-url}),
 *                     so the relayed access token carries an issuer the backend accepts. Browser and
 *                     container must both reach it under this name (hosts entry {@code keycloak}).
 * @param clientId     confidential client of the UI in the realm
 * @param clientSecret secret of that client, from the {@code .env} or the environment
 */
@ConfigurationProperties(prefix = "blog.keycloak")
public record KeycloakProperties(String issuer, String clientId, String clientSecret) {

    public String endpoint(String path) {
        return issuer + "/protocol/openid-connect/" + path;
    }
}
