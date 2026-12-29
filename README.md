# Bliss SMP recreation (fan project, v0.1, NOT YET COMPILED OR TESTED)

## Requirements
Paper 1.21.4, Java 21 JDK, Maven 3.9+. No other plugins needed.

## Build and install
1. `mvn package` in this folder (downloads the Paper API).
2. Copy `target/BlissRecreation-0.1.0.jar` to the server's `plugins/` folder.
3. Start the server. Edit `plugins/BlissRecreation/config.yml`, then restart.
Player data is in `data.yml` in the same folder.

## Controls (hold the gem)
Right-click: ability 1 (again to release a charge). Sneak + right-click: ability 2.
F: ability 3. Sneak + F: ability 4. Also `/bliss ability <1-4>`.
Strength: right-click a target for Frailer Power, otherwise Bloodthorns.
Passives work with the gem in either hand.

## Commands
/bliss info, pool, withdraw, trust, untrust, trustedlist, tag, spook, souls, release, pockets, autosmelt
Ops: /bliss give <player> <item>; set <player> gem|energy|tier <value>; reset <player>;
disable <player>; progression <1-3>
Items: energy_bottle, upgrader, trader, fragment, repair_kit

## Known limits
- Captured souls are lost on restart.
- A server crash (not a normal stop) leaves Crisp terrain, campfires or a pedestal in the world.
- Abilities do not check region protection plugins.

## Test checklist (two accounts, A and B)
1. Join: each gets one gem; it cannot be dropped or put in a chest.
2. A kills B: A goes to 6, B to 4. Restart: values persist.
3. `set` each gem at tier 2 and fire all abilities; repeat on a trusted player (no harm).
4. energy 1: passives stop. energy 0: abilities refused.
5. Withdraw, then use the bottle.
6. Repair Kit with an empty pool refuses; after deaths it restores B, then disappears.
7. progression 1/2/3: items blocked, usable, craftable.
8. Tier 2 enchants appear while the gem is held and vanish when it is put away.

## Building on GitHub
The workflow in `.github/workflows/build.yml` builds on every push. Open the Actions tab,
pick the newest run, and download `BlissRecreation-jar` under Artifacts (it downloads as a zip).

## Resource pack
Use the Bliss SMP recreation pack by Solstatecz (not included here). The plugin sets the
custom_model_data numbers that pack expects for each gem, tier and energy level.
Upgrader, Trader, Fragment, Repair Kit and Energy Bottle keep their vanilla look.

## Ability effects
Enable `BlissFX-1.21.4.zip` together with the Bliss gem pack. `python make_fx.py` (needs Pillow)
regenerates it. Without it, set `effects.models: false`.
