package ch.diamondh3art.blogui.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reads the realm roles from Keycloak's {@code realm_access.roles} claim. Only the roles of the
 * blog become authorities, as {@code ROLE_admin}, {@code ROLE_author} and {@code ROLE_reader};
 * Keycloak's own roles such as {@code offline_access} are left out.
 */
public final class KeycloakRoles {

    public static final String ADMIN = "admin";
    public static final String AUTHOR = "author";
    public static final String READER = "reader";

    private static final Set<String> BLOG_ROLES = Set.of(ADMIN, AUTHOR, READER);

    private KeycloakRoles() {
    }

    public static List<GrantedAuthority> authoritiesFrom(Map<String, Object> claims) {
        if (!(claims.get("realm_access") instanceof Map<?, ?> realmAccess)
                || !(realmAccess.get("roles") instanceof Collection<?> roles)) {
            return List.of();
        }
        return roles.stream()
                .map(String::valueOf)
                .filter(BLOG_ROLES::contains)
                .sorted()
                .<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
    }
}
