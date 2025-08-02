/**
 * @package com.nopaper.work.gateway.configurations -> gateway
 * @author saikatbarman
 * @date 2025 02-Aug-2025 12:43:28 am
 * @git 
 */
package com.nopaper.work.gateway.configurations;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.cloud.gateway.filter.FilterDefinition;
import org.springframework.cloud.gateway.handler.predicate.PredicateDefinition;
import org.springframework.cloud.gateway.route.RouteDefinition;
import org.springframework.cloud.gateway.route.RouteDefinitionLocator;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nopaper.work.gateway.entity.Routes;
import com.nopaper.work.gateway.services.RouteServices;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono; // Import Mono

/**
 * Dynamically loads route definitions from the database via the RouteService.
 * This class is the core of the dynamic routing functionality.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class DynamicRouteLocator implements RouteDefinitionLocator {

    private final RouteServices routeService;
    private final ObjectMapper objectMapper;

    @Override
    public Flux<RouteDefinition> getRouteDefinitions() {
        return routeService.getActiveRoutes()
                .filter(Routes::isEnabled)
                // flatMap now correctly receives a Publisher (Mono) from the method.
                .flatMap(this::toRouteDefinition);
    }

    /**
     * Converts a single Routes entity from the database into a reactive RouteDefinition
     * that Spring Cloud Gateway can understand.
     *
     * @param route The Routes entity from the database.
     * @return A Mono emitting the RouteDefinition on success, or an empty Mono on failure.
     */
    private Mono<RouteDefinition> toRouteDefinition(Routes route) {
        try {
            RouteDefinition routeDefinition = new RouteDefinition();
            routeDefinition.setId(route.getRouteId());
            routeDefinition.setUri(new URI(route.getUri()));

            // Add the encryption key to the route's metadata for later retrieval in filters
            if (StringUtils.hasText(route.getEncryptionKey())) {
                 routeDefinition.getMetadata().put("encryption_key", route.getEncryptionKey());
            }

            // Parse predicates (e.g., Path, Method) from the JSON string
            List<PredicateDefinition> predicates = objectMapper.readValue(route.getPredicates(), new TypeReference<>() {});
            routeDefinition.setPredicates(predicates);

            // Parse filters and dynamically add the rate limiter if configured
            List<FilterDefinition> filters = new ArrayList<>();
            if (StringUtils.hasText(route.getFilters())) {
                filters.addAll(objectMapper.readValue(route.getFilters(), new TypeReference<>() {}));
            }

            if (route.getRateLimitReplenishRate() != null && route.getRateLimitBurstCapacity() != null) {
                FilterDefinition rateLimiterFilter = new FilterDefinition("RequestRateLimiter");
                rateLimiterFilter.setArgs(Map.of(
                        "key-resolver", "#{@ipKeyResolver}",
                        "redis-rate-limiter.replenishRate", String.valueOf(route.getRateLimitReplenishRate()),
                        "redis-rate-limiter.burstCapacity", String.valueOf(route.getRateLimitBurstCapacity())
                ));
                filters.add(rateLimiterFilter);
            }

            routeDefinition.setFilters(filters);
            log.info("Loaded route [{}]: {}", route.getRouteId(), routeDefinition);
            
            // **THE FIX**: Return the created definition inside a Mono.
            return Mono.just(routeDefinition);
        } catch (Exception e) {
            log.error("Error creating route definition for route: {}. Skipping...", route.getRouteId(), e);
            
            // **THE FIX**: Return an empty Mono to skip this route and continue with others.
            return Mono.empty();
        }
    }
}