# Advanced example: a furnished starting house

Use this optional recipe to reproduce the storage example in a disposable world. To use a house you built yourself, follow [Build your own starting house](PACK-GUIDE.md) instead.

## Prepare the test world

Install Origin House and [Structure Abstractions 1.2.0 or later](https://www.curseforge.com/minecraft/mc-mods/structure-abstractions/files/10451708) on the Minecraft 1.12.2 Cleanroom server or single-player instance. Players joining a dedicated server can omit both. Install any mods supplying blocks on both sides.

For the optional storage example, install [Simple Storage Network](https://www.curseforge.com/minecraft/mc-mods/simple-storage-network) 2.0.1, [Colossal Chests](https://www.curseforge.com/minecraft/mc-mods/colossal-chests) 1.7.3 and [Cyclops Core](https://www.curseforge.com/minecraft/mc-mods/cyclops-core) 1.6.7 on both sides.

Create a fresh Creative superflat world with commands enabled. Keep `S:template=` empty in `config/originhouse.cfg` while building.

## Build the shell

**These commands overwrite blocks.** Use a disposable superflat world. Fly near `-43 43 -190` to load the area. Run each line separately in chat. Omit the slash at the server console. The first group makes the shell, cuts a doorway, adds lighting and places the workstations.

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
~~~

## Connect the storage

Use the shell above in a disposable world with the three storage mods installed. These commands replace blocks at fixed coordinates to build a chest and link it to the request table.

~~~text
/fill -39 41 -202 -38 42 -201 colossalchests:chest_wall
/setblock -39 41 -201 colossalchests:interface
/setblock -38 41 -201 colossalchests:colossal_chest
/setblock -43 41 -201 storagenetwork:request
/setblock -41 41 -201 storagenetwork:kabel
/setblock -40 41 -201 storagenetwork:storage_kabel 0 replace {direction:5,itemStorage:{inventoryFace:"east"}}
/setblock -42 41 -201 storagenetwork:master
~~~

Wait for the chest to form. Check that the cable points east into the interface. The first command below puts 17 diamonds in the first slot. Skip that command if you already stocked your own chest. If the block check fails, fix the chest before capturing.

~~~text
/replaceitem block -38 41 -201 slot.container.0 minecraft:diamond 17
/testforblock -38 41 -201 colossalchests:colossal_chest
~~~

![A purple link cable connects the network on the left to the interface on the wooden chest.](docs/guide/connection.png)

*Check the purple connector on the chest. This picture shows the placed house after the storage test. The diamonds are already in the player's inventory.*

## Capture and mark this example

Use the following coordinates only for the build above. The `contents` option keeps the starting inventory. Inspect modded blocks for retained items and upgrades before sharing the pack. The marker faces the request table. The door is behind the player. See [the capture diagram](PACK-GUIDE.md#2-find-the-capture-corners) for the same layout with a crafting table in place of the network.

~~~text
/structureabstractions capture stock -48 40 -204 -34 46 -194 contents
/structureabstractions declare stock marker spawn -43 41 -198 north
/structureabstractions declare stock clear -47 41 -203 -35 45 -195
/structureabstractions declare stock clear -43 41 -194 -43 42 -194
/structureabstractions declare stock access -43 41 -198 -43 42 -194 -43 40 -198 -43 40 -194
/structureabstractions validate export stock
~~~

Look for `No problems`. For this example the report should show a 15 by 7 by 11 template, one spawn marker at `5,1,6` facing north, one access route with support and two clear boxes.

## Install and test

This example uses `stock` instead of the main tutorial's `cabin`. Stop the game or server. Copy `stock.nbt` and `stock.sa.json` from `structureabstractions/exports/` into `config/structureabstractions/templates/originhouse/` in the destination instance. Leave the capture metadata behind. To reproduce the plains test, use this complete configuration in `config/originhouse.cfg` instead of the minimal example.

~~~text
general {
    S:template=originhouse:stock
    S:biomeWhitelist <
        minecraft:plains
    >
    S:biomeBlacklist <
        minecraft:desert
    >
    S:searchRadius=10000
    S:siteLimit=8
    B:diagnostics=false
}
~~~

Use one registered biome ID per line. The example permits plains. Empty lists allow all biomes. An empty whitelist allows everything outside the blacklist, which takes priority. Every column in the rotated footprint must qualify, including declared access and supports. For example, a marker in plains fails this whitelist if the doorway extends into a forest.

## Verify in a new world

Restart the game or server, then create a **new** superflat plains world with seed `10482` for this example. Keep the building world for future edits.

1. Join as a new player. Check the floor, headroom and doorway. In the furnished example, the table should be in front of you, even if the house turned.
2. Check `logs/latest.log` for `Completed house`. Structure Abstractions can warn that the marker has no handler. Origin House reads it from the placement result.
3. For the stocked example, bring seven extra diamonds. Open the request table. Check for 17 diamonds, then deposit seven.

![The request table shows 24 diamonds at the top left after depositing seven.](docs/guide/request-table.png)

*The count should now be 24. Withdraw all 24 and check that the physical chest is empty. Restart and confirm it stays empty. Returning players keep their saved positions.*

Vanilla spawn protection may prevent non-operators using the table. To disable protection for the entire spawn area, set `spawn-protection=0` in `server.properties` and restart.

If you start outside the house, see [Diagnose a missed start](PACK-GUIDE.md#diagnose-a-missed-start).

If you see `Check storage equipment` in the log, inspect the master, cable face, interface and chest near the logged position. Players can still start at a safe marker if a connection fails.
