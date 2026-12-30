# Changes since 0.12.0

**Needs Create: Loconautics 0.1.5 or later.** If you also use Copycats+, Loconautics 0.1.5 asks for Copycats+ 3.0.11 or later.

## Signalling

- **Light signals**, 1 block wide and 2 high, hung on a Create girder. They need 120 V, split the line into blocks and hold trains at red. Without power they go dark, and a dark signal is a stop.
- Signals that lead into the same block **interlock**: only one opens at a time, at junctions and on single track.
- **Balises** between the rails: fixed ones for a speed limit or the start and end of ETCS, and switchable ones that repeat their signal through an **LEU**.
- **Control cable** with 16 channels, for everything above.
- **Speed signs**, fixed and dynamic. Linked to a balise, they tell the train the limit, to inform the driver or to enforce it.
- **Point machine** that finds the nearest switch, closes the other way for every train and will not move with a train on top. Set by wrench, redstone or control channel. With a **direction indicator**.
- **On-board ETCS** for Loconautics trains: balise antenna, **EVC** and a low **cab display** (DMI). The EVC enforces signals and limits with **braking curves** worked out from the next 400 blocks of line, holds the speed under the limit by itself, and has a redstone brake output.
- Signal protection and speed control can be isolated separately on the EVC.
- Each player sees speeds in km/h, mph or blocks per second.

## Traffic control

- **Signal manager:** an interlocking for the signals you wire to it, up to 24. It finds the point machines between them by itself.
- **Control desk** with a live schematic plan, like a CTC panel. Click a signal and a destination to set a route, by hand or automatically. Routes wait if the way is occupied and can be cancelled. Several desks side by side make one wide screen.
- Managers are saved with the world and **keep working in unloaded chunks**: routes stay set, point machines move, signals hold and release trains, and the desk shows the trains there and lets you set their routes. Only the radio data of a train needs the train to be loaded.
- Click a train on the plan to see its vehicles, the signal ahead, its Create or Loconautics schedule and what it reports by radio.
- **Train radio:** a radio antenna on the train and **track antennas** on girder masts, with a range of 128 blocks, tell the desk the speed of each train. A train with its speed control isolated goes silent.
- **Radio link:** track antennas with the same two-item frequency talk to each other, up to 128 blocks apart and as repeaters, so one manager can run the signals of a far station.
- **Signal concentrator:** joins the control cables of several signals into one.
- **Coverage meter:** a handheld that tells you whether the radio reaches where you stand, and from which antenna.
- **CC:Tweaked** (optional): the plan runs on advanced monitors, by touch, with the `railplan` program. Desk, manager, signals and antennas are peripherals for your own programs.

## Railway Track

- A new track, compatible with Create's and with Loconautics, with flat-bottom rail and separate sleepers. One Create track makes one Railway Track, and back.
- **Sleepers in any block:** right click with a full block, like a copycat. A second click spreads it along the line, an axe undoes it.
- **Wide curves and long slopes:** the track uses all the room between the two clicks, up to 128 blocks. Hold sprint for Create's tight curve.
- **Rounder S-curves**, 25 to 40 % wider at their tightest point.
- **Rounded foot and top** on 45° block ramps.
- **Real turnouts** with a point machine: switch blades that move, frog with wing rails, check rails and long sleepers. The switch stand of Steam 'n' Rails draws them too.
- **Level crossings** of two Railway Tracks get their flangeway gaps.

## Catenary, pantographs and lights

- **Diamond pantograph**, in 16 colours.
- **Iron catenary wire**, black and a worse conductor, with a **dark cantilever** to match.
- **Rigid catenary** for tunnels, between mounts hung from the roof.
- **Light bulbs:** train lights are crafted without a bulb. Right click with a Power Grid light bulb to fit it, with an empty hand to take it out. The glass shows whether it is empty, good or burnt. Lights from older worlds keep their bulb.
- Third rail shoes keep contact through tight curves and turnouts, and the rails of a siding can be asked for from before the switch.
- New models and textures for pantographs, signals, balises and cabinets.

## Compatibility

- **Loconautics 0.1.5:** gauges, switches, levers and buttons work on its new cab panels.
- **Nether portals:** when Loconautics takes a train through a portal, or puts it back on the rails, the Power Grid cables of the train go with it instead of staying behind.

## Help

- **15 Ponder scenes**, in English and Spanish. Hold W on any item of the mod.
