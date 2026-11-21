package me.model.arsenalWorkshop.core.service;

public interface ServiceRegistry {

    <T> void registerService(Class<T> type, T service);

    <T> T getService(Class<T> type);

    boolean containsService(Class<?> type);

}