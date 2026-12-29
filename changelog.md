### Papyrus Config Library 1.1.0
- Added setting counts to the tabs and a line below each tab's settings which opens the other tab
- Added a confirmation before changes are discarded
- Added a list with all options to choice buttons
- Added Minecraft's text colors to the color picker
- Added reset buttons to table cells
- Added a readme to the `config/papyrus/defaults` folder
- Previews can now be used with the keyboard and the narrator
- Improved how durations, long names, tooltips, and numbers with very wide ranges are shown
- Improved filter previews when a filter or one of its entries matches nothing
- Improved narration of settings
- Improved how fast the first config screen opens
- The advanced toggle is now grayed out when there are no advanced settings
- Fixed tables and fields with two numbers sticking out of their cards
- Fixed the color picker opening off screen after scrolling
- Papyrus is now marked as a library in Mod Menu
- Mods can now name special numbers, for example 'No limit'
- Mods can now use ranges with a default inside them as config values
- Mods can now combine several old settings into a new one
- Mods can now give enum options names and let descriptions follow other settings
- Mods can now add animations, sounds, buttons, and captions to previews
- Mods can now draw large items, tinted and animated block textures, and theme colors in previews

### Papyrus Config Library 1.0.0
- Renamed SuperMartijn642's Config Library to Papyrus Config Library, mods made for the old version still work
- Added config screens, opened from the pause menu or the mod list
- Added live previews to config screens
- Added config values per world
- Operators can now change a server's config from their own game or with the `/papyrus` command
- Modpacks can now change default values with files in the `defaultconfigs` folder
- Changes to config files are now applied while the game is running
- Added new API in `com.supermartijn642.papyrus.api`
- Mods can now use lists, tables, colors, durations, registry entries, and their own types as config values
- Mods can now set config values and open config screens from code
- Fixed synced string values and JSON enum values not being received correctly by clients

## Update to Minecraft 26.4

### SuperMartijn642's Config Library 1.1.8a
- Fixed "Error reading pack metadata" warning

## Update to Minecraft 26.3

## Update to Minecraft 26.2

## Update to Minecraft 26.1

### SuperMartijn642's Config Library 1.1.8
- Initial release of SuperMartijn642's Config Library for Minecraft 1.21
