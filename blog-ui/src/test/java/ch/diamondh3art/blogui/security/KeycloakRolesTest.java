package ch.diamondh3art.blogui.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class KeycloakRolesTest {

    @Test
    void blogRolesBecomeAuthoritiesKeycloakRolesAreLeftOut() {
        Map<String, Object> claims = Map.of("realm_access", Map.of("roles",
                List.of("offline_access", "author", "admin", "default-roles-blog", "uma_authorization")));

        assertThat(KeycloakRoles.authoritiesFrom(claims))
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_admin", "ROLE_author");
    }

    @Test
    void missingOrMalformedClaimGivesNoRoles() {
        assertThat(KeycloakRoles.authoritiesFrom(Map.of())).isEmpty();
        assertThat(KeycloakRoles.authoritiesFrom(Map.of("realm_access", "admin"))).isEmpty();
        assertThat(KeycloakRoles.authoritiesFrom(Map.of("realm_access", Map.of("roles", "admin")))).isEmpty();
    }
}
