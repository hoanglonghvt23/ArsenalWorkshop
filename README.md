# ArsenalWorkshop

ArsenalWorkshop is a Paper (1.21.x) plugin that adds a configurable modern
weapons system to Minecraft, built on top of Runeloom.

## Features
- **Weapons**: hitscan firearms with semi-auto, burst and full-auto fire modes,
  reloading, jamming, recoil, and bullet penetration.
- **Special weapons**: rocket launchers and flamethrowers with their own
  projectile and damage logic.
- **Explosives**: throwable grenades with fuse timers, physics, and effects such
  as damage, knockback, fire and smoke.
- **Bulletproof armor**: custom armor with per-slot damage reduction, including
  support for vanilla netherite.
- **Weapon wear and repair**: guns wear out and jam more as they do; a repair kit
  restores them.
- **Workshop**: a crafting GUI to build weapons, magazines, explosives, armor,
  utility items, radios, vehicle parts and drones.
- **Skins**: unlockable weapon and tool skins stored per player in SQLite or
  MySQL.
- **Air support**: radios that call in air strikes and supply drops.
- **Vehicles**: tanks and helicopters with fuel, damage and repair, assembled in
  the world from crafted parts.
- **Drones**: air, ground and underwater drones for recon, attack and support.
- **Medical**: bleeding, broken legs and the items that treat them.
- **Utility items and traps**: flashlight, range finder, grappling hook, flare,
  ammo pouch, backpack, bear trap and land mine.
- **Expedition radio**: calls a happy ghast that carries players between the home
  world and a frontier world.
- **Guide book**: an in-game manual.
- **Fully configurable**: every weapon, magazine, explosive and recipe is
  defined in YAML files, reloadable without a restart.

Some features are switched off in the default configs: the medical system
(`enabled` in `gameplay/medical.yml`) and the vehicle parts and drones workshop
categories (`category.enabled` in `workshop/vehicle.yml` and
`workshop/drone.yml`).

## Commands
- `/arsenal`: admin commands (give items, vehicles, drones, air support);
  `/arsenal skin` is open to everyone
- `/arsenal reload`: reload every config file
- `/guide`, `/help`: open the guide book
- `/sit`, `/lay`: sit or lie down

## Requirements
- Java 21
- Paper 1.21.x
- Runeloom

## Models and textures
The plugin's item models and textures require Runeloom. They are private,
internal assets: they are **not included in this repository** and are not
publicly available. Building the plugin from source does not give you these
assets, so you need your own Runeloom items matching the ids used in the
config files.

## Build
Runeloom is not in a public Maven repository, so install it into your local one
first. In the Runeloom project folder, run:

```
mvn install
```

Then, in this project:

```
mvn clean package
```

The shaded jar is created at `target/ArsenalWorkshop-1.0-SNAPSHOT.jar`.