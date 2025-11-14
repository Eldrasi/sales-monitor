package com.monitoring.controller;

import com.monitoring.model.MonitorConfig;
import com.monitoring.model.MonitorState;
import com.monitoring.service.DatabaseService;
import com.monitoring.service.MonitoringService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/monitoring")
@RequiredArgsConstructor
public class MonitoringController {

    private final MonitoringService monitoringService;
    private final DatabaseService databaseService;

    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Boolean> dbHealth = databaseService.checkDataSourcesHealth();
        boolean allDatabasesHealthy = dbHealth.values().stream().allMatch(Boolean::booleanValue);

        return Map.of("service", "RUNNING", "timestamp", System.currentTimeMillis(), "databases", dbHealth, "allDatabasesHealthy", allDatabasesHealthy);
    }

    @GetMapping("/status")
    public Map<String, Object> getStatus() {
        return Map.of("monitorStates", monitoringService.getMonitorStatuses(), "monitorConfigs", monitoringService.getMonitorConfigs());
    }

    @PostMapping("/check/{monitorId}")
    public String forceCheck(@PathVariable String monitorId) {
        monitoringService.forceCheck(monitorId);
        return "Check executed for monitor: " + monitorId;
    }

    @PostMapping("/reload/{monitorId}")
    public String reloadMonitor(@PathVariable String monitorId) {
        monitoringService.reloadMonitor(monitorId);
        return "Monitor reloaded: " + monitorId;
    }

    @GetMapping("/monitors")
    public java.util.List<MonitorConfig.MonitorSettings> getMonitors() {
        return monitoringService.getMonitorConfigs();
    }

    @GetMapping("/monitors/{monitorId}")
    public Object getMonitor(@PathVariable String monitorId) {
        MonitorConfig.MonitorSettings monitor = monitoringService.findMonitorById(monitorId);
        if (monitor != null) {
            Map<String, Object> result = new HashMap<>();
            result.put("config", monitor);
            result.put("state", monitoringService.getMonitorStatuses().get(monitorId));
            return result;
        }
        return Map.of("error", "Monitor not found: " + monitorId);
    }

    @GetMapping("/monitors-table")
    public String getMonitorsTable() {
        java.util.List<MonitorConfig.MonitorSettings> monitors = monitoringService.getMonitorConfigs();
        Map<String, MonitorState> states = monitoringService.getMonitorStatuses();
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html>");
        html.append("<html lang='ru'>");
        html.append("<head>");
        html.append("    <meta charset='UTF-8'>");
        html.append("    <meta name='viewport' content='width=device-width, initial-scale=1.0'>");
        html.append("    <title>Sales Monitor - Status</title>");
        html.append("    <style>");
        html.append("        body { font-family: Arial, sans-serif; margin: 20px; background-color: #f5f5f5; }");
        html.append("        .container { max-width: 1200px; margin: 0 auto; background: white; padding: 20px; border-radius: 8px; box-shadow: 0 2px 4px rgba(0,0,0,0.1); }");
        html.append("        h1 { color: #333; text-align: center; margin-bottom: 30px; }");
        html.append("        table { width: 100%; border-collapse: collapse; margin-bottom: 20px; }");
        html.append("        th, td { padding: 12px; text-align: left; border-bottom: 1px solid #ddd; }");
        html.append("        th { background-color: #f8f9fa; font-weight: bold; color: #495057; }");
        html.append("        tr:hover { background-color: #f8f9fa; }");
        html.append("        .status-ok { color: #28a745; font-weight: bold; }");
        html.append("        .status-error { color: #dc3545; font-weight: bold; }");
        html.append("        .status-warning { color: #ffc107; font-weight: bold; }");
        html.append("        .actions { margin-bottom: 20px; text-align: center; }");
        html.append("        .btn { display: inline-block; padding: 8px 16px; margin: 0 5px; background: #007bff; color: white; text-decoration: none; border-radius: 4px; border: none; cursor: pointer; }");
        html.append("        .btn:hover { background: #0056b3; }");
        html.append("        .btn-refresh { background: #28a745; }");
        html.append("        .btn-refresh:hover { background: #1e7e34; }");
        html.append("    </style>");
        html.append("</head>");
        html.append("<body>");
        html.append("    <div class='container'>");
        html.append("        <h1>📊 Сервис проверки процессов ОСАГО</h1>");

        html.append("        <div class='actions'>");
        html.append("            <button class='btn btn-refresh' onclick='location.reload()'>🔄 Обновить</button>");
        html.append("            <a href='/api/monitoring/health' class='btn'>🏥 Health Check</a>");
        html.append("            <a href='/api/monitoring/monitors' class='btn'>📋 JSON Data</a>");
        html.append("        </div>");

        html.append("        <table>");
        html.append("            <thead>");
        html.append("                <tr>");
        html.append("                    <th>ID</th>");
        html.append("                    <th>Наименование</th>");
        html.append("                    <th>Статус \n работы</th>");
        html.append("                    <th>Расписание</th>");
        html.append("                    <th>Источник \n данных</th>");
//        html.append("                    <th>Timeout (min)</th>");
        html.append("                    <th>Последняя \n проверка</th>");
        html.append("                    <th>Статус \n проверки</th>");
        html.append("                    <th>Уведомления \n отправлены</th>");
        html.append("                    <th>Последняя \n ошибка</th>");
//        html.append("                    <th>Timeout Occurred</th>");
        html.append("                    <th>Actions</th>");
        html.append("                </tr>");
        html.append("            </thead>");
        html.append("            <tbody>");

        for (MonitorConfig.MonitorSettings monitor : monitors) {
            MonitorState state = states.get(monitor.getId());
            String lastCheckTime = state != null ? dateFormat.format(new Date(state.getLastCheckTime())) : "Never";
            String status = state != null ? (state.isLastCheckPassed() ? "✅ пройден" : "❌ не пройден") : "UNKNOWN";
            String statusClass = state != null ? (state.isLastCheckPassed() ? "status-ok" : "status-error") : "status-warning";
            String notificationStatus = state != null ? (state.isNotificationSent() ? "✅ отправлены" : "❌ не отправлены") : "N/A";
            String lastError = state != null && state.getLastError() != null ? state.getLastError() : "None";
//            String timeoutOccurred = state != null ? (state.isTimeout() ? "✅ Yes" : "❌ No") : "N/A";

            html.append("            <tr>");
            html.append("                <td><strong>").append(monitor.getId()).append("</strong></td>");
            html.append("                <td>").append(monitor.getName()).append("</td>");
            html.append("                <td>").append(monitor.isEnabled() ? "✅ включен" : "❌ выключен").append("</td>");
            html.append("                <td>");
            if (monitor.getSchedule() != null) {
                if ("fixed".equals(monitor.getSchedule().getType())) {
                    html.append("Каждые ").append(monitor.getSchedule().getEveryMinutes()).append(" минут");
                } else if ("cron".equals(monitor.getSchedule().getType())) {
                    html.append("Cron: ").append(monitor.getSchedule().getExpression());
                }
            }
            html.append("                </td>");
            html.append("                <td>").append(monitor.getDbRef()).append("</td>");
//            html.append("                <td>").append(monitor.getMinutesWindow() != null ? monitor.getMinutesWindow() : "N/A").append("</td>");
            html.append("                <td>").append(lastCheckTime).append("</td>");
            html.append("                <td class='").append(statusClass).append("'>").append(status).append("</td>");
            html.append("                <td>").append(notificationStatus).append("</td>");
            html.append("                <td>").append(lastError.length() > 50 ? lastError.substring(0, 50) + "..." : lastError).append("</td>");
//            html.append("                <td>").append(timeoutOccurred).append("</td>");
            html.append("                <td>");
            html.append("                    <button class='btn' onclick=\"forceCheck('").append(monitor.getId()).append("')\">Проверка</button>");
            html.append("                    <button class='btn' onclick=\"reloadMonitor('").append(monitor.getId()).append("')\">Перезагрузка</button>");
            html.append("                </td>");
            html.append("            </tr>");
        }

        html.append("            </tbody>");
        html.append("        </table>");

        html.append("        <script>");
        html.append("            function forceCheck(monitorId) {");
        html.append("                fetch('/api/monitoring/check/' + monitorId, { method: 'POST' })");
        html.append("                    .then(response => response.text())");
        html.append("                    .then(data => {");
        html.append("                        alert('Check executed: ' + data);");
        html.append("                        location.reload();");
        html.append("                    });");
        html.append("            }");
        html.append("            function reloadMonitor(monitorId) {");
        html.append("                fetch('/api/monitoring/reload/' + monitorId, { method: 'POST' })");
        html.append("                    .then(response => response.text())");
        html.append("                    .then(data => {");
        html.append("                        alert('Monitor reloaded: ' + data);");
        html.append("                        location.reload();");
        html.append("                    });");
        html.append("            }");
        html.append("        </script>");

        html.append("    </div>");
        html.append("</body>");
        html.append("</html>");

        return html.toString();
    }

    @GetMapping("/info")
    public Map<String, Object> getServiceInfo() {
        Map<String, Boolean> dbHealth = databaseService.checkDataSourcesHealth();

        return Map.of("service", "Сервис проверки процессов ОСАГО",
                "version", "2.0.0",
                "status", "RUNNING",
                "timestamp", System.currentTimeMillis(),
                "monitorsCount", monitoringService.getMonitorConfigs().size(),
                "enabledMonitors", monitoringService.getMonitorConfigs().stream().filter(MonitorConfig.MonitorSettings::isEnabled).count(),
                "databases", dbHealth);
    }
}