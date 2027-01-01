# Third-party asset notices

The bundled Bulbasaur and other extracted Cobblemon artwork and data assets come from the user-provided Cobblemon 1.5.2 JAR. The upstream Cobblemon Assets project states that its assets are licensed under **Creative Commons Attribution-NonCommercial 3.0 Unported (CC BY-NC 3.0)**: https://gitlab.com/cable-mc/cobblemon-assets/-/blob/master/LICENSE

The original per-model `license` notices have been retained under `src/main/resources/assets/minemon/licenses/pokemon/` where they existed. Those notices do not name an individual creator. Credit: **Cobblemon Assets contributors**. These files are included for the user's private, non-commercial development build. Do not publish or sell a build containing them without checking the applicable permissions and attribution for every asset. The CC license does not grant Pokémon trademark rights.

The Cobblemon root software license (MPL 2.0) is not applied to the extracted art assets. No Cobblemon classes or source code were copied. The license for Minemon's new source code has not been set in this milestone.

## Runtime adaptations in this update

The selected per-model notices were compared and contain the same license text (SHA-256 `fb8e971d1895863ec9fc5f3cfc526c64af980bd6c93d0a1615c7969df46a6660`). Canonical license: https://creativecommons.org/licenses/by-nc/3.0/. Artwork title/source: Cobblemon Assets, from the user-provided Cobblemon Forge 1.5.2 JAR; attribution remains Cobblemon Assets contributors.

Minemon adapts copied animation JSON at build time: `q.` Molang aliases become `query.`, expression-only clips receive explicit durations, and Jolteon's optional cry clip with absent bone references is omitted from the runtime copy. Original animation files remain in source. Geometry and texture artwork are not replaced. These are compatibility adaptations by the Minemon project, without endorsement by the original contributors. All selected model notices and this attribution file accompany the distributable JAR.

## Charmander Cobblemon 1.8.2 pilot

The Charmander pilot additionally uses the user-provided Cobblemon Fabric 1.8.2 JAR (`Cobblemon-fabric-1.8.2+1.21.1.jar`): its geometry is retained under `src/main/resources/assets/minemon/geo/charmander_cobblemon_1_8_2/`, the base texture under `src/main/resources/assets/minemon/textures/pokemon/charmander_cobblemon_1_8_2/`, and animation JSON under `src/main/resources/assets/minemon/animations/charmander_cobblemon_1_8_2/`. The source model license is included at `assets/minemon/licenses/pokemon/charmander/cobblemon-1.8.2-model-license.txt`. The per-model notice matches the CC BY-NC 3.0 notice retained for the original Charmander assets (SHA-256 `fb8e971d1895863ec9fc5f3cfc526c64af980bd6c93d0a1615c7969df46a6660`). Credit remains **Cobblemon Assets contributors**; the source project license is linked above.

The runtime copy adapts Bedrock `q.` aliases to GeckoLib 3's `query.` names and flattens Bedrock `pre`/`post` plus `lerp_mode` keyframe objects to their source `post` vector (or `pre` when no `post` exists). GeckoLib 3.1.40 then interpolates between the original time/value anchors; the source Catmull-Rom tangents do not have a direct GeckoLib 3 equivalent. Unsupported Bedrock `locators` metadata is removed from the runtime geometry copy; the original geometry JSON retains it. These compatibility steps are scoped to the Charmander copy. It keeps the Cobblemon ground idle and ground walk channels and adds a GeckoLib-compatible finite flame mesh where the supplied tail flame uses zero-width planes. The flame is attached to the source `fire` bone and its visual center keeps the approved local offset from that bone's pivot. The source walk arm rotations already contain the inward rest pose, so the legacy arm-offset patch is skipped for this pilot model. The Minemon-only accelerated walk fallback is not added for Charmander: the source defines no terrestrial `ground_run` clip, so the pilot selects its ground walk at higher entity speeds. These changes are clearly limited to the Charmander pilot model; the original Charmander source files and all other species assets remain intact.

The geometry, texture, and animation are adapted works and remain subject to the source CC BY-NC 3.0 terms. The Minemon JAR containing them is intended for non-commercial testing and must include this attribution plus the per-model license notice.

## Cobblemon Fabric 1.8.2 batch 1 (#001-#010)

The active runtime model, texture, and animation copies for Bulbasaur, Ivysaur, Venusaur, Charmander, Charmeleon, Charizard, Squirtle, Wartortle, Blastoise, and Caterpie now come from the user-provided `Cobblemon-fabric-1.8.2+1.21.1.jar`. The extracted per-model license notice is retained under each species directory at `assets/minemon/licenses/pokemon/<species>/cobblemon-1.8.2-model-license.txt`; the corresponding notices and this attribution are packaged in the JAR. Credit remains **Cobblemon Assets contributors** under the source notice. Minemon does not include Cobblemon Fabric code.

The selected gendered rigs for Bulbasaur, Ivysaur, and Venusaur are the source female variants because the Minemon entity model currently has no gender-specific renderer. All ten source geometry and animation JSONs are preserved as extracted. Runtime adaptations are marked in the batch report and include GeckoLib 3 Molang aliases/keyframes, unsupported locator metadata removal, model-specific bone-channel filtering, and conversion of the three fire-starter flame planes to finite, UV-backed meshes attached to their source flame bones. Charmander alone adds a separate continuously looping tail-flame bone animation. These adaptations do not overwrite the original Minemon asset paths.

Cobblemon `ground_run` is selected only for Venusaur, Charizard, and Blastoise, for which the source pose configuration references that state. Squirtle and Wartortle contain `ground_run` clips in their animation JSONs but have no Gen 1 poser reference in this source JAR, so Minemon does not infer a run selector for them. Their movement remains the source `ground_walk` at higher speeds. This distinction avoids treating an unreferenced clip as an established state.

## Cobblemon Fabric 1.8.2 visual recovery: Mew and animated fire overlays

The Mew geometry, base texture, and animation JSON were extracted from Cobblemon Fabric 1.8.2 (`Cobblemon-fabric-1.8.2+1.21.1.jar`, SHA-256 `cae8ac328b61354fbe415208b8c6ffc12e7155094d0a87082e85e7914fb380c2`). The original asset files and hashes are recorded in `runtime_species.json`; the source license notice is retained at `assets/minemon/licenses/pokemon/mew/cobblemon-assets-license.txt`.

The four normal animated fire overlay frames for Ponyta and Rapidash were also extracted from that archive and are retained under each source texture directory. The runtime renderer applies these existing images to the source fire bones using their original UV coordinates and transforms. This is a technical rendering adaptation; it does not replace the underlying geometry or add fire meshes. Credit: **Cobblemon Assets contributors**. These visual assets remain under the upstream CC BY-NC 3.0 terms linked above; the built JAR is a non-commercial development artifact and includes this notice.

The Gastly `ghostly_smoke` effect uses the original Cobblemon Fabric 1.8.2 particle sheet `assets/cobblemon/textures/particle/generic/smoke/smoke.png` from `Cobblemon-fabric-1.8.2+1.21.1.jar` (archive SHA-256 `cae8ac328b61354fbe415208b8c6ffc12e7155094d0a87082e85e7914fb380c2`; source texture SHA-256 `ae6b0f7aba6209c14202cbedfac44e9d56ccfac323f0e9af052a3a0c169a593b`). Its six 16×16 frames are retained unchanged as Minemon particle textures. The client adapter follows the source idle/walk emitter rate (two 10 particles/s emitters), 0.8 s lifetime, 0.34 disc radius, purple tint gradient, and `variable.shrink` size curve. Credit: **Cobblemon Assets contributors**; upstream assets remain under CC BY-NC 3.0. This distribution is a non-commercial development artifact.

### Cobblemon 1.8.4 Johto visuals

The additional models, animation tracks, base textures and shiny textures come from
[Cobblemon 1.8.4 for NeoForge](https://modrinth.com/mod/cobblemon/version/xsVHrAsY).
Original artwork is credited to the Cobblemon team and its contributors.
The [generation 2 source directory](https://gitlab.com/cable-mc/cobblemon-assets/-/tree/master/blockbench/pokemon/gen2)
contains the CC BY-NC 3.0 notice and the original art project files.
Species-local notices in the archive match that license. The license is packaged
at `assets/minemon_gen1/licenses/pokemon/johto/cobblemon-assets-cc-by-nc-3.0.txt`.
Minemon adapters retime tracks, add channels on existing joints and translate
Bedrock keyframes for GeckoLib. The models and textures are copied from the selected
base variants. See [archive member paths, checksums and clip attributions](docs/port/cobblemon-1.8.4-audit.json).

## Minemon 2.22 regional artwork

The regional expansion reuses artwork from the public Cobblemon NeoForge 1.8.4
edition, adapted to Minemon's entity and animation controllers. The CC BY-NC
3.0 notices in the original generation folders and available species notices were
verified against the bundled license. The regional audit records the selected
archive members, SHA-256 digests and whether each clip is authored or adapted.
[Cobblemon contributors and artwork repository](https://gitlab.com/cable-mc/cobblemon-assets).

Yveltal uses the original Cobblemon art repository at the revision named in the
Kalos audit. The art is credited to Cobblemon Assets contributors under CC
BY-NC 3.0.

The Pokemans set is credited to Tontra and the Pokemans contributors under
CC BY-NC 4.0, including Shippou for shiny Groudon and Kyogre, and GhostUser
for shiny Zekrom. Minemon uses the base rigs and textures from the original
[v9.1 pack](https://modrinth.com/datapack/cobblemon-pokemans/version/YRMjzyUR).
Animations are adapted for GeckoLib. The CC BY-NC 4.0 legal code is bundled.

Dialga and Palkia use the art from [MysticMons v3.2.1](https://modrinth.com/datapack/mysticmons/version/n1gBFmIp),
credited to iMystxc. Jirachi and Meloetta use [Legendary Encounters v1.3](https://modrinth.com/datapack/legendary-encounters(cobblemon)/version/XKUiTYjA),
credited to rjsonic and its contributors. Both projects publish under MIT and
their notices are bundled. Darkrai comes from [Overgrown's Cobblemon: Darkrai](https://github.com/0vergrown/Cobblemon-Darkrai/tree/ec4291d1596ff2a57bae02b72a7c85a663921d99)
under CC0 1.0. Each species audit records the exact visual inputs and adaptations.

The base Deoxys and Genesect rigs, texture pairs and animation tracks come
from the [Legends & Myths 1.7 resource pack](https://modrinth.com/datapack/legends-myths/version/gznkKXv0)
by Multifruit and the Legends & Myths contributors. Their artwork is included
under CC BY-NC 4.0 with compatibility adaptations to the animation tracks.

Cresselia and Virizion use the base models, animation tracks, and both texture
palettes from [CavsCobbleMons 1.4](https://modrinth.com/datapack/cavscobblemons/version/j9azip42)
by Xcavalier and contributors under CC BY-NC 4.0. Minemon adapts the clips for
its movement and combat controller. The regional audit records the source
members and checksums.

The assets for the remaining 18 species, Shaymin's Sky Forme and Zygarde's
10% and Complete Formes come from
[PokecubeMobs by Thutmose and contributors](https://github.com/Pokecube-Development/PokecubeMobs/tree/a656c3bda3025495ae96e3dce06b349026492df4).
The upstream repository is dedicated to models and datapack resources and
publishes these assets under the MIT License. The verbatim notice is bundled
as `assets/minemon_gen1/licenses/pokemon/regional/mit-pokecubemobs.txt`.
Minemon converts the authored X3D triangles, UVs and joints to its GeckoLib
renderer, packs the existing textures into atlases and converts the numeric
XML animation tracks. The controllers supply movement and combat clips that
are absent in the source. The audit records SHA-256 digests of the original
mesh, textures, animation configuration, Pokécube species record and license.

### Zapdos and Mewtwo in Minemon 2.24

Minemon adds original movement and attack tracks on the retained Cobblemon
Fabric 1.8.2 rigs for Zapdos and Mewtwo. Their geometry, UVs, textures and
source animation files remain unchanged. The existing Cobblemon Assets
contributors attribution and CC BY-NC 3.0 notices accompany this non-commercial
distribution. The Ceruledge artwork and animation remain part of the existing
Cobblemon 1.8.4 selection.

### Minemon 2.25 animation review

Minemon adds original joint motion to the existing flight poses of Lugia,
Ho-Oh, Starly, Staravia, Yanmega, Woobat and Swoobat, the aquatic poses of
Poliwrath, Wooper and Quagsire, and the terrestrial poses of Regice. The
processed clips retain the source poses and use the existing Cobblemon rigs
and textures. The source assets, contributor attributions and accompanying
license notices are retained in the non-commercial distribution.

### Minemon 2.26 animation review

Minemon adds articulated movement on the retained rigs for Seel, Muk,
Cubone, Marowak, Tangela, Jynx, and Magmar. It also adds joint motion to the
existing flight clips of Arceus and Rayquaza and the swimming clips of Phione
and Manaphy. The original models, textures and animation sources remain
with their existing attributions and license notices.

### Minemon 2.27 animation review

Minemon layers subtle joint motion on existing idle, aquatic idle and
sleep poses. The authored tracks use the retained skeletons and source
poses. The original assets and their notices remain bundled.

### Minemon 2.28 animation review

Minemon adds original swimming, underwater travel, flight, and ground
locomotion tracks to eight retained rigs. The idle and resting additions
continue to use the source poses, contributors' assets and bundled notices.
