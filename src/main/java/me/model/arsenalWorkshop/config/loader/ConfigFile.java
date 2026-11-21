package me.model.arsenalWorkshop.config.loader;

public interface ConfigFile {

    String getFileName();

    void load();

    void reload();

    void save();

}