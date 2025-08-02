/**
 * @package com.nopaper.work.gateway.filter -> gateway
 * @author saikatbarman
 * @date 2025 02-Aug-2025 3:09:23 am
 * @git 
 */
package com.nopaper.work.gateway.filter;

import java.util.List;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * A global filter that leverages Spring Security's OAuth2 Resource Server capabilities
 * to authenticate requests. It expects a JWT in the Authorization header.
 * After successful validation, it adds user roles to the request headers for downstream services.
 */
@Component
@Slf4j
public class AuthenticationFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        // The authentication is now handled by SecurityConfig's `oauth2ResourceServer`.
        // This filter's role is to extract the authentication details post-validation
        // and enrich the request for downstream services.

        return exchange.getPrincipal()
            .cast(JwtAuthenticationToken.class)
            .flatMap(authentication -> {
                Jwt jwt = authentication.getToken();
                String userId = jwt.getSubject();
                List<String> roles = jwt.getClaimAsStringList("roles"); // Assumes roles are in a 'roles' claim

                log.info("Authentication successful for user: {}. Roles: {}", userId, roles);

                // Add user info to request headers for downstream services
                ServerWebExchange modifiedExchange = exchange.mutate()
                        .request(r -> r.header("X-User-Id", userId)
                                       .header("X-User-Roles", String.join(",", roles)))
                        .build();
                return chain.filter(modifiedExchange);
            })
            // If getPrincipal() is empty, it means the request is for a public endpoint.
            .switchIfEmpty(chain.filter(exchange));
    }

    @Override
    public int getOrder() {
        // Runs after observability but before any request body manipulation.
        return -50;
    }
}