# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build

Paper plugin (Java 21, Paper/Spigot 1.21.11 API, ItemsAdder API as a hard `depend`). Maven project, shaded jar with HikariCP, MySQL and SQLite drivers.

- Build: `mvn clean package` (the default goal). Output: `target/ArsenalWorkshop-1.0-SNAPSHOT.jar` is the shaded plugin jar; `original-*.jar` is the unshaded one.
- Compile only: `mvn -q -o compile`. `mvn` may not be on PATH; IntelliJ bundles one under `plugins/maven/lib/maven3/bin/mvn.cmd` (on this machine `C:/Program Files/JetBrains/IntelliJ IDEA Community Edition 2025.1.2/plugins/maven/lib/maven3/bin/mvn.cmd`). `-o` (offline) works.
- There is no `src/test`, no test framework and no lint setup. Behaviour is verified manually on a Paper server with ItemsAdder.
- The main class is `me.model.arsenalWorkshop.ArsenalWorkshop` and must keep that name (see `plugin.yml`).

## Architecture

Everything is wired by hand in `core/bootstrap/Bootstrap.java`: it loads configs, builds registries/processors/services, registers listeners, and tears things down in `disable()`. Add new services there and register them in `ServiceContainer`. Gameplay is only enabled after the database finishes initializing (`enableGameplay`).

**Template pattern.** Config entries become immutable templates: `ConfigFile` (`config/model/*Config`) → `AbstractTemplateLoader` → `AbstractTemplateFactory.create(id, section)` → `AbstractRegistry<T>`. Weapons, magazines, explosives and armor all follow it. Loaders call `registry.clear()` first (`ArmorTemplateLoader` is the exception, since four files feed one registry). Config errors throw and abort loading, so factories validate and name the offending id.

**Weapon fire flow (hitscan by default).** `WeaponInteractionListener` → `WeaponTriggerService.press` (SEMI_AUTO / BURST / AUTO; AUTO holds are inferred from repeated right-clicks and ticked by `WeaponScheduler`) → `WeaponService.fire` (reload/jam/cooldown/ammo checks, ammo consumption, audio) → `WeaponFireProcessor.process`. The processor ray-traces and hands hits to `DamageProcessor`, `PenetrationProcessor`, etc. Two branches replace the hitscan path: a weapon with a `rocket:` section calls `RocketService` (flying rocket, swept ray trace per tick, detonates through `ExplosiveDetonationProcessor.detonateAt` using an explosive template), and one with a `flame:` section calls `FlameService` (short-lived flame streams, entity hits via swept bounding boxes with per-target hit intervals). Both services run one timer that only exists while projectiles are active, and keep only ids/numbers, never Player/World references.

**Damage.** `DamageProcessor` damages with `DamageType.MAGIC`, so vanilla armor never reduces bullet damage. `ArmorProcessor` then applies the bulletproof armor block ratio: armor under `armor/*.yml` (matched by ItemsAdder item id without namespace), plus vanilla netherite via `config.yml`. A low hit checks both leggings and feet. `GunHitTracker` marks the victim only during the `damage()` call so `WeaponDeathListener` can rewrite the death message of gun kills.

**Explosives** are a separate subsystem (`explosive/`): throw → `ExplosiveScheduler` physics/fuse → `ExplosiveDetonationProcessor` → `ExplosiveEffectDispatcher` over effect processors (damage, knockback, fire, smoke, ...). Rockets reuse the effect processors, not the thrown-object runtime.

**Explosive effects.** Effect types are the `ExplosiveEffectType` enum; adding one means a record in `explosive/effect/`, a `case` in `ExplosiveTemplateFactory.parseEffect` (the switch is exhaustive, so it will not compile otherwise), a processor registered in the `ExplosiveEffectDispatcher` list in `Bootstrap`, and optionally a tag in `ExplosiveTooltipBuilder`. `TERRAIN` breaks blocks in a sphere like TNT: it fires `BlockExplodeEvent` first so protection plugins can veto, and skips containers, liquids and unbreakable blocks. The air-strike bomb is just the explosive named by `airsupport.yml` (`precision_bomb`), so effects added in `explosive.yml` apply to it too.

**Tooltips (item lore).** `item/*TooltipBuilder` classes build bar-style lore (`TooltipBars`) from templates for weapons, explosives and armor. `WeaponItemFactory`/`ExplosiveItemFactory` append it when the item is created; armor is plain ItemsAdder items, so `ArmorTooltipBuilder.decorate` is applied only on workshop craft output and workshop icons (armor from `/iagive` has no tooltip). Magazine lore (`Rounds` bar + `Ammo: x / y`) is rewritten by `MagazineItemData` on every write, and `MagazineHudService` shows the held magazine's ammo on the action bar with one global timer. Workshop recipe icons keep the tooltip lore and append the ingredients below it.

**Scope overlay.** `scope.overlay` (an ItemsAdder font image id) is shown by `WeaponScopeService` as a never-fading title with the drop shadow turned off (a shadow draws a second, offset copy of the image). Minecraft font glyphs cannot be larger than 256x256 px, otherwise the client shows a missing-glyph box; the image and its `font_images` config live in the ItemsAdder `contents/` folder, not in this repo.

**Air support.** `airsupport/` is self-contained (started via `AirSupportModule`, one central tick). `airsupport.yml` defines `radios.<id>` (each an ItemsAdder item, type `SUPPLY_DROP` → `definition`, `AIR_STRIKE` → `strike`), `strikes.<id>` (pattern `SINGLE`/`CARPET`/`BARRAGE`/`CLUSTER`, bombs are explosives from `explosive.yml`), supply drop `definitions` (optional parachute, colored smoke, landing announcement), `restrictions` and `cooldown_display`. A strike is one `StrikeOperation` (counts once toward the active limit) whose bombs are `BombOperation`s run by `StrikeProcessor`. Lingering poison/regeneration/fire areas are the explosive effect `ZONE` (`ZoneEffectRuntime`, ticked by `ExplosiveScheduler`), so any explosive can leave one. Old files with only `precision_bomb:` and no `strikes:` still load (legacy fallback).

Other modules: `workshop/` (crafting GUI), `database/` + `player/skin` (SQLite/MySQL via HikariCP, async).

## Config layout (`src/main/resources`, copied to the plugin folder)

- `weapon/*.yml`: one file per weapon class, root key = weapon id. **Every `.yml` in `weapon/` is loaded as weapon definitions** except `skins.yml`, which `WeaponConfig` explicitly excludes. Put non-weapon files elsewhere.
- `weapon/skins.yml`: maps ItemsAdder ids (`arsenal:<weapon>_default`, other ids are unlockable skins) to weapon ids. A weapon with a skin mapping needs exactly one `_default`.
- `armor/{helmet,chestplate,leggings,feet}.yml`: bulletproof armor; the file determines the slot, keys are ItemsAdder item ids without namespace.
- `config.yml` (database, netherite armor values, gun death message), `explosive.yml`, `magazine.yml`, `workshop.yml` + `workshop/`, `airsupport.yml`.
- `workshop/*.yml`: one crafting category per file; `slot:` in each file is the position in the 45-slot main menu (weapons 10, armor 28) (every `.yml` in the folder is loaded). A recipe output is exactly one of `weapon`, `magazine`, `explosive` or `item` (any ItemsAdder or `minecraft:` id; use this for armor). `WorkshopRecipeLoader` verifies every output, ingredient and category icon exists at startup and throws otherwise, so a missing ItemsAdder item stops the whole plugin from enabling gameplay.
- `ConfigLoader.getFile` only copies a resource into the data folder if it is missing, so existing server files are never upgraded automatically; layout changes need a manual migration on deployed servers.

## Conventions worth knowing

- Weapon items and ammo items are ItemsAdder items; weapon identity is stored in the item's PersistentDataContainer (`WeaponItemData`, `MagazineItemData`), not derived from the ItemsAdder id. Item assets (models, textures, ItemsAdder configs) are not in this repo.
- Magazine ids referenced by weapons (for example `rocket_pg7`, `grenade_40x46mm`) are not all defined in `magazine.yml`; a missing magazine only matters once a player tries to reload.
- Everything runs on the main server thread through `SchedulerManager`; the database layer is the only async part.
