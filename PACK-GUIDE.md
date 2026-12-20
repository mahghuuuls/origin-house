# Start a world in a furnished house

This example builds a 15 by 11 house, seven blocks high. New players face a Storage Request Table linked to a Colossal Chest through its interface. The house and its chest are shared.

Use Minecraft 1.12.2. Install [Structure Abstractions 1.2.0](https://www.curseforge.com/minecraft/mc-mods/structure-abstractions/files/10451708) or later and Origin House on the server or in the local instance for single player. Dedicated clients can omit both. For this example install Simple Storage Network 2.0.1, Colossal Chests 1.7.3 and Cyclops Core 1.6.7 on both sides. Vanilla builds can omit these three.

## Build in a disposable world

Use a fresh Creative superflat world with commands enabled. Leave the template setting empty during construction. These commands overwrite blocks. Fly near (-43, 43, -190) to keep the site loaded. Run one line at a time in chat. Omit the slash at the server console.

~~~text
/fill -48 40 -204 -34 46 -194 minecraft:planks 0 hollow
/fill -47 40 -203 -35 40 -195 minecraft:planks 1
/fill -47 46 -203 -35 46 -195 minecraft:planks 5
/fill -48 42 -202 -48 44 -196 minecraft:glass
/fill -34 42 -202 -34 44 -196 minecraft:glass
/fill -43 41 -194 -43 42 -194 minecraft:air
/fill -44 46 -201 -38 46 -199 minecraft:glowstone
/setblock -36 41 -196 minecraft:crafting_table
/setblock -37 41 -196 minecraft:furnace 2
/fill -39 41 -202 -38 42 -201 colossalchests:chest_wall
/setblock -39 41 -201 colossalchests:interface
/setblock -38 41 -201 colossalchests:colossal_chest
/setblock -43 41 -201 storagenetwork:request
/setblock -41 41 -201 storagenetwork:kabel
/setblock -40 41 -201 storagenetwork:storage_kabel 0 replace {direction:5,itemStorage:{inventoryFace:"east"}}
/setblock -42 41 -201 storagenetwork:master
~~~

Wait for the chest to form. Check that the link points east into the interface. The first command below sets the first slot to 17 diamonds. Skip it for your own inventory. If the block check fails, fix the chest before capture.

~~~text
/replaceitem block -38 41 -201 slot.container.0 minecraft:diamond 17
/testforblock -38 41 -201 colossalchests:colossal_chest
/structureabstractions capture stock -48 40 -204 -34 46 -194 contents
/structureabstractions declare stock marker spawn -43 41 -198 north
/structureabstractions declare stock clear -47 41 -203 -35 45 -195
/structureabstractions declare stock clear -43 41 -194 -43 42 -194
/structureabstractions declare stock access -43 41 -198 -43 42 -194 -43 40 -198 -43 40 -194
/structureabstractions validate export stock
~~~

## Install the export

Include the floor and roof. Declare exactly one `spawn` marker at the player's feet with room to stand on solid flooring. North turns with the house. An air block in the template does not request terrain removal, so a hillside can protrude into the house. The clear boxes remove obstructions in the room and doorway. The access command protects the two-block-high walk to the door and names its supporting floor in the last six coordinates. Check the validation report for marker (5, 1, 6) facing north, one access route and two clear boxes. Resolve problems before installing.

The `contents` option keeps the stock. For empty storage omit it when capturing under a fresh name. Inspect modded blocks for retained upgrades and items before distribution.

Stop the game or server. Copy `stock.nbt` and `stock.sa.json` from `structureabstractions/exports/` in the authoring game directory to these paths in the destination game directory. Leave capture metadata behind.

~~~text
config/structureabstractions/templates/originhouse/stock.nbt
config/structureabstractions/templates/originhouse/stock.sa.json
~~~

Create or edit `config/originhouse.cfg`. Use one general section.

~~~text
general {
    S:template=originhouse:stock
    S:biomeWhitelist <
        minecraft:plains
    >
    S:biomeBlacklist <
        minecraft:desert
    >
    S:searchRadius=2048
    S:siteLimit=8
    B:diagnostics=false
}
~~~

Use one registered biome ID per line. The example permits plains. Empty lists allow all biomes. An empty whitelist allows everything outside the blacklist, which takes priority. Every column in the rotated footprint must qualify, including declared access and supports. For example, a marker in plains fails this whitelist if the doorway extends into a forest.

## Choose how far to search

`searchRadius` measures straight-line horizontal distance in blocks from the original world spawn to the spawn marker. The boundary counts. The house can extend beyond that circle. Use a whole number from 1 to 10000.

- A new configuration uses 2048. Omitting the setting gives the same default.
- An existing `S:searchRadius=512` stays at 512. Replace that line if you want a wider search.
- For a rare biome, try `S:searchRadius=10000`. A wider search can slow world creation. It cannot guarantee suitable terrain or the nearest house.

On a standard generator, Origin House can rule out distant areas before checking individual blocks. If the generator's biome data cannot safely rule out areas, the search checks up to 2048 directly and samples farther away. A distant site can be missed. Every selected footprint still gets the full biome check.

`siteLimit` is a separate terrain budget from 1 to 32, with a default of 8. A rejected biome costs no site. Trying several rotations at the same marker costs one site. A placement, a terminal error or an exhausted budget can end the search early. Raising this limit can generate many more chunks even if every site fails.

Restart after editing the settings and create a fresh world to try them. A save keeps its original decision, including a failed search. Raising the radius does not retry placement there.

## Verify in a new world

Restart with a new superflat plains world, seed 10482. Join as a new player. Structure Abstractions can warn that the spawn marker has no handler. Origin House reads that marker from the placement result. Look for `Completed house` in `logs/latest.log`. Check the doorway, floor and facing. Bring seven diamonds. Open the request table, confirm 17 diamonds, deposit seven and retrieve all 24. Check the physical chest is empty. Restart and check it stays empty. Returning players keep their own position.

Vanilla spawn protection may prevent non-operators using the table. To disable protection for the entire spawn area, set `spawn-protection=0` in `server.properties` and restart.

## Diagnose a missed start

- For `House fallback`, read the reason in the server log. Check file names, template ID, installed blocks, biome IDs and marker. Revalidate the export in the authoring world.
- `No eligible biome footprint inside searchRadius 2048` means the search finished without finding a matching footprint. Check the biome lists or increase the radius.
- `Incomplete biome coverage. Fully searched 2048 blocks, requested 10000` means some distant areas went unchecked. The warning appears even with diagnostics off. It can include a terrain refusal or site-limit reason.
- `Exhausted siteLimit 8. Last refusal: terrain` means the search spent all eight sites. Check the slope, obstacles and building space. A `liquid` refusal can mean too much water. Consider a different biome or a larger site budget.
- Set `B:diagnostics=true` for a new test world to log the filters, marker attempts, patches skipped and final spawn. The biome filters apply only to house placement. If placement fails, the original vanilla spawn stays in effect, even in a blacklisted biome.
- A `Check storage equipment` warning identifies failed repair. A safe house can still be used. Inspect the master, cable face, interface and chest near the logged position.
- An obstructed marker triggers a nearby safety search. If that fails, vanilla arrival applies. Unconfirmed interrupted placement does not trigger another build.
- To turn off placement for new worlds, leave `S:template=` empty and restart. Editing the configuration does not rebuild an existing house.
