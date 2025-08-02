/**
 * @package com.nopaper.work.gateway.records -> gateway
 * @author saikatbarman
 * @date 2025 02-Aug-2025 2:06:34 am
 * @git 
 */
package com.nopaper.work.gateway.records;

//Standard wrapper for responses sent back to the gateway
public record StandardizedResponse<T>(
		String status, 
		T data, 
		ErrorDetails error) {
}