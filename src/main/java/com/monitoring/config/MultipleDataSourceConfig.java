package com.monitoring.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.util.HashMap;
import java.util.Map;

@Configuration
public class MultipleDataSourceConfig {

    @Bean
    @ConfigurationProperties(prefix = "app.databases.asso")
    public DataSource pgMainDataSource() {
        return DataSourceBuilder.create().build();
    }

    @Bean
    @ConfigurationProperties(prefix = "app.databases.oracle-sales")
    public DataSource oracleSalesDataSource() {
        return DataSourceBuilder.create().build();
    }

    @Bean
    @ConfigurationProperties(prefix = "app.databases.pg-analytics")
    public DataSource pgAnalyticsDataSource() {
        return DataSourceBuilder.create().build();
    }

    @Bean
    @Primary
    public DataSourceRouting dataSourceRouting() {
        Map<Object, Object> targetDataSources = new HashMap<>();
        targetDataSources.put("asso", pgMainDataSource());
        targetDataSources.put("oracle-sales", oracleSalesDataSource());
        targetDataSources.put("pg-analytics", pgAnalyticsDataSource());

        DataSourceRouting routing = new DataSourceRouting();
        routing.setTargetDataSources(targetDataSources);
        routing.setDefaultTargetDataSource(pgMainDataSource());
        return routing;
    }

    @Bean
    public Map<String, JdbcTemplate> jdbcTemplates() {
        Map<String, JdbcTemplate> templates = new HashMap<>();
        templates.put("asso", new JdbcTemplate(pgMainDataSource()));
        templates.put("oracle-sales", new JdbcTemplate(oracleSalesDataSource()));
        templates.put("pg-analytics", new JdbcTemplate(pgAnalyticsDataSource()));
        return templates;
    }
}