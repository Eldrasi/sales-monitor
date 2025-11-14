package com.monitoring.config;

import org.springframework.jdbc.datasource.lookup.AbstractRoutingDataSource;

public class DataSourceRouting extends AbstractRoutingDataSource {

    private static final ThreadLocal<String> currentDataSource = new ThreadLocal<>();

    @Override
    protected Object determineCurrentLookupKey() {
        return currentDataSource.get();
    }

    public static void setDataSource(String dataSource) {
        currentDataSource.set(dataSource);
    }

    public static void clearDataSource() {
        currentDataSource.remove();
    }
}