Origin House lets modpack authors place a shared starter house in a new world, choose which biomes it can appear in, and set where players first arrive inside it.<br>

<span style="color:#d6a100">**AI usage disclaimer:** This mod was developed with AI-agent assistance using [this agent workflow](https://github.com/mahghuuuls/minecraft-1.12.2-mod-agent-workflow). The project owner reviewed the work during development.</span>

**The pack supplies the house.** Without a configured template, worlds use vanilla spawn. When placement succeeds, the marker becomes world spawn. If someone later blocks it, new players start on safe ground nearby, possibly outside, or use normal spawning. Returning players keep their saved positions. Death follows normal bed and server respawn rules.

Install Origin House and [Structure Abstractions](https://www.curseforge.com/minecraft/mc-mods/structure-abstractions) 1.2.0 or later on the server or in your single-player instance. Players joining a dedicated server can omit both. Cleanroom is the supported runtime for the host. Install any mods that supply the house's blocks on both sides.

## Build your own starting house

**Build by hand in Creative or use a house you already have.** Vanilla blocks work. You only need commands once the build is ready. Use a world with commands enabled and leave `S:template=` empty while building. If you already have a house, work in a copy of that world.

### 1. Find the corners

For a first build, try a 15 by 11 floor, walls five blocks high and a flat roof. In the south wall, count six blocks from the west, starting with the corner as one. Leave a doorway there one block wide and two blocks high. Walk four blocks north from the doorway to choose the arrival spot. Put a crafting table a few blocks ahead if you want players to face it.

Press **F3** and read the **Block** coordinates in X Y Z order. These describe your feet. Subtract one from Y for the block under you. Find two opposite corners of a box that includes the floor, walls, roof and any overhangs.

![Cabin floor plan with the northwest floor corner A, southeast roof corner B, arrival S and doorway D.](https://raw.githubusercontent.com/mahghuuuls/origin-house/main/docs/guide/floor-plan.png)

*Each square is one block. A is on the floor and B is on the roof. The letters are labels for this guide. You don't need to place marker blocks.*

### 2. Capture the build

**Use your own coordinates in every command.** Enter one line at a time in chat. After the export name `cabin`, enter A and then B. Both corners count.

~~~text
/structureabstractions capture cabin -48 40 -204 -34 46 -194
~~~

For shared starting supplies, fill a chest before capture and add `contents` at the end of the command. Otherwise ordinary chests start empty. Supplies taken by players stay gone after a restart. On servers, spawn protection can restrict access.

### 3. Choose where players arrive

Stand at S with a solid floor under you and two blocks of open space for your feet and head. Check your facing on F3. Declare exactly one `spawn` marker at your feet. Its direction turns with the house.

![Side view showing the floor at Y 40, player at Y 41 and headroom at Y 42.](https://raw.githubusercontent.com/mahghuuuls/origin-house/main/docs/guide/side-view.png)

*The player looks north toward the crafting table. The exit is behind them to the south.*

~~~text
/structureabstractions declare cabin marker spawn -43 41 -198 north
~~~

### 4. Keep the room and doorway clear

Air in the captured house alone won't clear a hillside. Use two opposite corners for each `clear` box. The first line covers the interior between the walls, above the floor and below the roof. The second covers the two blocks of the doorway.

~~~text
/structureabstractions declare cabin clear -47 41 -203 -35 45 -195
/structureabstractions declare cabin clear -43 41 -194 -43 42 -194
~~~

Choose a straight, unobstructed walk from S to D. The `access` command takes four positions in order.

- **Walking space** goes from your feet at S to head height at D.
- **Supporting floor** goes from the block under S to the block under D. Leave these blocks out of the clear boxes.

~~~text
/structureabstractions declare cabin access -43 41 -198 -43 42 -194 -43 40 -198 -43 40 -194
~~~

### 5. Check and install the export

Run this in the building world.

~~~text
/structureabstractions validate export cabin
~~~

Look for `No problems`. This cabin should have one spawn marker, one supported route and two clear boxes. The report measures positions from corner A, so the marker appears at `5,1,6`.

Stop the game or server. Copy `cabin.nbt` and `cabin.sa.json` from `structureabstractions/exports/` in the building instance to `config/structureabstractions/templates/originhouse/` in the destination instance. Create the folders if needed.

In `config/originhouse.cfg`, set the template inside the existing `general` section or create it as shown. Leave both biome lists empty for the first test.

~~~text
general {
    S:template=originhouse:cabin
}
~~~

### 6. Try a new world

Restart and create a **new world**. Check that you face the right way and can walk out the door. Look for `Completed house` in `logs/latest.log`. If you start outside, check the log for the reason or see [Diagnose a missed start](https://github.com/mahghuuuls/origin-house/blob/main/PACK-GUIDE.md#diagnose-a-missed-start).

## Choose a biome

To restrict the house to plains, add this list inside `general` or edit the existing one.

~~~text
    S:biomeWhitelist <
        minecraft:plains
    >
~~~

The whole footprint must qualify, including the exit and supports. A blacklisted biome always takes priority over the whitelist.

The default [search limits](https://github.com/mahghuuuls/origin-house/blob/main/PACK-GUIDE.md#choose-how-far-to-search) allow up to 10,000 blocks from the original spawn and eight terrain sites. On some world generators, the search checks only part of the area beyond 2,048 blocks and can miss distant sites. If placement fails, vanilla spawn can be outside the selected biomes. Check the server log for the reason.

Restart and create another new world after editing. Changing the settings won't rebuild a house or retry a failed search in an existing world.

[Source code](https://github.com/mahghuuuls/origin-house)
