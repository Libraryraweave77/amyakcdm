# Mega Mountains (NeoForge 1.21.1)

Colossal expedition mountains with real mountaineering hazards. This repository holds the mod as a buildable
ModDevGradle project. Version 1.15.1 was reconstructed from the released MIT-licensed jar (sources decompiled with
Vineflower, resources copied verbatim); 1.16.0 adds the mountain atmosphere on top of it.

## Build and run

Requires JDK 21.

    ./gradlew build        # jar in build/libs/
    ./gradlew runClient
    ./gradlew runServer

A built jar of the current version is kept in `dist/`.

## Radio, falls and injuries (1.17.0)

- **Walkie-talkie** (`megamountain.Radio`, `megamountain.radio`). Voice is carried by
  [Simple Voice Chat](https://github.com/henkelmax/simple-voice-chat), an optional dependency: without it the set
  works but is mute. Hold use to talk, sneak and use to change channel (1 to 8). Half-duplex, one voice per channel:
  a keyed set hears nothing, and keying up while someone in reach is talking is refused. Signal falls with distance
  (`radioRange`, default 1000 blocks), with every stretch of mountain between the two sets and in snow and blizzards;
  a weak signal hisses and drops out. Those standing beside a listener hear the set's speaker. The durability bar is
  the battery (faster drain in storms); right-click the set with redstone in the inventory to recharge it.
- **Free fall** (`megamountain.Freefall`, client `FallFx`). Air drag gives a terminal speed of about 54 m/s instead of
  vanilla's 78; movement keys track across the face while falling; striking the wall at speed costs health and
  injuries and sends the faller tumbling: no steering for a moment, and a worse landing. Only on a mountain.
- **Injuries** (`megamountain.Injuries`). Head, ribs, each arm and each leg carry a bruise, a sprain or a break
  (head: dazed to severe concussion) depending on how hard and how the body landed; open wounds bleed. Legs cost
  speed, jumping and footing; arms and ribs grip strength and stamina; a concussion the clear view. Injuries heal
  with time and rest, a break through a sprain. The first aid kit (hold use) stops bleeding, splints and shortens
  healing; a companion's care still helps without one.
- **Injury overlay** (client `StatusHud`): a small grey figure in the bottom right corner, shown only while hurt,
  with one row per injury (severity pips, time left, a bar that runs down as it heals) and the walkie-talkie state above it.
- 1.17.1: the walkie-talkie is a 3D model in the hand (built by `tools/walkie_model.py`) and is raised to the mouth while keyed.
- `tools/item_sprites.py` regenerates the two item sprites. The network protocol version is 11.

## Rope and climbing (1.16.1)

- The rope unclips itself from a Piton once the climber's feet are `pitonReleaseHeight` blocks above it (server
  config, default 3, 0 turns it off); with no Piton left it runs to the partner again.
- Changing what holds the rope (Piton to partner, or a new partner) measures the rope afresh instead of pulling the
  climber to the old length, and the end of the partner rope also stops a climber on the wall or clipped to a Piton,
  so a team no longer drifts far enough apart to come untied.
- In third person a climber's feet step onto the holds their hands have left.
- `tools/icon.py` regenerates the mod icon (`megamountain.png`).

## Atmosphere (1.16.0)

- `megamountain.atmos.Sky` is the weather model: a pure function of the mountain, the clock and (optionally) vanilla
  weather. The server sends it once a second to players on a mountain; `megamountain.atmos.Air` reduces it on the
  client to what the local player stands in. The existing four-state `Weather` still drives every hazard.
- Client side, all in `megamountain.client`: `Weatherfall` (precipitation, mist, breath, surface motion), `Clouds`
  (cloud deck, high cloud, summit banner), `SkyFx` (halo, sundogs, rainbow, alpenglow belt, aurora, meteors), `Light`
  (light-map tint), `Lens` (goggles), `ClimbBody` (third-person climbing and camera), `Ambience` (audio).
- Server config `megamountain-common.toml`: `weatherMode` (`MEGAMOUNTAINS_ONLY`, `VANILLA_COMPATIBLE`, `VANILLA_ONLY`)
  and `weatherDimension`. Client config `megamountain-client.toml`: `quality` (`LOW` to `ULTRA`, or `CUSTOM`) and
  switches for weather, effects, audio and performance; also reachable from the Mods screen.
- Commands (operators): `/megamountain weather <kind>`, `/megamountain sky <none|aurora|meteors>`, and
  `/megamountain air` for a readout of the air where you stand.
- `tools/particle_sprites.py` regenerates the particle sprites.
