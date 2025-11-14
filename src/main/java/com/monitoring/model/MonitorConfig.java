package com.monitoring.model;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Data
@Component
@ConfigurationProperties(prefix = "app")
public class MonitorConfig {

    private MonitoringSettings monitoring;
    private Map<String, DatabaseConfig> databases;
    private List<MonitorSettings> monitors = new ArrayList<>();

    @Data
    public static class MonitoringSettings {
        private String webhookUrl;
        private Long defaultCheckInterval = 300000L;
    }

    @Data
    public static class DatabaseConfig {
        private String jdbcUrl  ;
        private String username;
        private String password;
        private String driverClassName;
    }

    @Data
    public static class MonitorSettings {
        private String id;
        private String name;
        private boolean enabled = true;
        private ScheduleSettings schedule;
        private String dbRef;
        private Integer minutesWindow;
        private String sql;

        @Data
        public static class ScheduleSettings {
            private String type;
            private Integer everyMinutes;
            private String expression;
        }

        public long getIntervalMillis() {
            if (schedule != null && schedule.everyMinutes != null) {
                return schedule.everyMinutes * 60 * 1000L;
            }
            return 300000L;
        }

        public long getTimeoutMillis() {
            if (minutesWindow != null) {
                return minutesWindow * 60 * 1000L;
            }
            return 30000L;
        }

        public String getCronExpression() {
            if (schedule != null && "cron".equals(schedule.type)) {
                return schedule.expression;
            }
            return null;
        }

        public boolean isFixedSchedule() {
            return schedule != null && "fixed".equals(schedule.type);
        }

        public boolean isCronSchedule() {
            return schedule != null && "cron".equals(schedule.type);
        }
    }
}