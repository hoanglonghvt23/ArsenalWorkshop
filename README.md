# ArsenalWorkshop

ArsenalWorkshop is a Paper (1.21.x) plugin that adds a configurable modern
weapons system to Minecraft, built on top of ItemsAdder.

## Features
- **Weapons**: hitscan firearms with semi-auto, burst and full-auto fire modes,
  reloading, jamming, recoil, and bullet penetration.
- **Special weapons**: rocket launchers and flamethrowers with their own
  projectile and damage logic.
- **Explosives**: throwable grenades with fuse timers, physics, and effects such
  as damage, knockback, fire and smoke.
- **Bulletproof armor**: custom armor with per-slot damage reduction, including
  support for vanilla netherite.
- **Workshop**: a crafting GUI to build weapons, magazines, explosives and armor.
- **Weapon skins**: unlockable skins stored per player in SQLite or MySQL.
- **Air support**: a self-contained module for calling in strikes.
- **Fully configurable**: every weapon, magazine, explosive and recipe is
  defined in YAML files.

## Requirements
- Java 21
- Paper 1.21.x
- ItemsAdder

## Models and textures
The plugin's item models and textures require ItemsAdder. They are private,
internal assets: they are **not included in this repository** and are not
publicly available. Building the plugin from source does not give you these
assets, so you need your own ItemsAdder items matching the ids used in the
config files.

## Build
mvn clean package

The shaded jar is created at `target/ArsenalWorkshop-1.0-SNAPSHOT.jar`.