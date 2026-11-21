package me.model.arsenalWorkshop.database.connection;

import com.zaxxer.hikari.HikariDataSource;
import me.model.arsenalWorkshop.database.provider.DatabaseProvider;
import me.model.arsenalWorkshop.database.schema.DatabaseSchema;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public final class DatabaseManager {
    private final DatabaseSettings settings;
    private final DatabaseProvider provider;
    private final DatabaseSchema schema;

    private final AtomicBoolean ready = new AtomicBoolean(false);

    private volatile HikariDataSource dataSource;
    private volatile ExecutorService executor;

    public DatabaseManager(DatabaseSettings settings, DatabaseProvider provider, DatabaseSchema schema) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.provider = Objects.requireNonNull(provider, "provider");
        this.schema = Objects.requireNonNull(schema, "schema");
    }

    public CompletableFuture<Void> initialize() {
        if (!settings.enabled()) return CompletableFuture.completedFuture(null);
        if (executor != null) throw new IllegalStateException("DatabaseManager has already been initialized.");

        executor = Executors.newFixedThreadPool(settings.workerThreads(), createThreadFactory());

        return CompletableFuture.runAsync(() -> {
            HikariDataSource newDataSource = null;

            try {
                newDataSource = provider.createDataSource(settings);
                schema.initialize(newDataSource);

                dataSource = newDataSource;
                ready.set(true);
            } catch (Exception exception) {
                if (newDataSource != null) newDataSource.close();

                throw new CompletionException("Failed to initialize database.", exception);
            }
        }, executor);
    }

    public Connection getConnection() throws SQLException {
        HikariDataSource currentDataSource = dataSource;

        if (!ready.get() || currentDataSource == null) throw new IllegalStateException("Database is not ready.");

        return currentDataSource.getConnection();
    }

    public ExecutorService getExecutor() {
        ExecutorService currentExecutor = executor;

        if (currentExecutor == null) throw new IllegalStateException("Database executor is not initialized.");

        return currentExecutor;
    }

    public boolean isReady() {
        return ready.get();
    }

    public boolean isEnabled() {
        return settings.enabled();
    }

    public DatabaseType getType() {
        return settings.type();
    }

    public void close() {
        ready.set(false);

        ExecutorService currentExecutor = executor;
        executor = null;

        if (currentExecutor != null) {
            currentExecutor.shutdown();

            try {
                if (!currentExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                    currentExecutor.shutdownNow();
                }
            } catch (InterruptedException exception) {
                currentExecutor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }

        HikariDataSource currentDataSource = dataSource;
        dataSource = null;

        if (currentDataSource != null) currentDataSource.close();
    }

    private ThreadFactory createThreadFactory() {
        AtomicInteger counter = new AtomicInteger();

        return runnable -> {
            Thread thread = new Thread(runnable, "ArsenalWorkshop-Database-" + counter.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
    }
}