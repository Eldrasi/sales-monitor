package com.monitoring.model;

import lombok.Data;

@Data
public class MonitorState {
    private final String monitorName;
    private boolean lastCheckPassed;
    private boolean notificationSent;
    private long lastCheckTime;
    private String lastError;
    private boolean timeout;

    public MonitorState(String monitorName) {
        this.monitorName = monitorName;
        this.lastCheckPassed = false;
        this.notificationSent = false;
        this.lastCheckTime = System.currentTimeMillis();
        this.timeout = false;
    }
}