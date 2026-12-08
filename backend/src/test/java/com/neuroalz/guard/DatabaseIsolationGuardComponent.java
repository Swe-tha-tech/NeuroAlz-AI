package com.neuroalz.guard;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;

/**
 * Spring Component active during test executions that validates the DataSource bean
 * before any database operations or migrations can occur.
 */
@Component
public class DatabaseIsolationGuardComponent implements BeanPostProcessor, SmartInitializingSingleton {

    private String verifiedJdbcUrl = null;

    @Override
    public Object postProcessBeforeInitialization(Object bean, String beanName) throws BeansException {
        if (bean instanceof DataSource) {
            validateDataSource((DataSource) bean);
        }
        return bean;
    }

    private void validateDataSource(DataSource dataSource) {
        if (dataSource instanceof HikariDataSource) {
            HikariDataSource hikari = (HikariDataSource) dataSource;
            String jdbcUrl = hikari.getJdbcUrl();
            DatabaseIsolationSafetyGuard.validateDatasourceUrl(jdbcUrl);
            this.verifiedJdbcUrl = jdbcUrl;
        }
    }

    @Override
    public void afterSingletonsInstantiated() {
        if (verifiedJdbcUrl != null) {
            System.out.println("[DATABASE ISOLATION GUARD] Confirmed active test datasource is isolated: " 
                + DatabaseIsolationSafetyGuard.sanitizeUrl(verifiedJdbcUrl));
        }
    }
}
