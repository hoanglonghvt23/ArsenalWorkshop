package me.model.arsenalWorkshop.core.service;

import java.util.HashMap;
import java.util.Map;

public class ServiceContainer implements ServiceRegistry {
    private final Map<Class<?>, Object> services;
    public ServiceContainer() {
        this.services = new HashMap<>();
    }

    @Override
    public <T> void registerService(Class<T> type, T service) {
        if (services.containsKey(type)) {
            throw new IllegalStateException("Service already registered: " + type.getName());
        }
        services.put(type, service);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T getService(Class<T> type) {
        Object service = services.get(type);
        if (service == null) {
            throw new IllegalStateException("Service not found: " + type.getName());
        }
        return (T) service;
    }

    @Override
    public boolean containsService(Class<?> type) {
        return services.containsKey(type);
    }

}