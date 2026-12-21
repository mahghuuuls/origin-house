# Build your own starting house

**Build by hand in Creative or use a house you already have.** A room made entirely from vanilla blocks works. You only need commands after you finish building.

Once your house is ready, use Structure Abstractions commands to save it, mark where players arrive and check the export. Then tell Origin House which export to place in a new world. Everyone shares one house and its supplies.

## 1. Build or choose a house

Install Origin House and [Structure Abstractions 1.2.0 or later](https://www.curseforge.com/minecraft/mc-mods/structure-abstractions/files/10451708) on the Minecraft 1.12.2 Cleanroom server or single-player instance. Players joining a dedicated server can omit both. Install any mods supplying blocks on both sides.

Use a Creative world with commands enabled, or work in a copy of an existing world where you can run commands. Leave `S:template=` empty in `config/originhouse.cfg` while building.

**Already have a house?** Choose a safe place to stand inside and a clear path to the door. Continue to [step 2](#2-find-the-capture-corners) with your own coordinates.

**Starting from scratch?** Try this simple layout in a flat area. Place each block as you normally would.

1. Lay a rectangular floor 15 blocks wide from west to east and 11 blocks deep from north to south.
2. Build the outer walls five blocks high above the floor. Leave a doorway one block wide and two blocks high in the south wall, six blocks from the west edge counting the corner as one.
3. Add a flat roof above the walls. The whole build is now seven blocks tall. Add some light and furnish the room however you like.
4. Walk four blocks north from the doorway. This is the example arrival spot. Leave the walk back to the door clear. If you like, place a crafting table three blocks farther north so players see it when they arrive.

The diagrams use this layout. Your house can be a different size or shape. The numbers below describe one build at a specific location. Even if you follow the same layout, use your own coordinates if you built elsewhere.

## 2. Find the capture corners

Open the debug screen with **F3**. Stand on a block and read the integer **Block** coordinates for your feet. The block directly under you is one lower on Y. Record all positions as **X Y Z**, including any minus signs.

Imagine a box around everything you want to save. Pick opposite corners, including the outer walls, floor, roof and any overhang. In the example, A is the northwest corner of the floor and B is the southeast corner of the roof. They are at different heights.

![Top view of a 15 by 11 house. Corner A is northwest, B southeast. Spawn S faces crafting table T to the north. The exit D is four blocks south of S.](docs/guide/floor-plan.svg)

*Each square is one block. A and B show the horizontal positions of the corners. The colored letters are guide labels only. No marker block is needed in the game.*

| Record | Example X Y Z | What to pick in your house |
| --- | --- | --- |
| A | `-48 40 -204` | Lowest corner, on the floor block itself |
| B | `-34 46 -194` | Opposite highest corner, including the roof |
| S | `-43 41 -198` | Open space at the player's feet |
| D | `-43 41 -194` | Open space at the bottom of the doorway |

## 3. Capture the house

Run the commands below one line at a time in chat. Substitute your own coordinates before pressing Enter. Pick a short lowercase export name. Here we use `cabin`. After the name, enter the three coordinates of A followed by the three coordinates of B. Both ends count. The example spans 15 blocks on X, 7 on Y and 11 on Z.

~~~text
/structureabstractions capture cabin -48 40 -204 -34 46 -194
~~~

To leave a few torches and some bread for the first arrivals, place them in a chest before capture and add `contents` to the end of the command. Otherwise, ordinary chests start empty. Everyone shares the same supplies. Vanilla spawn protection can restrict access on servers. To save a second version without replacing the first, use a fresh name and use that same name in all later steps.

## 4. Set the first arrival

Stand where you want new players to appear. Record your feet position S and check the direction you face on F3. Leave two blocks of open space above a solid floor. In this example the floor is at Y = 40, so the player's feet go at Y = 41.

![Side view. The feet and head occupy Y 41 and 42. The route runs south from the marker to the door above floor blocks at Y 40.](docs/guide/side-view.svg)

*The gold blocks show optional ceiling lights. The blue arrow shows where the player looks. The green arrow shows the way out. They can point in different directions.*

Declare exactly one marker named `spawn`. Replace `cabin` with your export name, then use S and the direction you chose. The marker and facing rotate with the house.

~~~text
/structureabstractions declare cabin marker spawn -43 41 -198 north
~~~

## 5. Keep the room and exit clear

An air block in the capture does not by itself remove terrain. A hillside could fill part of your room. Use `clear` to identify space that needs to stay open. Each line takes two opposite corners in the building world.

- The first box covers the room inside the walls, from just above the floor to just below the ceiling.
- The second covers the two air blocks in the doorway. Both have the same X and Z.

~~~text
/structureabstractions declare cabin clear -47 41 -203 -35 45 -195
/structureabstractions declare cabin clear -43 41 -194 -43 42 -194
~~~

Use `access` for the walk from S to D. Choose a straight, unobstructed path for your first test. This command takes **four positions** in order.

| Part | First corner | Opposite corner |
| --- | --- | --- |
| Walkable space | Feet at S, `-43 41 -198` | Head height at D, `-43 42 -194` |
| Supporting floor | Under S, `-43 40 -198` | Under D, `-43 40 -194` |

The first six numbers describe the open route. The last six describe the solid floor beneath it. Keep the support blocks out of your clear boxes.

~~~text
/structureabstractions declare cabin access -43 41 -198 -43 42 -194 -43 40 -198 -43 40 -194
~~~

## 6. Validate the export

Run this in the building world before copying any files.

~~~text
/structureabstractions validate export cabin
~~~

Look for `No problems`. For this example the report should show a 15 by 7 by 11 template, one spawn marker at `5,1,6` facing north, one access route with support and two clear boxes.

**Why did the coordinates change?** Commands use positions in the building world. The report measures from the template's minimum corner. From A, the marker is five blocks east, one up and six south. Keep using the world coordinates in your commands.

## 7. Install the export

Stop the game or server. Create the destination folders if needed. Copy `cabin.nbt` and `cabin.sa.json` from `structureabstractions/exports/` in the authoring game directory to these paths in the destination game directory. Leave capture metadata behind.

~~~text
config/structureabstractions/templates/originhouse/cabin.nbt
config/structureabstractions/templates/originhouse/cabin.sa.json
~~~

## 8. Select the house

Create or edit `config/originhouse.cfg` in the destination instance. Use one `general` section. The folder `originhouse` and file name `cabin` become `originhouse:cabin`. If you chose a different name, use it in both filenames and after the colon.

Start with the following settings. If you already have a `general` section, change its template line and leave both biome lists empty for the first test.

~~~text
general {
    S:template=originhouse:cabin
}
~~~

## Verify in a new world

Restart and create a **new** world. A superflat plains world is a simple first test. Keep the building world for future edits.

1. Join as a new player. Check that you appear at the spot you marked, looking the way you intended relative to the house. The whole house can turn during placement.
2. Walk to the exit. Check that the floor is solid and the doorway is clear.
3. Look for `Completed house` in `logs/latest.log`. Structure Abstractions may warn that the marker has no handler. Origin House reads it from the placement result.

If you start outside, see [Diagnose a missed start](#diagnose-a-missed-start).

## Optional biome filters

The setting above allows every biome. To limit the entire house footprint to plains, add these lines inside `general` or edit the existing list.

~~~text
    S:biomeWhitelist <
        minecraft:plains
    >
~~~

The blacklist takes priority over the whitelist. Every column in the rotated footprint must qualify, including access routes and supports. A marker in plains fails this whitelist if the doorway extends into forest.

## Choose how far to search

`searchRadius` measures straight-line horizontal distance in blocks from the original world spawn to the spawn marker. The boundary counts. The house can extend beyond that circle. Use a whole number from 1 to 10000.

- New configurations and files missing `searchRadius` use 10000.
- Existing values such as 512 and 2048 stay in effect. To limit the search to the inner area, set `S:searchRadius=2048`.
- A wider search can slow world creation. It cannot guarantee suitable terrain or the nearest house.

On a standard generator, Origin House can rule out distant areas before checking individual blocks. If the generator's biome data cannot safely rule out areas, the search checks up to 2048 directly and samples farther away. A distant site can be missed. Every selected footprint still gets the full biome check.

`siteLimit` is a separate terrain budget from 1 to 32, with a default of 8. A rejected biome costs no site. Trying several rotations at the same marker costs one site. A placement, a terminal error or an exhausted budget can end the search early. Raising this limit can generate many more chunks even if every site fails.

Restart after editing the settings and create a fresh world to try them. A save keeps its original decision, including a failed search. Raising the radius does not retry placement there.

## Diagnose a missed start

- For `House fallback`, read the reason in the server log. Check file names, template ID, installed blocks, biome IDs and marker. Revalidate the export in the authoring world.
- `No eligible biome footprint inside searchRadius 2048` means the search finished without finding a matching footprint. Check the biome lists or increase the radius.
- `Incomplete biome coverage. Fully searched 2048 blocks, requested 10000` means some distant areas went unchecked. The warning appears even with diagnostics off. It can include a terrain refusal or site-limit reason.
- `Exhausted siteLimit 8. Last refusal: terrain` means the search spent all eight sites. Check the slope, obstacles and building space. A `liquid` refusal can mean too much water. Consider a different biome or a larger site budget.
- Set `B:diagnostics=true` for a new test world to log the filters, marker attempts, patches skipped and final spawn. The biome filters apply only to house placement. If placement fails, the original vanilla spawn stays in effect, even in a blacklisted biome.
- An obstructed marker triggers a nearby safety search. If that fails, vanilla arrival applies. Unconfirmed interrupted placement does not trigger another build.
- To turn off placement for new worlds, leave `S:template=` empty and restart. Editing the configuration does not rebuild an existing house.
