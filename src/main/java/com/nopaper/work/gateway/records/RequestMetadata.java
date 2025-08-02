/**
 * @package com.nopaper.work.gateway.records -> gateway
 * @author saikatbarman
 * @date 2025 02-Aug-2025 2:06:34 am
 * @git 
 */
package com.nopaper.work.gateway.records;

/**
 * 
 */

//Standard metadata for the request
public record RequestMetadata(
		String requestId, 
		String authority, // e.g., 'user', 'admin', 'partner'
		long timestamp) {
}