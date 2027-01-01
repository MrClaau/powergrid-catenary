[![Also by the same author: Create: Power Grid Utilities, an add-on for Create: Power Grid with cable trays, breaker cabinets, floodlights, lights and switches](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/00-power-grid-utilities.jpg)](https://www.curseforge.com/minecraft/mc-mods/create-power-grid-utilities-addon)

**Updated to Create: Loconautics 0.1.5 beta.**

# Create: Power Grid Catenary

**Run your trains on real electricity, and run your railway like a real one.** This mod connects **Create: Power Grid** to **Create: Loconautics**: build the substation, hang the overhead line or lay a third rail, and the current itself drives your locomotive. Then signal the line, set routes from a control desk and let the on-board computer brake for the red signals.

![Electric locomotive at a station, both pantographs on the overhead line](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/20-locomotive-under-the-catenary.jpg)

![The track plan of a control desk, a turnout with moving switch blades and a signal at red with its balises and speed sign](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/19-signalling-collage.jpg)

## New since 0.12

The mod has grown from an electrification kit into a whole railway. If you are coming from 0.12, this is what has been added:

- **Signalling:** light signals that need power, balises in the track, speed signs, point machines and an on-board computer with braking curves, modelled on ETCS.
- **Traffic control:** a signal manager that works as an interlocking, and a control desk with a schematic track plan where you set whole routes with two clicks, by hand or automatically.
- **Train radio:** track antennas that report train speeds to the control desk, a radio link between far stations, and a handheld coverage meter.
- **Railway Track:** a new track, compatible with Create and Loconautics, with real rail profile, sleepers you can dress in any block, wide curves, gentle slopes and **turnouts with moving switch blades**.
- **More catenary:** diamond pantograph, black iron catenary with dark cantilevers, and rigid catenary for tunnels.
- **In-game help:** 15 Ponder scenes. Hold W on any item of the mod.
- **Loconautics 0.1.5** support, and Power Grid cables that follow the train through Nether portals.

![A signal at red and a speed sign at dusk, a train with its headlight on beyond them](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/34-signals-at-dusk.jpg)

## Straight into Power Grid, no FE

There is no FE (Forge Energy) anywhere in this mod, and no converter blocks or bridge mods in between. Pantographs, third rail shoes and the rails themselves are parts of **the same circuit** that Power Grid simulates for the rest of your base. While the train moves, its contact point moves along the circuit with it.

So the electrical rules apply to your railway too:

- **Voltage matters.** Too little and the train crawls. Too much and you burn out lamps and equipment.
- **Distance costs you.** Wire, third rail and track all have resistance, so the voltage drops as the train gets farther from the substation.
- **The circuit has to close.** Current reaches the train through the line and returns through the rails. No return, no movement.
- **Trains share the line.** Several trains on one section add up their current, and everyone gets less voltage.

## What you get

### Electrification

- **Catenary:** cantilevers that aim themselves at the track, messenger wire with droppers, twin contact wires, and zigzag on straights. In copper, or in black iron with dark cantilevers.
- **Rigid catenary** for tunnels: a steel bar hung from the roof, like in a metro.
- **Pantographs**, single arm or diamond, in 16 colours. They follow the wire, fold flat and spark at the contact.
- **Third rail** placed with two clicks. It follows curves, slopes and switches, and the train picks up power with a sprung shoe.
- **Return through the rails**, with their own resistance.
- **Roof transformer** that you wind yourself, so the line can run at a much higher voltage than the motor.
- **Carriage jumpers** that carry power to the next carriage when you couple it.
- **Train lights** in 7 colours: marker lights, and headlights with an adjustable beam. You fit the bulb by hand, and it burns out if you overdo the voltage.
- **Cab controls:** Loconautics gauges, switches, levers and buttons work with all of this.

### Track

- **Railway Track** with flat-bottom rail and separate sleepers. For Create it is one more of its tracks, so trains, stations, signals and everything in this mod work on it.
- **Sleepers in any block:** right click the track with a full block and the sleepers take its look, like a copycat.
- **Wide curves and long slopes**, up to 128 blocks from click to click, and rounder S-curves.
- **Real turnouts:** moving switch blades, a frog with wing rails, check rails and long sleepers. Level crossings get their flangeway gaps.

### Signalling and train protection

- **Light signals**, 1 block wide and 2 high, with lamps you can see from far away. They split the line into blocks and hold trains, and they go dark, and hold, without power.
- **Balises**, fixed or switched by a signal through an **LEU**, that tell the train what lies ahead.
- **Speed signs**, fixed or dynamic.
- **Point machines** that throw a switch and lock it while a train is on it, with a **direction indicator**.
- **On-board equipment:** a balise antenna, the **EVC** computer that enforces signals and speed limits with braking curves, and a low **cab display** that does not block the view.

### Traffic control

- **Signal manager:** wire the signals of a station to it and it works as the interlocking.
- **Control desk** with a live schematic plan, like a real CTC panel. Click a signal, click a destination, and the route is set. It also runs the stations that nobody is near.
- **Train radio** with track antennas, radio links between stations and a coverage meter.
- **CC:Tweaked** monitors can show and work the plan, with an API for your own programs. Optional.

Everything can be crafted in survival, and every part has a **Ponder scene**: hold W on the item.

![A locomotive with its headlight on beside a station platform in the evening](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/33-evening-at-the-platform.jpg)

---

# A tour of the railway

## The overhead line

![A pantograph pressed against the contact wire under a cantilever](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/22-pantograph-on-the-wire.jpg)

The pantograph rises until it touches the contact wire and follows it along curves and through switches. Hang the wire between 0.75 and 3.75 blocks above the pantograph and it does the rest.

![Roof of a locomotive with two pantographs and a roof transformer](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/23-roof-equipment.jpg)

On the roof of this locomotive: two pantographs and, between them, a roof transformer wound 220 to 10. With 5300 V on the line it gives 240 V for the headlights and the rest of the train.

## Railway Track

![Railway Track at rail level: flat-bottom rails on concrete sleepers, a signal and a track antenna beside it, a station ahead](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/32-railway-track.jpg)

Railway Track is crafted from iron sheets and smooth stone, or swapped one for one with Create's track. Inside it is the same track, so you place it the same way and can mix the two.

- **It uses all the room you give it.** Leave 40 blocks on each side of a corner and you get a curve of 40 blocks of radius, where Create's would be 8. Hold the sprint key for Create's tight curve.
- **Slopes are spread** over the whole stretch instead of a few blocks, and 45° block ramps get a rounded foot and top.
- **S-curves are rounder:** the tightest point comes out 25 to 40 % wider than Create's with the same ends.

![The same 90 degree turn seen from above: Create track with a radius of 8 blocks, Railway Track with a radius of 40](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/41-wide-curves.jpg)

Right click the track with any full block to dress its sleepers. A second click spreads the look along the line. The block is not used up, and an axe brings back the concrete ones.

![Sleepers of spruce log, deepslate, oak and spruce planks on Railway Track](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/40-sleepers.jpg)

![A turnout of Railway Track from above: switch blades, frog and check rails, with a train coming over it](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/35-turnout-blades.jpg)

On Railway Track a point machine draws the whole turnout: the two switch blades, which move with it, the frog where the inner rails cross, the check rails and the long sleepers under both tracks. Without a machine, the switch stand of Steam 'n' Rails does the same.

![The blades of a turnout, set straight on the left and diverging on the right](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/43-switch-blades.jpg)

![A turnout from above: blades, closure rails, frog and check rails on long sleepers](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/42-turnout-from-above.jpg)

## Signals, balises and speed signs

A light signal is placed like Create's: click the track, then the spot beside it. Hang it on a Create girder and give it 120 V.

- **Red** if the block behind it is occupied, **yellow** if the next signal is at red, **green** if both are clear.
- **No power means stop.** A dark signal holds trains just like a red one.
- **Junctions are interlocked:** when several signals lead into the same block, only one opens at a time.
- **Balises** are the yellow boxes between the rails. A fixed one always says the same: a speed limit, or where ETCS starts or ends. A switchable one repeats what its signal shows.
- **Speed signs** inform the driver. Link one to a balise and the train knows the limit too.

![A speed sign and a light signal at red beside the track, balises between the rails, a train beyond them](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/25-signals-and-balises.jpg)

![A train coming over a turnout of Railway Track, with its point machine and direction indicator](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/26-turnout-and-point-machine.jpg)

The **point machine** finds the nearest switch by itself. You throw it with the wrench, with redstone or from the control desk. It closes the other way for every train, driven by hand or by schedule, and it will not move with a train on top.

## On board: the EVC and the cab display

The train equipment goes on a Loconautics train and needs no wiring: you join the parts with the Signalling Linker.

- The **balise antenna**, under the floor, reads each balise as the train passes over it.
- The **EVC** works out the permitted speed from what the balises say about the next 400 blocks: signals, speed limits and switches. It warns at 3 km/h over the limit and brakes at 6.
- **Braking curves:** it starts slowing down in time to stop before a red signal, and on a Loconautics train it holds the speed just under the limit by itself.
- Its two systems, signal protection and speed control, can be **isolated** separately. With both off, the driver is on their own.
- The **cab display** (DMI) shows the speed, the permitted speed, the next signal and switch with their distance, and the braking curve.
- Each player chooses **km/h, mph or blocks per second** for what they see.

## The control desk

![A signal manager, a control desk and a wall of CC:Tweaked monitors, all showing the track plan](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/27-control-desk.jpg)

In a real station nobody throws switches and clears signals one by one. The dispatcher says "this train, to track 2" and the interlocking does it, if it is safe. Here it is the same:

1. Put a point machine on each switch, a signal on each track before the junction and another after it.
2. Place a **signal manager** and give it 120 V.
3. Join the yellow terminal of each signal to the manager with **control cable**. The cable can go from signal to signal. The switches need no cable: the manager finds them.
4. Place a **control desk** and join its grey terminal to the manager.

![The plan of a loop line with a passing siding and two trains, with signal S1 chosen and its two routes on offer](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/28-route-plan.jpg)

The plan is schematic, like a real CTC panel: every section has the same length, the tracks of a station are drawn one above the other, and a line that loops is cut and drawn straight. Each train sits in the section it occupies.

- **To set a route**, click the signal and then the number of the destination. The manager throws the switches, locks them and clears the signal. If the way is occupied, the request waits.
- **Automatic or by hand:** each signal has its own mode. In automatic, trains get their route in order of arrival.
- **Click a train** to see its vehicles, the signal ahead, its Create or Loconautics schedule and what it reports by radio.

![The plan with a train chosen: its vehicles, the signal ahead, its schedule and its radio](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/29-train-details.jpg)

With **CC:Tweaked** installed the plan also runs on its monitors, by touch. Put an advanced computer next to the desk, monitors next to the computer, and type `railplan`. Desk, manager, signals and antennas are peripherals, so you can write your own dispatcher.

## Train radio

![A track antenna on its girder mast, with a white panel to each side, beside a signal and the control desk](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/30-track-antenna.jpg)

The track only knows whether a block is occupied. The speed is known only to the train, which has to say it by radio.

- Put a **train radio antenna** on the train and link it to the EVC.
- Put **track antennas** along the line, on girder masts, and wire them to the manager like a signal. Each one hears trains within 128 blocks.
- **Far stations by radio:** give two track antennas the same frequency, two items as in a Create redstone link, and the signals wired to one belong to the manager of the other. Up to 128 blocks from antenna to antenna, and they repeat each other: with three in a row, the signals at one end reach the manager at the other.
- The **signal concentrator** joins the cables of several signals into one.
- The **coverage meter**, in your hand, tells you whether the radio reaches where you stand, and from which antenna.

![The line at sunset: catenary, a station and a train in the distance](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/31-line-at-sunset.jpg)

---

# Quick guide

## 1. The circuit

```
substation (+) -> cantilever -> catenary -> pantograph -> motor
substation (-) <- rail bond  <- rails    <- rail return contact <- motor
```

With third rail it works the same way: the rail replaces the catenary and the shoe replaces the pantograph.

## 2. Build the line

![Catenary along the track](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/50-catenary-line.jpg)

1. Put up **poles** beside the track, about every 20 blocks (48 at most). Place them closer together in curves.
2. Click the side of each pole with a **Catenary Cantilever**. It finds the track and sets its own reach and angle. Hold right click on it to adjust it.
3. Join the cantilevers with **Catenary Wire** and connect the first one to the (+) of your substation.
4. Place a **Rail Bond** right next to the track and connect it to the (-).

In a tunnel, hang **Rigid Catenary Mounts** under the roof, 12 blocks apart at most, and join them with **Rigid Catenary**.

![Rigid catenary under the roof of a tunnel](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/45-rigid-catenary.jpg)

## 3. Build the locomotive

1. Put the **Pantograph** on the roof, with two free blocks in front of it so it can fold.
2. Put the **Rail Return Contact** under the train.
3. Wire pantograph → Power Grid motor → return contact, and let the motor turn a Loconautics Bearing Axle.
4. Assemble the train. The pantograph rises on its own.

**A good first setup:** a 150 V line and one motor. In our tests, a small locomotive ran at about 9 blocks per second on 208 W.

## 4. Or use third rail

![Third rail shoe running on the rail](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/51-third-rail-shoe.jpg)

Click beside the track with the **Third Rail**, walk along it and click again. Posts, curves, ramps and the gaps at switches are done for you. Then place a **Third Rail Shoe** on each side of the train, level with the bogeys, and wire both to the motor.

![Two third rail sections fed separately](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/52-third-rail-sections.jpg)

You can split the line into sections and feed each one separately. Be careful if they have different voltages: two connected shoes that touch both sections at once will join them **through your train**. With 150 V on one side and 120 V on the other we measured 110 A, more than a copper wire can take.

## 5. Keep the voltage up

This is what a 30 kW train loses in the catenary and the rails, 500 blocks from the substation:

| Line voltage | Current | Voltage lost in the line | Power lost in the line |
| --- | --- | --- | --- |
| 250 V | 120 A | 21 V | 2520 W |
| 3000 V | 10 A | 1.75 V | 17.5 W |

That is why real railways use high voltage, and why it pays off here too. You can also feed the line from both ends or add a second substation.

![Roof transformer](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/53-roof-transformer-winding.jpg)

To use a high voltage line, put a **Roof Transformer** between the pantograph and the motor and wind it with copper wire. The ratio of turns is the ratio of voltages: 216 turns on the line side and 18 on the motor side turn 3000 V into 250 V. Watch its temperature, because it burns out if you overload it.

## 6. Power the whole train

![Carriage jumper between two coupled carriages](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/54-carriage-jumper.jpg)

Place a **Carriage Jumper** on the end wall of each carriage, next to the knuckle coupler. Couple them and the cable plugs itself in. Uncouple them and the carriage loses power. Only the locomotive needs a pantograph, and you can run a second jumper beside the first to carry another voltage.

## 7. Drive from the cab

![View from the cab of a locomotive: gauges and switches over the windscreen, the controller on the desk and the track ahead](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/24-cab-view.jpg)

- Click a pantograph, a shoe or a roof transformer with a Loconautics **gauge**, then place it in the cab. It can show voltage, current or power, and also temperature for the transformer. Hold right click on it to set the maximum of the needle.
- Click a pantograph, a shoe or a light with a Loconautics **switch, lever or button** to control it from the cab. A lever can dim the headlights or tilt them.

![A locomotive with its headlight on at a platform at dusk](https://raw.githubusercontent.com/MrClaau/powergrid-catenary/main/docs/curseforge/21-platform-at-dusk.jpg)

Lights run on the train's own power: 240 V for headlights and 120 V for marker lights. Wire two marker lights in series on a 250 V supply, because one alone will burn out. A new light comes without a bulb: right click it with a Power Grid light bulb.

---

# Requirements

Minecraft **1.21.1** with **NeoForge**. Install it on both the server and the client.

| Mod | Tested with | Needed for |
| --- | --- | --- |
| [Create](https://www.curseforge.com/minecraft/mc-mods/create) | 6.0.10 | Required |
| [Create: Power Grid](https://www.curseforge.com/minecraft/mc-mods/power-grid) | 0.6.2 | Required: all the electricity |
| [Create: Loconautics](https://www.curseforge.com/minecraft/mc-mods/createloconautics) | 0.1.5 beta | The trains, the couplers and the cab panel. Version 0.1.5 or later |
| Create: Steam 'n' Rails | 0.2.0 | Optional: its tracks work too, and its switch stand draws the turnouts |
| CC:Tweaked | 1.122.0 | Optional: the track plan on its monitors |
| LambDynamicLights | 4.8.11 | Optional: headlight beams |

**Good to know**

- The trains are Loconautics trains. Standard Create trains are not powered by this mod, but they do obey its signals and point machines.
- **Updating from 0.12:** this version needs Loconautics 0.1.5 or later. If you also use Copycats+, Loconautics 0.1.5 asks for Copycats+ 3.0.11 or later.
- Lights placed in older worlds keep their bulb.
- Signal managers keep working where nobody is. Routes, point machines and signals carry on in unloaded chunks, and the control desk still shows the trains there and lets you set their routes. Only the radio data of a train, such as its speed, needs the train to be loaded.
- Power Grid motors do not regenerate, so braking returns no energy to the line.
- Loconautics is in beta. Back up your world before adding or updating mods.
- The mod is in English and Spanish.

# Links

- [Source code and bug reports](https://github.com/MrClaau/powergrid-catenary)
- [Full guide, in Spanish](https://github.com/MrClaau/powergrid-catenary/blob/main/docs/GUIA.md)

This is an unofficial addon, not affiliated with the Create, Power Grid or Loconautics teams. Thanks to all of them for the mods that make it possible.
