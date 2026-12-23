<div align="center">
<img width="128" src="https://raw.githubusercontent.com/SuperMartijn642/SuperMartijn642sConfigLib/fabric-26.4/assets/logo-256.png" alt="Papyrus logo">

# Papyrus (Config Library)

**Config files and config screens with live previews for Minecraft mods!**

[![Modrinth](https://img.shields.io/modrinth/dt/LN9BxssP?logo=modrinth&label=Modrinth&color=00AF5C)](https://modrinth.com/mod/papyrus-config-lib)
[![CurseForge](https://img.shields.io/curseforge/dt/438332?logo=curseforge&label=CurseForge&color=F16436)](https://www.curseforge.com/minecraft/mc-mods/papyrus-config-lib)
[![Discord](https://img.shields.io/badge/Discord-join-5865F2?logo=discord&logoColor=white)](https://discord.gg/QEbGyUYB2e)
</div>

**Papyrus** is a config library for Fabric, Forge, and NeoForge. Define your settings once and Papyrus does the rest: the
config file, syncing to clients, and a config screen with live previews. It was called SuperMartijn642's Config Library
before version 1.0.0. Mods made for the old version keep working.

<img width="720" src="https://raw.githubusercontent.com/SuperMartijn642/SuperMartijn642sConfigLib/fabric-26.4/assets/screen.png" alt="The config screen of an example mod: sections on the left, settings in the middle and a preview of the chunks a quarry digs on the right">

## For developers
The [wiki](https://github.com/SuperMartijn642/SuperMartijn642sConfigLib/wiki) explains how to add Papyrus to your mod, every
type of setting, previews, and how to move from version 1.1. Here is an example of a setting with a preview:

```java
ConfigBuilder builder = Papyrus.builder("examplemod", ConfigSide.COMMON);

ConfigValue<Integer> range = builder.intValue("range")
    .comment("How many chunks a quarry digs in every direction.")
    .range(1, 8)
    .defaultValue(3)
    .live()
    .preview(context -> Previews.chunkGrid(context::getValue, (x, z) -> true));

builder.build();
```

Only the package `com.supermartijn642.papyrus.api` is meant for other mods. Everything outside of it can change in any
update.

## For modpacks
Modpacks can change the default values of any mod using Papyrus with files in the `defaultconfigs` folder. The
[wiki page for modpacks](https://github.com/SuperMartijn642/SuperMartijn642sConfigLib/wiki/Modpacks) explains how.

## AI use
Some bug fixes and features in this mod are made with the help of AI. Every change is reviewed by me before it is released.

## Issues and suggestions
Missing something or found a bug? Feel free to open an [issue](https://github.com/SuperMartijn642/SuperMartijn642sConfigLib/issues)!

For future content, upcoming mods, and discussion, feel free to join the SuperMartijn642 discord server!

[<img width="400" src="https://raw.githubusercontent.com/SuperMartijn642/SuperMartijn642sConfigLib/fabric-26.4/assets/discord.png" alt="SuperMartijn642 Discord server">](https://discord.gg/QEbGyUYB2e)
