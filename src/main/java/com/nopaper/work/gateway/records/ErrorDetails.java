/**
 * @package com.nopaper.work.gateway.records -> gateway
 * @author saikatbarman
 * @date 2025 02-Aug-2025 2:06:08 am
 * @git 
 */
package com.nopaper.work.gateway.records;

/**
 * 
 */
//Details for any errors
public record ErrorDetails(
		String code, 
		String message) {
}