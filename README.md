# Origin House

Origin House lets modpack authors place a shared starter house in a new world, choose which biomes it can appear in, and set where players first arrive inside it.

[Mod page](MOD-PAGE.md) | [Illustrated pack guide](PACK-GUIDE.md) | [Changelog](CHANGELOG.md)

## Installation

Origin House (`originhouse`) is a Minecraft 1.12.2 Forge mod for Cleanroom. Install it with [Structure Abstractions](https://www.curseforge.com/minecraft/mc-mods/structure-abstractions) 1.2.0 or later on the server or in single player. Dedicated clients can omit both. Install any mods that supply template blocks on both sides.

## Configure a new world

No house is included. Build by hand or use an existing house. Follow the [pack guide](PACK-GUIDE.md) to capture a template, declare the spawn marker and install the export. In `config/originhouse.cfg`, set `template` to the exported ID. Leave it empty to keep vanilla spawn.

- `biomeWhitelist` and `biomeBlacklist` apply to the whole house footprint. Exclusions take priority.
- `searchRadius` limits the marker's distance from the original spawn to 1 through 10000 blocks. The default is 10000.
- `siteLimit` allows 1 through 32 terrain sites. The default is 8.
- `diagnostics` adds a search summary to the server log. It defaults to false.

Restart after editing. Test with a fresh world. Existing saves keep their original decision. The [troubleshooting guide](PACK-GUIDE.md#diagnose-a-missed-start) explains fallback and incomplete biome coverage.

For builds with modded storage, see the [optional compatibility example](FURNISHED-EXAMPLE.md).

## License

[MIT](LICENSE). See [third-party notices](THIRD-PARTY-NOTICES.md).
