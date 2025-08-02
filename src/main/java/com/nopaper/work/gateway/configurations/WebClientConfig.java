/**
 * @package com.nopaper.work.gateway.configurations -> gateway
 * @author saikatbarman
 * @date 2025 02-Aug-2025 1:57:25 am
 * @git 
 */
package com.nopaper.work.gateway.configurations;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * 
 */

@Configuration
public class WebClientConfig {
	@Bean
	@Qualifier("externalAuthWebClient")
	public WebClient externalAuthWebClient() {
		return WebClient.builder().build();
	}
}