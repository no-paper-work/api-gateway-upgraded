/**
 * @package com.nopaper.work.gateway.records -> gateway
 * @author saikatbarman
 * @date 2025 02-Aug-2025 2:06:34 am
 * @git 
 */

package com.nopaper.work.gateway.records;

//Standard wrapper for requests sent to internal services
public record StandardizedRequest<T>(
		RequestMetadata metadata, 
		T payload) {
}