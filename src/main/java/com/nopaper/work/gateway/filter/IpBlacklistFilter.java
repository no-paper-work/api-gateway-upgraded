/**
 * @package com.nopaper.work.gateway.configurations -> gateway
 * @author saikatbarman
 * @date 2025 02-Aug-2025 1:11:18 am
 * @git 
 */
package com.nopaper.work.gateway.filter;

import com.nopaper.work.gateway.services.SecurityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import java.util.Objects;

/**
 * A global filter that runs first to check if an incoming request's IP address
 * is blacklisted. It uses the SecurityService, which leverages a Redis cache
 * to avoid hitting the database on every request.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class IpBlacklistFilter implements GlobalFilter, Ordered {

    private final SecurityService securityService;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String clientIp = Objects.requireNonNull(exchange.getRequest().getRemoteAddress()).getAddress().getHostAddress();

        // Check if the IP is blacklisted. This call is cached.
        return securityService.isIpBlacklisted(clientIp)
            .flatMap(isBlacklisted -> {
                if (Boolean.TRUE.equals(isBlacklisted)) {
                    log.warn("Blocked request from blacklisted IP: {}", clientIp);
                    exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
                    return exchange.getResponse().setComplete();
                }
                // If not blacklisted, proceed to the next filter in the chain.
                return chain.filter(exchange);
            });
    }

    @Override
    public int getOrder() {
        // A very high precedence to ensure this filter runs before all others.
        return -100;
    }
}