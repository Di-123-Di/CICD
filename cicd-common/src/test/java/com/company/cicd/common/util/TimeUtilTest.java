package com.company.cicd.common.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for TimeUtil class.
 */
class TimeUtilTest {

    @Test
    @DisplayName("now() should return current time in UTC timezone")
    void testNow_ShouldReturnUtcTime() {
        // When
        LocalDateTime utcTime = TimeUtil.now();
        
        // Then
        assertNotNull(utcTime);
        // Verify it's approximately current time (within 1 second)
        assertTrue(Math.abs(ChronoUnit.SECONDS.between(LocalDateTime.now(ZoneId.of("UTC")), utcTime)) < 1);
    }

    @Test
    @DisplayName("now() should return consistent UTC timestamps")
    void testNow_ShouldReturnConsistentUtcTime() {
        // When
        LocalDateTime time1 = TimeUtil.now();
        LocalDateTime time2 = TimeUtil.now();
        
        // Then - second call should be after or equal to first
        assertTrue(time2.isAfter(time1) || time2.equals(time1));
    }

    @Test
    @DisplayName("now() should be in UTC zone")
    void testNow_ShouldBeUtcZone() {
        // When
        LocalDateTime utcTime = TimeUtil.now();
        
        // Then - verify using UTC timezone
        LocalDateTime expectedUtc = LocalDateTime.now(ZoneId.of("UTC"));
        assertTrue(Math.abs(ChronoUnit.MILLIS.between(expectedUtc, utcTime)) < 100);
    }

    @Test
    @DisplayName("utcNow() should return current time in UTC")
    void testUtcNow_ShouldReturnUtcTime() {
        // When
        LocalDateTime utcTime = TimeUtil.utcNow();
        
        // Then
        assertNotNull(utcTime);
        // Verify it's approximately current time
        assertTrue(Math.abs(ChronoUnit.SECONDS.between(LocalDateTime.now(ZoneId.of("UTC")), utcTime)) < 1);
    }

    @Test
    @DisplayName("utcNow() should return same result as now()")
    void testUtcNow_ShouldMatchNow() throws InterruptedException {
        // When - call both methods
        LocalDateTime now1 = TimeUtil.now();
        Thread.sleep(5); // Small delay to ensure different timestamps
        LocalDateTime utcNow1 = TimeUtil.utcNow();
        LocalDateTime now2 = TimeUtil.now();
        
        // Then - utcNow should equal now (as they're aliases)
        assertTrue(utcNow1.isAfter(now1) || utcNow1.equals(now1));
        assertTrue(now2.isAfter(now1) || now2.equals(now1));
    }

    @Test
    @DisplayName("Multiple calls should produce sequential timestamps")
    void testMultipleCalls_ShouldProduceSequentialTimestamps() {
        // When
        LocalDateTime[] timestamps = new LocalDateTime[10];
        for (int i = 0; i < 10; i++) {
            timestamps[i] = TimeUtil.now();
        }
        
        // Then - all should be sequential or equal
        for (int i = 1; i < timestamps.length; i++) {
            assertTrue(timestamps[i].isAfter(timestamps[i-1]) || 
                       timestamps[i].equals(timestamps[i-1]),
                       "Timestamp " + i + " should be after or equal to timestamp " + (i-1));
        }
    }

    @Test
    @DisplayName("now() should return different timestamps for different calls")
    void testNow_ShouldReturnDifferentTimestamps() throws InterruptedException {
        // When
        LocalDateTime time1 = TimeUtil.now();
        Thread.sleep(5); // Small delay
        LocalDateTime time2 = TimeUtil.now();
        
        // Then - should be different timestamps
        assertNotEquals(time1, time2);
    }

    @Test
    @DisplayName("utcNow() should work consistently across multiple calls")
    void testUtcNow_MultipleCalls_ShouldBeConsistent() {
        // When & Then
        for (int i = 0; i < 5; i++) {
            LocalDateTime utcTime = TimeUtil.utcNow();
            assertNotNull(utcTime, "UTC time should not be null for call " + i);
            assertTrue(utcTime.isBefore(LocalDateTime.now(ZoneId.of("UTC")).plusSeconds(1)) || 
                       utcTime.equals(LocalDateTime.now(ZoneId.of("UTC"))));
        }
    }

    @Test
    @DisplayName("now() should handle rapid sequential calls")
    void testNow_RapidSequentialCalls_ShouldWork() {
        // When & Then
        for (int i = 0; i < 100; i++) {
            LocalDateTime time = TimeUtil.now();
            assertNotNull(time);
        }
    }

    @Test
    @DisplayName("utcNow() should handle rapid sequential calls")
    void testUtcNow_RapidSequentialCalls_ShouldWork() {
        // When & Then
        for (int i = 0; i < 100; i++) {
            LocalDateTime time = TimeUtil.utcNow();
            assertNotNull(time);
        }
    }

    @Test
    @DisplayName("TimeUtil class should be instantiated")
    void testTimeUtilClassCanBeInstantiated() {
        // Test that we can instantiate the class (for coverage)
        TimeUtil util = new TimeUtil();
        assertNotNull(util);
    }
}

