package ch.diamondh3art.blogui.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

/**
 * The backend's rules, repeated to decide which buttons the UI shows: create as author or admin,
 * edit own blogs (admin: all), delete only as admin. Only cosmetics, the backend checks every
 * write itself; a button shown by mistake ends in a 403 from there.
 */
public final class BlogPermissions {

    private BlogPermissions() {
    }

    public static boolean canCreate(Authentication authentication) {
        return hasRole(authentication, KeycloakRoles.AUTHOR) || hasRole(authentication, KeycloakRoles.ADMIN);
    }

    /** @param author owner of the blog, null for a blog without owner (only an admin may edit it) */
    public static boolean canEdit(Authentication authentication, String author) {
        if (hasRole(authentication, KeycloakRoles.ADMIN)) {
            return true;
        }
        return hasRole(authentication, KeycloakRoles.AUTHOR) && author != null
                && author.equals(authentication.getName());
    }

    public static boolean canDelete(Authentication authentication) {
        return hasRole(authentication, KeycloakRoles.ADMIN);
    }

    private static boolean hasRole(Authentication authentication, String role) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return false;
        }
        String authority = "ROLE_" + role;
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(authority::equals);
    }
}
