package com.monitoring.model;

import lombok.Data;

@Data
public class MonitorCheckResult {
    private final boolean success;
    private final boolean dataExists;
    private final String errorMessage;
    private final long executionTime;
    private final boolean timeout;

    public static MonitorCheckResult success(boolean dataExists, long executionTime) {
        return new MonitorCheckResult(true, dataExists, null, executionTime, false);
    }

    public static MonitorCheckResult error(String errorMessage, long executionTime) {
        return new MonitorCheckResult(false, true, errorMessage, executionTime, false);
    }

    public static MonitorCheckResult timeout(long executionTime) {
        return new MonitorCheckResult(false, false, "Timeout exceeded", executionTime, true);
    }
}