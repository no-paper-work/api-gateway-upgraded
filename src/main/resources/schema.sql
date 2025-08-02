-- Main table for dynamic route definitions
CREATE TABLE routes (
    id SERIAL PRIMARY KEY,
    route_id VARCHAR(255) NOT NULL UNIQUE,
    uri VARCHAR(255) NOT NULL,
    predicates TEXT NOT NULL,
    filters TEXT,
    rate_limit_replenish_rate INT,
    rate_limit_burst_capacity INT,
    encryption_key VARCHAR(255),
    enabled BOOLEAN DEFAULT true
);

-- Table for storing blacklisted IP addresses
CREATE TABLE ip_blacklist (
    id SERIAL PRIMARY KEY,
    ip_address VARCHAR(45) NOT NULL UNIQUE,
    reason TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- Table for persistent request logging
CREATE TABLE request_logs (
    id SERIAL PRIMARY KEY,
    request_id VARCHAR(255),
    trace_id VARCHAR(255),
    http_method VARCHAR(10),
    uri TEXT,
    status_code INT,
    client_ip VARCHAR(45),
    request_headers TEXT,
    response_headers TEXT,
    duration_ms BIGINT,
    timestamp TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- Sample Data --
INSERT INTO routes (route_id, uri, predicates, filters, rate_limit_replenish_rate, rate_limit_burst_capacity, encryption_key) VALUES
('product-service-route', 'lb://product-service', '[{"name": "Path", "args": {"_genkey_0": "/products/**"}}]', '[{"name": "StripPrefix", "args": {"_genkey_0": "1"}}, {"name": "CircuitBreaker", "args": {"name": "defaultCircuitBreaker", "fallbackUri": "forward:/service-fallback"}}]', 20, 40, 'secret-key-for-products');

INSERT INTO routes (route_id, uri, predicates, filters) VALUES
('order-service-route', 'lb://order-service', '[{"name": "Path", "args": {"_genkey_0": "/orders/**"}}]', '[{"name": "StripPrefix", "args": {"_genkey_0": "1"}}]');

INSERT INTO ip_blacklist (ip_address, reason) VALUES
('192.168.1.101', 'Blocked for testing');