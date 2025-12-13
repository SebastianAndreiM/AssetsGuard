package org.example.util;

import org.example.domain.UserPlan;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.GrantedAuthority;

import java.util.Collection;

/**
 * Maps JWT roles to UserPlan.
 * 
 * Mapping:
 * - ROLE_USER → STARTER
 * - ROLE_PRO → PROFESSIONAL
 * - ROLE_ADMIN → ENTERPRISE
 */
public class PlanMapper {
    
    private static final Logger log = LoggerFactory.getLogger(PlanMapper.class);
    
    /**
     * Maps Spring Security authorities to UserPlan.
     * 
     * @param authorities Collection of granted authorities (e.g., from SecurityContext)
     * @return The user's plan, defaults to STARTER if no match
     */
    public static UserPlan fromAuthorities(Collection<? extends GrantedAuthority> authorities) {
        if (authorities == null || authorities.isEmpty()) {
            log.warn("No authorities provided, defaulting to STARTER plan");
            return UserPlan.STARTER;
        }
        
        // Check for highest privilege first
        if (hasAuthority(authorities, "ROLE_ADMIN")) {
            log.debug("User has ROLE_ADMIN, mapping to ENTERPRISE plan");
            return UserPlan.ENTERPRISE;
        }
        
        if (hasAuthority(authorities, "ROLE_PRO")) {
            log.debug("User has ROLE_PRO, mapping to PROFESSIONAL plan");
            return UserPlan.PROFESSIONAL;
        }
        
        if (hasAuthority(authorities, "ROLE_USER")) {
            log.debug("User has ROLE_USER, mapping to STARTER plan");
            return UserPlan.STARTER;
        }
        
        // Default to STARTER if no recognized role
        log.warn("No recognized role found in authorities: {}, defaulting to STARTER plan", authorities);
        return UserPlan.STARTER;
    }
    
    /**
     * Maps a role string (from JWT claim) to UserPlan.
     * 
     * @param role Role string (e.g., "USER", "PRO", "ADMIN")
     * @return The user's plan, defaults to STARTER if no match
     */
    public static UserPlan fromRole(String role) {
        if (role == null || role.isBlank()) {
            log.warn("Null or blank role provided, defaulting to STARTER plan");
            return UserPlan.STARTER;
        }
        
        String normalizedRole = role.toUpperCase().trim();
        
        // Remove ROLE_ prefix if present
        if (normalizedRole.startsWith("ROLE_")) {
            normalizedRole = normalizedRole.substring(5);
        }
        
        return switch (normalizedRole) {
            case "ADMIN" -> UserPlan.ENTERPRISE;
            case "PRO" -> UserPlan.PROFESSIONAL;
            case "USER" -> UserPlan.STARTER;
            default -> {
                log.warn("Unknown role '{}', defaulting to STARTER plan", role);
                yield UserPlan.STARTER;
            }
        };
    }
    
    private static boolean hasAuthority(Collection<? extends GrantedAuthority> authorities, String authority) {
        return authorities.stream()
                .anyMatch(auth -> auth.getAuthority().equals(authority));
    }
}

