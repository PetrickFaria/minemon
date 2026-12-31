# Minemon

Minemon 2.22 · Minecraft Java 1.21.11 · NeoForge 21.11.48 · Java 21 · GeckoLib 5.4.7 · mod ID `minemon_gen1`.

The Minemon 2.22 development build registers 413 species across Kanto, Johto, Hoenn, Sinnoh, Unova, Kalos and Paldea. In the PokéC, the **Capturados** view filters individual Pokémon by the National Pokédex number of their species. The playable roster follows National Pokédex numbering, including the planned gaps, in `data/minemon_gen1/runtime_species.json`. The full 1,025-entry reference catalog remains in the source tree. The mod runs with NeoForge and GeckoLib. See the [2.22 report](docs/port/minemon-2.22.md), [2.21 report](docs/port/minemon-2.21.md) and [asset licenses](ASSET_LICENSES.md).

## Build and validation

Install Java 21 and Python 3 with Pillow. Use the Gradle 8.14.3 wrapper in this branch.

```bash
./gradlew jar test
./gradlew runGameTestServer
xvfb-run -a ./gradlew runClient -PstartupCheck
```

Install `build/libs/minemon-2.22-1.21.11-neoforge.jar` and GeckoLib 5.4.7 for NeoForge 1.21.11 on the client and server. JLayer ships inside the distribution. Client and server fixtures are excluded from the JAR. Use a fresh world or a separate copy for migration tests. See the [2.20 breeding guide](docs/port/minemon-2.20.md) and the [original port evidence](docs/port/README.md).

## Generation namespace

The registered ID is `minemon_gen1`. Runtime models, textures, animations, egg models and translations are copied from the preserved source asset tree into `assets/minemon_gen1/`; the original `assets/minemon/` extraction remains intact in the source. Existing worlds with the old `minemon` ID have not been verified for migration.

## Shared companion behavior

- Bone interaction uses the existing configurable taming probability, consumes one bone outside Creative, assigns the vanilla owner UUID and orders sitting.
- Owner interaction toggles sitting. Vanilla owner defense, owner attack assistance and follow/teleport goals remain in place.
- Wild creatures have no spontaneous target-selection goal. Retaliation expires after 20 seconds, excessive chase distance or prolonged unreachable navigation.
- Owner UUID checks prevent friendly retaliation. Sitting blocks following and distant attack movement. Vanilla NBT stores taming, owner and sitting state; the optional sleep pose state is synchronized and persisted as well.
- Survival or Adventure mode is required to validate player retaliation. Creative and Spectator players remain protected by Minecraft's normal targeting rules.

## Animation compatibility

Original animation files remain untouched in source. During resource processing, runtime copies normalize the Bedrock `q.anim_time` alias to GeckoLib's `query.anim_time`. GeckoLib's native continuous timing is retained for expression-only loops. Model, texture and animation paths are chosen explicitly per species. A secondary blink controller is kept separate from body locomotion and stops during movement/attacks. Physical attack clips are triggered after a successful melee hit. When an approved source clip is absent, runtime processing adds a conservative species-specific run variation from that model's walk clip, plus sit, sleep, or short physical pose clips using only bones present in that species' geometry.

The current runtime roster is listed in `data/minemon_gen1/runtime_species.json`. Its six common state mappings are idle, walk, run, sit, sleep and attack. Original clips are preferred; generated runtime copies are reported as compatibility adaptations and leave the source artwork unchanged.

`tools/audit_candidates.py` records model/animation bone matching, event structure, UV dimensions and actual animated locomotion. Optional Jolteon cry has invalid bone references and is omitted only from the prepared runtime copy; the original source is preserved. Species with unsupported events, missing bones, only static poses or unvalidated locomotion remain unregistered.

## Assets and future species

Read [ASSET_LICENSES.md](ASSET_LICENSES.md). Artwork credit: Cobblemon Assets contributors, CC BY-NC 3.0; noncommercial use only, with retained notices and attribution. Pokémon trademarks are separate.

To enable an audited batch, run `python3 tools/enable_batch.py` with the complete intended species list, then validate, compile, run the server/client tests and inspect the JAR before enabling another batch. This generates explicit runtime definitions, egg models and translations without extracting or rewriting the original asset library. Original extraction tools remain available for provenance; this correction does not rerun extraction.
