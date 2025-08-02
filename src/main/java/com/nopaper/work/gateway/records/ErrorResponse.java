/**
 * @package com.nopaper.work.gateway.records -> gateway
 * @author saikatbarman
 * @date 2025 02-Aug-2025 2:06:20 am
 * @git 
 */
package com.nopaper.work.gateway.records;

import java.time.LocalDateTime;

/**
 * 
 */

public record ErrorResponse(
		LocalDateTime timestamp, 
		String path, 
		int httpStatus, 
		String errorCode, 
		String message) {
}
