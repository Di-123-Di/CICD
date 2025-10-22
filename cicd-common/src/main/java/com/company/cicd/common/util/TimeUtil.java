package com.company.cicd.common.util;

import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Utility class for consistent timezone handling across the CI/CD system.
 * All timestamps should use UTC timezone for consistency.
 */
public class TimeUtil {
    
    /**
     * Get current time in UTC timezone.
     * This method should be used instead of LocalDateTime.now() to ensure
     * all timestamps are consistently in UTC.
     * 
     * @return current time in UTC
     */
    public static LocalDateTime now() {
        return LocalDateTime.now(ZoneId.of("UTC"));
    }
    
    /**
     * Get current time in UTC timezone.
     * This is an alias for now() method for clarity.
     * 
     * @return current time in UTC
     */
    public static LocalDateTime utcNow() {
        return now();
    }
}
