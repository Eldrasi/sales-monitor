package com.monitoring.service;

import com.monitoring.config.DataSourceRouting;
import com.monitoring.model.MonitorCheckResult;
import com.monitoring.model.MonitorConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.*;

@Slf4j
@Service
public class DatabaseService {

    private final Map<String, JdbcTemplate> jdbcTemplates;
    private final ExecutorService timeoutExecutor = Executors.newCachedThreadPool();

    public DatabaseService(@Qualifier("jdbcTemplates") Map<String, JdbcTemplate> jdbcTemplates) {
        this.jdbcTemplates = jdbcTemplates;
    }

    public MonitorCheckResult checkMonitorWithTimeout(MonitorConfig.MonitorSettings monitorSettings) {
        long startTime = System.currentTimeMillis();
        long timeoutMillis = monitorSettings.getTimeoutMillis();
        String monitorName = monitorSettings.getName();

        log.info("Запуск монитора '{}' с таймаутом {} мс", monitorName, timeoutMillis);

        Future<MonitorCheckResult> future = timeoutExecutor.submit(() ->
                checkMonitorInternal(monitorSettings, startTime)
        );

        try {
            MonitorCheckResult result = future.get(timeoutMillis, TimeUnit.MILLISECONDS);
            long totalTime = System.currentTimeMillis() - startTime;

            if (result.isTimeout()) {
                log.error("Монитор '{}' превысил таймаут: {} мс > {} мс",
                        monitorName, totalTime, timeoutMillis);
            }

            return result;

        } catch (TimeoutException e) {
            future.cancel(true);
            long executionTime = System.currentTimeMillis() - startTime;

            log.error("ТАЙМАУТ монитора '{}': {} мс > {} мс",
                    monitorName, executionTime, timeoutMillis);

            return MonitorCheckResult.timeout(executionTime);

        } catch (InterruptedException e) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            long executionTime = System.currentTimeMillis() - startTime;

            log.error("Монитор '{}' прерван: {}", monitorName, e.getMessage());

            return MonitorCheckResult.error("Monitor interrupted", executionTime);

        } catch (ExecutionException e) {
            long executionTime = System.currentTimeMillis() - startTime;

            log.error("Ошибка выполнения монитора '{}': {}", monitorName, e.getCause().getMessage());

            return MonitorCheckResult.error(e.getCause().getMessage(), executionTime);
        }
    }

    private MonitorCheckResult checkMonitorInternal(MonitorConfig.MonitorSettings monitorSettings, long startTime) {
        String datasourceName = monitorSettings.getDbRef();
        String monitorName = monitorSettings.getName();
        String sql = monitorSettings.getSql();

        JdbcTemplate jdbcTemplate = jdbcTemplates.get(datasourceName);

        if (jdbcTemplate == null) {
            String errorMsg = String.format("БД '%s' не найдена", datasourceName);
            log.error(errorMsg);
            return MonitorCheckResult.error(errorMsg, System.currentTimeMillis() - startTime);
        }

        try {
            log.info("Выполнение SQL для монитора '{}' в БД '{}'", monitorName, datasourceName);

            DataSourceRouting.setDataSource(datasourceName);

            if (Thread.currentThread().isInterrupted()) {
                throw new InterruptedException("Monitor execution interrupted");
            }

            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM (" + sql + ") as subquery",
                    Integer.class
            );

            boolean hasData = count != null && count > 0;
            long executionTime = System.currentTimeMillis() - startTime;

            log.info("Монитор '{}': найдено {} записей за {} мс", monitorName, count, executionTime);

            return MonitorCheckResult.success(hasData, executionTime);

        } catch (Exception e) {
            long executionTime = System.currentTimeMillis() - startTime;
            String errorMsg = String.format("Ошибка в мониторе '%s': %s", monitorName, e.getMessage());

            log.error(errorMsg);
            return MonitorCheckResult.error(errorMsg, executionTime);

        } finally {
            DataSourceRouting.clearDataSource();
        }
    }

    public Map<String, Boolean> checkDataSourcesHealth() {
        return jdbcTemplates.entrySet().stream()
                .collect(java.util.stream.Collectors.toMap(
                        Map.Entry::getKey,
                        entry -> {
                            try {
                                DataSourceRouting.setDataSource(entry.getKey());
                                entry.getValue().queryForObject("SELECT 1", Integer.class);
                                log.info("БД '{}' доступна", entry.getKey());
                                return true;
                            } catch (Exception e) {
                                log.error("БД '{}' недоступна: {}", entry.getKey(), e.getMessage());
                                return false;
                            } finally {
                                DataSourceRouting.clearDataSource();
                            }
                        }
                ));
    }
}