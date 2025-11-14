package com.monitoring.service;

import com.monitoring.model.MonitorCheckResult;
import com.monitoring.model.MonitorConfig;
import com.monitoring.model.MonitorState;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class MonitoringService {

    private final DatabaseService databaseService;
    private final NotificationService notificationService;
    private final MonitorConfig monitorConfig;

    private final Map<String, MonitorState> monitorStates = new ConcurrentHashMap<>();
    private final Map<String, LocalDateTime> lastCronExecutions = new ConcurrentHashMap<>();
    private ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(5);

    @Scheduled(fixedDelay = 60000)
    public void initializeMonitors() {
        monitorConfig.getMonitors().forEach(monitor -> {
            if (monitor.isEnabled() && !monitorStates.containsKey(monitor.getId())) {
                setupMonitor(monitor);
            }
        });
    }

    private void setupMonitor(MonitorConfig.MonitorSettings monitor) {
        String monitorId = monitor.getId();

        MonitorState state = new MonitorState(monitorId);
        monitorStates.put(monitorId, state);

        if (monitor.isFixedSchedule()) {
            long interval = monitor.getIntervalMillis();
            scheduler.scheduleAtFixedRate(
                    () -> executeMonitorCheck(monitor),
                    interval,
                    interval,
                    TimeUnit.MILLISECONDS
            );

            log.info("Монитор '{}' настроен с fixed расписанием: каждые {} минут (таймаут: {} минут)",
                    monitor.getName(), monitor.getSchedule().getEveryMinutes(), monitor.getMinutesWindow());

        } else if (monitor.isCronSchedule()) {
            lastCronExecutions.put(monitorId, LocalDateTime.now());
            log.info("Монитор '{}' настроен с cron расписанием: {} (таймаут: {} минут)",
                    monitor.getName(), monitor.getSchedule().getExpression(), monitor.getMinutesWindow());
        }

        log.info("Монитор '{}' инициализирован", monitor.getName());
    }

    @Scheduled(fixedRate = 30000)
    public void checkCronMonitors() {
        monitorConfig.getMonitors().forEach(monitor -> {
            if (monitor.isEnabled() && monitor.isCronSchedule()) {
                checkAndExecuteCronMonitor(monitor);
            }
        });
    }

    private void checkAndExecuteCronMonitor(MonitorConfig.MonitorSettings monitor) {
        try {
            String cronExpression = monitor.getCronExpression();
            CronExpression parsedCron = CronExpression.parse(cronExpression);

            LocalDateTime lastExecution = lastCronExecutions.getOrDefault(
                    monitor.getId(), LocalDateTime.now().minusYears(1));
            LocalDateTime nextExecution = parsedCron.next(lastExecution);

            if (nextExecution != null &&
                    (nextExecution.isBefore(LocalDateTime.now()) ||
                            nextExecution.isEqual(LocalDateTime.now()))) {

                executeMonitorCheck(monitor);
                lastCronExecutions.put(monitor.getId(), LocalDateTime.now());
            }

        } catch (Exception e) {
            log.error("Ошибка в cron выражении монитора '{}': {}", monitor.getName(), e.getMessage());
        }
    }

    private void executeMonitorCheck(MonitorConfig.MonitorSettings monitor) {

        long startTime = System.currentTimeMillis();

        try {
            MonitorCheckResult result = databaseService.checkMonitorWithTimeout(monitor);
            MonitorState state = monitorStates.get(monitor.getId());

            if (state == null) {
                state = new MonitorState(monitor.getId());
                monitorStates.put(monitor.getId(), state);
            }

            boolean currentDataExists = result.isSuccess() && result.isDataExists();
            boolean previousDataExists = state.isLastCheckPassed();
            boolean previousNotificationSent = state.isNotificationSent();

            if (result.isTimeout()) {
                log.error("МОНИТОР '{}': ПРЕВЫШЕН ТАЙМАУТ ({} минут)! Проверка отменена",
                        monitor.getName(), monitor.getMinutesWindow());
                currentDataExists = false;
            } else if (!result.isSuccess()) {
                log.error("МОНИТОР '{}': ОШИБКА ПРОВЕРКИ - {}",
                        monitor.getName(), result.getErrorMessage());
            }

            if (!currentDataExists && previousDataExists) {
                log.info("Сработал триггер для монитора '{}'", monitor.getName());
                notificationService.sendNotification(monitor.getName(), currentDataExists, false);
                state.setNotificationSent(true);

            } else if (currentDataExists && !previousDataExists && previousNotificationSent) {
                log.info("Триггер снялся для монитора '{}'", monitor.getName());
                notificationService.sendNotification(monitor.getName(), currentDataExists, true);
                state.setNotificationSent(false);
            }

            state.setLastCheckPassed(currentDataExists);
            state.setLastCheckTime(System.currentTimeMillis());
            state.setLastError(result.getErrorMessage());
            state.setTimeout(result.isTimeout());

            long totalExecutionTime = System.currentTimeMillis() - startTime;

            if (result.isTimeout()) {
                log.warn("Монитор '{}': ТАЙМАУТ ({} мс)", monitor.getName(), totalExecutionTime);
            } else if (!result.isSuccess()) {
                log.warn("Монитор '{}': ОШИБКА ({} мс) - {}",
                        monitor.getName(), totalExecutionTime, result.getErrorMessage());
            } else {
                log.info("Монитор '{}': {} ({} мс)",
                        monitor.getName(), currentDataExists ? "ДАННЫЕ ЕСТЬ" : "ДАННЫХ НЕТ", totalExecutionTime);
            }

        } catch (Exception e) {
            log.error("Критическая ошибка монитора '{}': {}", monitor.getName(), e.getMessage());
        }
    }

    public void forceCheck(String monitorId) {
        MonitorConfig.MonitorSettings monitor = findMonitorById(monitorId);
        if (monitor != null && monitor.isEnabled()) {
            log.info("Принудительная проверка монитора: {}", monitor.getName());
            executeMonitorCheck(monitor);
        } else {
            log.error("Монитор '{}' не найден или отключен", monitorId);
        }
    }

    public Map<String, MonitorState> getMonitorStatuses() {
        return Map.copyOf(monitorStates);
    }

    public List<MonitorConfig.MonitorSettings> getMonitorConfigs() {
        return new java.util.ArrayList<>(monitorConfig.getMonitors());
    }

    public MonitorConfig.MonitorSettings findMonitorById(String monitorId) {
        return monitorConfig.getMonitors().stream()
                .filter(m -> m.getId().equals(monitorId))
                .findFirst()
                .orElse(null);
    }

    public void reloadMonitor(String monitorId) {
        MonitorConfig.MonitorSettings monitor = findMonitorById(monitorId);
        if (monitor != null) {
            monitorStates.remove(monitorId);
            lastCronExecutions.remove(monitorId);
            setupMonitor(monitor);
            log.info("Монитор '{}' перезагружен", monitor.getName());
        }
    }

    @PreDestroy
    public void cleanup() {
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(10, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}