package com.storyhelper;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.util.Map;
import java.util.UUID;

/**
 * Names the in-memory database of a test context, once, as {@code test-db.name}. The R2DBC and
 * Flyway URLs in the test {@code application.yml} both use it, so they open the same database;
 * {@code ${random.uuid}} gives a new value each time it's read, so it can't be shared that way.
 * Registered in {@code META-INF/spring.factories}.
 */
public class TestDatabaseName implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String name = "storyhelpertest_" + UUID.randomUUID().toString().replace("-", "");
        environment.getPropertySources().addFirst(new MapPropertySource("testDatabaseName", Map.of("test-db.name", name)));
    }
}
