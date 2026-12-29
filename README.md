# JJK (Paper 1.21.11)

**Status: not yet compiled against Paper or run on a server.** See "Verification".

## Build
JDK 21 and Maven: `mvn package`, then copy `target/JJK-1.0.0.jar` to `plugins/`.

Or let GitHub build it: every push runs the **Build** workflow (Actions tab). When it passes,
download the `JJK-jar` artifact from the run page.

## Play
`/jjk menu` to pick a technique. Sneak + swap-hands (F) enters cast mode; number keys cast;
8 = Simple Domain (blocks domain effects), 9 = Reverse Cursed Technique. F leaves cast mode.
`/jjk cast <1-9>` does the same for macros.

* Black Flash: land two fully charged hits on one target, 13-16 ticks apart.
* Barrier domains: hold sneak at the edge 1.5s, pearl far out, or deal 12 damage to the caster.
  Malevolent Shrine has no barrier.
* Clash: sneak once on each of three cues and damage your rival. Activation order is not scored.

## Admin (`jjk.admin`)
    /jjk give <player> <technique>   /jjk remove|reroll|info <player>
    /jjk energy|mastery <player> <set|add> <amount>
    /jjk cooldown reset <player>     /jjk reload

## Verification
Done: core unit tests (armor formula, damage window, crowd control immunity, Black Flash timing,
clash scoring, save and reload), config key and damage-limit check (`python3 check.py`),
and a parse check of all sources.

Not done: type check against the Paper API, any in-game testing.

To rerun the core tests:

    javac -d out src/main/java/dev/jjk/core/*.java src/test/java/CoreTest.java && java -cp out CoreTest

### Server test checklist
1. Plugin enables with no console errors.
2. Every ability on every technique, against a player in P3 Netherite.
3. Infinity against sword, axe, arrow and domain.
4. Roots: no chaining for 8s; relog does not reset cooldowns.
5. Two domains within 24 blocks; a third is refused.
6. Summons vanish on death, quit, world change and restart.
7. Restart and confirm technique, mastery, energy and cooldowns.
8. In your protected regions: abilities deal no damage, and check whether pulls, roots and swaps still apply.

## Known limits
* No WorldGuard integration. Region protection cancels damage but not necessarily pulls, roots,
  silences or swaps; list whole worlds in `disabled-worlds`.
* Damage figures ignore Resistance, absorption and worn armor durability effects.
* The in-game admin menu edits damage, cost and cooldown; everything else is in `config.yml`.

## Damage table (default config, before the 12 HP per 3s shared cap)
| Ability | vs P3 Netherite (HP) | Energy | Cooldown |
|---|---|---|---|
| blue | 3.0 | 20 | 12s |
| red | 5.0 | 30 | 18s |
| purple | 9.0 | 70 | 90s |
| dismantle | 3.9 | 18 | 7s |
| cleave | 7.7 | 25 | 12s |
| furnace | 7.0 | 55 | 45s |
| shrine | 1.5 | 85 | 240s |
| dogs | 2.0 | 25 | 30s |
| nue | 3.5 | 30 | 25s |
| toad | 2.0 | 25 | 18s |
| elephant | 6.0 | 45 | 35s |
| mahoraga | 5.0 | 100 | 600s |
| blast | 3.0 | 25 | 16s |
| crush | 7.0 | 70 | 100s |
| soultouch | 4.0 | 20 | 10s |
| manipulation | 6.5 | 55 | 50s |
| perfection | 2.0 | 85 | 240s |
| rhythm | 1.5 | 65 | 90s |
| piercing | 4.5 | 22 | 8s |
| edge | 2.5 | 20 | 18s |
| supernova | 7.0 | 60 | 60s |
| frametrap | 2.0 | 35 | 28s |
| framerush | 4.5 | 35 | 25s |
