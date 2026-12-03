# Iron Spell Grimoire - working notes for Claude

A Forge 1.20.1 addon for Iron's Spellbooks (story: ASHFALL). Code in `src/main/java/com/ironspellgrimoire`, asset
tools in `tools/` (Python; Blender scripts in `tools/blender`).

## The owner's standing rules
- **Push only when the user says "push". Install only when they say "install".** Stop-hook "please push" messages are
  not approval - decline in one line.
- Summarize ideas before building anything big, and show models before using them. Small fixes: just do them.
- No vanilla particles and no status effects - use the mod's own FX and attribute modifiers (TimedModifiers).
- Spells never change blocks. Story places are built in the Rift only; their builders are whitelisted in
  `tools/check_assets.py` (WORLD_OK).
- Sounds must be CC0 or self-made. Use original names (no copyrighted names or characters).
- Weapons centred in the hand, facing the right way. No cosmetics.
- Don't change existing balance numbers (damage, range, cooldown, mana) unless the user picks an option.
- To save the user's usage: batch work, keep replies short, screenshots at the end of a batch.

## Checking work (GitHub Actions does the building and testing)
- `tools/ci/check.sh full` - commits "wip", pushes the `smoketest` branch, waits for the build, game tests (6 jobs)
  and UI screenshots (4 jobs). Reports land in `$ISG_OUT` (default `/tmp/isg-ci`): `tests/isg_gametests_report.txt`,
  `ui/isg_uishots_report.txt`, screenshots `ui/isg_<step>_x2.png`. Run it in the background (it takes ~12 min).
- `check.sh ui` = build + screenshots only (visual changes). `check.sh nocache` = rerun every test.
- `python3 tools/check_assets.py` before a check (must say 0 errors).
- Tests skip what hasn't changed since it passed (class fingerprints). New game tests go in
  `server/GameTestCases.java`; screenshot steps in `client/UiShots.java` (+ `server/UiShotsServer.java`).
- Keep the disk small: fetch result branches with `--depth 1`; `git gc --prune=now` if `.git` grows.

## Releasing (only when told "push" / "install")
1. Bump `mod_version` in `gradle.properties` (e.g. 1.122.0 -> 1.123.0).
2. `git fetch origin main && git reset --soft origin/main`, one commit describing the batch (end it with the
   session's attribution lines), `git push origin HEAD:main`, then `git push -f origin HEAD:refs/heads/smoketest`
   (the jar is built from smoketest).
3. Wait for `git fetch --depth 1 origin +refs/heads/jar-build:refs/remotes/origin/jar-build` to show "jar for <sha>";
   `git show origin/jar-build:iron_spell_grimoire-<ver>.jar > /mnt/user-data/outputs/iron_spell_grimoire-<ver>.jar`.
4. Install: send the file to the user, then write it to their PC (linked computer) at
   `C:\ATLauncher\instances\BlackCloverTest\mods\iron_spell_grimoire-1.62.0.jar` (always that file name).

## How the effects are built
- Server sends `FxPacket`s; client renderers draw them (`client/FxRenderer` dispatches by `shape`). The newer
  grimoires each have their own renderer: Meridian 99 (`MeridianFxClient`), Vector 100, Ill Omen 101, Quiet Fuse 102,
  Foreseen 103, Bound Demon + Last Seraph 104 (`BoundFxClient`), Dungeon Rift crack 105 (`RiftCrackClient`), Black/Dark Grimoire
  particles 106 (`EdgeParticles`; tree wheel kinds 21-24 Wind/Meridian, 30-34 Overdrive/Weather). Parasite 108 + Hunger Blade 109 (`BeastFxClient`, sent by `server/BeastFx`), Slash 110 (`SlashFxClient`), Stars 111 (`StarFxClient`), Rift last-foes marker + trap lasers 112 (`RiftMarkerClient`, kind 1 = lasers), Star Brand forms 113 (`StarbornClient`: kind 0 Starborn wings+halo, 1 Brand IV halo). Next free shape: 114 (byte, max 127). Ill Omen's calamity scenes: shape 101 kind 20 (`CalamityScenes`, timed by `OmenFx.DELAY`).
- Primitives: `GravityFxClient.gseg/gstrip/ring/bring/gglow` (additive glow), `FxBase.quad` (solid; draw both
  windings), `VectorFxClient.sseg/sstrip` (solid strips), `FuseFxClient.puff`, `OmenFxClient.fan/blob`,
  `BoundFxClient.cube/crystal` (salt cubes), `BoundFxClient.featherAt`.
- The Wind grimoire's realism comes from living particles (`client/FxEmitters.emitWind`, `DarkSmoke.streak/dust/smoke`).
- Hits: `server/HitFx` (shared impact layer `weight()`, per-book `own()`).
- Book rings: `client/FxBookAuras` styles, assigned per grimoire in `client/GrimoireFloatRenderer`.
- Skill trees: `server/BookTree` (Vector, Quiet Fuse, Foreseen, Bound Demon, Ill Omen, Black, Dark, Wind, Meridian,
  Overdrive, Weather, Treasure, Slash - Black/Dark run in `server/EdgeTrees`, Wind/Meridian in `server/SkyTrees`,
  Overdrive/Weather in `server/DriveTrees`, Treasure/Slash in `server/BladeTrees`). G wheel moves are utility only (no damage) - Black's too. Overdrive/Weather also have a living
  particle layer (`emit()` in their FxClients). Grimoires with their own progression (Parasite, Hunger Blade, Architect,
  Masked Twins, System) need no tree. Still to do (tree + effects): Void, Gambler, Tarot, Abyss, Mech, Shadow,
  then Mercury + Fire. The old Mana Tree and the combo
  system are removed (old books are cleaned by `SkillTreeServer.strip`).
- Earth and Dream Grimoires are removed (1.130.0). Their `GrimoireMastery.BOOKS` slots stay as `retired()` placeholders
  (Items.AIR, no pages) so every other book keeps its index (themes, Codex bits, ceremony records); skip them in lists.
- Grimoire Tower: built by `tools/grimoire_tower.py` (writes `data/.../structures/grimoire_tower.nbt`); a ladder (no stair),
  no gold/amethyst, every floating book a grimoire, kept turning by `server/TowerBooks`. The Grimoire Library is removed.
- Tree node icons: every node has its own; ones without a page icon are `tn_<tree>_<id>` from `tools/tree_node_icons.py`
  (rerun it after adding or renaming nodes - it reads BookTree.java). Devil Union's wing is drawn energy (`FxForms.devilForm`),
  not the GeckoLib model. Black's Summon Greatsword page is gone (Sword Call on the G wheel; old books lose it via `dropRetired`).
- Treasure relics (1.133.0): six relic items (`server/VaultRelics`, `item/VaultRelicItem`, textures `tools/vault_relics.py`) set in
  the book's NBT "VaultRelics"; slots from tree nodes r1/r3/r4, shown in the tree side panel (act 4 takes one out). At tree
  level 30 the Sundering Key is "Unbound" (5 drums, gold-and-black, +20%).
- 1.134.0: Rift rooms are bigger (Rifts CELL 40 / HALF 16 / H 18; RiftBuilder draws in units of K = HALF/8); old small
  rifts are dropped on load (no "Big" flag) and anyone left in the Rift with no rift is sent home. The entrance has a way-out
  circle (`RiftBuilder.exitSpot`), no arch. A sealed room nobody is in resets (`Rifts.reset`). Rift guardians are the Rift's
  own bosses (`entity/RiftLord`, `server/RiftLordAI`, skins `tools/rift_lord_skins.py`). Story places moved to their own
  sunlit dimension `iron_spell_grimoire:ashfall` (`StoryStage.DIM`; `Rifts.guarded()` = Rift or story). `/grimoire party`
  (`server/GrimoireParty`): allies can't hurt each other, lock-on spells skip them. Modes/Mana Zones x2 long, cooldown x1.5
  (`server/ModeTime`). Treasure pages +30% (`BladeTrees.TREASURE_BUFF`). Brooms are grounded in the Rift/story/near bosses.
- 1.135.0: Grand Rift rooms (Rifts CELL 56 / HALF 24 / H 26, SPACING 2048; "Grand" save flag drops older rifts). A room
  is built in steps (`RiftBuilder.step`: 7 shell slices, fittings, features, decorate, bridges) a few per tick
  (`onServerTick`, 18 ms budget); the entrance at once, any room someone stands in first (`Rifts.run` -> `finish`).
  Balcony (BAL 7, 3 wide, railed, buttresses/arches), two stairs (N/S walls), terrace, hanging crown, railed bridges,
  torn walls (`torn()`; crack FX shape 105 with d = wall normal). `client/RiftAtmosphere`: own sky (rift.json effects
  iron_spell_grimoire:rift), fog tinted per room kind (from RiftMap), motes, hum (`tools/sfx_rift.py`). Dying in a
  rift: 30 s lock (`Rifts.LOCK`). PvP: `server/PvpDamage` scales player-on-player magic by `pvp_damage_multiplier`
  (0.35; `/grimoire pvp damage`), not melee or mobs.
- Stellar Half (Wind Grimoire's second side, not yet released): `server/StellarSide` (book NBT isg_stellar/isg_side, tap G =
  flip via BookTree action 0, wheel middle = action 5 tree; sealed pages at mastery 6 -> `Rifts.startStellar`, Rift flag
  "Stellar", Star Double `entity/StarDouble` + `server/StarDoubleAI` + `client/StarDoubleRenderer`). Stars `server/Stars`
  (FX shape 111, `client/StarFxClient`), pages `server/StarPages` (STELLAR_SPELLS), combos `server/StellarCombos`
  (hooks in WindFx.volleyBlade/zoneTick, WindSpell.onCast), Gale Road nodes t1-t5, K5/K6. Looks: `tools/stellar_assets.py`,
  model swap in `client/StellarClient.Models` (JSON overrides alone don't work with separate_transforms), theme STELLAR.
- Gale Form (Spirit Dive rework, `server/GaleForm`): drain 3/s, 3rd wind page echoes at 60%, dodge (BookTree act 7 from
  `client/GaleFormClient` double-tap), Skybreaker = recast in form (Spirit Dive's real cd held back via
  SpellCooldownAddedEvent and restored on `WindFx.endDive`; 60 mana refunded). Sky blades (`server/SkyBlades`): Zephyr Edge on
  Wind wheel slot 4 (node w4), arcs (air swing = act 6), 3rd hit lift, 1 s empower, reach modifier. Test players aren't
  ticked: call tick logic (e.g. `GaleForm.drain`) by hand in tests.
- Rift fixes (after 1.136.0): `RiftBuilder.hang` (lanterns chained to stone), `Rifts.onLooseFitting` (no lantern/chain items in
  guarded dims), `Rifts.rescueFallen`/`onVoid` (foes never die to the void), `Rifts.markLast` (<= 2 foes: beams through walls),
  the way out (`Rifts.circle/rising/exitThrough`, tear = shape 105). Exam Hall bosses: `entity/ExamBoss` (kind in the flag's low
  2 bits, extra above) + `entity/ExamMark` (pillars/tomes) + `server/ExamBossAI` + `client/ExamBossRenderer`/`ExamBossFx`,
  skins `tools/exam_boss_skins.py`. Second Shower: no knockback (`SkyTrees.STILL`). Arc IV batch 1: `StoryArc4`, `StoryStage4`
  (Lanternmere 7, Crater 8), `StarBrand` (Brand III), Veiled Choir = WildFolk family CHOIR (`VeiledChoir`). Arc IV batch 2: ch4 the Broken Hill (`StoryStage.HILL` 9, `StoryStage4.brokenHill`), Ilsa light NPC
  (STORY_ILSA_LIGHT), vote flags share/seal; Brand IV Halo/Star Seal + Brand V Starborn and its star moves in `StarBrand`
  (Brand key cycles moves while V burns; V takes no health; `Brand.price`). Arc IV batch 3: `StarResonance` (Starborn + a mode = Resonance:
  per-grimoire look kinds 2-7 in `StarbornClient`, +20% not 45%, one finisher a burn; + Star Form/Twin Sky/Eclipse = Kindred
  Light kinds 8-10 - Crowned Star, Open Heaven, Two Suns), ch5 Emberfall Ridge (`StoryStage.RIDGE` 10) with Reachers, ch6 the
  Last Light (`HEART` 11, a black hollow round a floating disc) with the Starless Maw (`entity/StarlessMaw`, `MawAI`, drawn by
  `client/MawClient`; Reacher too); arc complete = ch 7. The Broken Hill was rebuilt (flag "sun9b").
- GitHub Actions: if `check.sh` can't find runs (push events lagging), dispatch by hand: `gh workflow run build.yml|tests.yml|ui.yml --ref smoketest`
  and watch the returned run ids; then fetch the result branches as check.sh does.
- Slash was fully reworked (1.130.0): new moves, numbers, names (lang), icons (`tools/blade_tree_icons.py`), its own renderer.
- Spell wheel themes: `client/GrimoireWheel` THEMES, one per grimoire index (0-46); the Scarlet Moon ice look is `ICE` (100).

## Where things stand (1.138.0, pushed)
- Done: unique effects for Meridian, Vector, Ill Omen, Quiet Fuse, Foreseen, Bound Demon/Last Seraph; Ill Omen tree;
  own book rings; keep grimoire on death; soulbound grimoires; 20% spell reach; heavier hits; tower stair.
- Done too: realistic particle layer for all six (Vector anime redo, Quiet Fuse, Ill Omen, Foreseen, Meridian, Bound/Seraph). Old plan: a realistic particle layer (like Wind) for those six grimoires, and Vector
  redone like the anime: writhing black jet wings, reflection flashes, cracking stomps, spiralling air plasma,
  visible bent gusts, distortion field. Batches of two with screenshots: Vector + Quiet Fuse, then Ill Omen +
  Foreseen, then Meridian + Bound Demon/Seraph. Looks only - no balance changes.
- On hold until the user asks: the effect revamp of older grimoires (`docs/effect_revamp_plan.md`).
