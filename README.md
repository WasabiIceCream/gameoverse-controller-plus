# Gameoverse Controller Plus

Client-only Fabric add-on for [Controlify](https://modrinth.com/mod/controlify) 4.1 (Minecraft 26.1.2) that gives the
Gameoverse modpack a full controller layout: spells on LB/RB + face buttons, tap/hold splits on the D-pad and Y,
spyglass and crawl toggles, Spyglass Astronomy while scoped, JEI recipes and uses in inventories, whole-step stick
scrolling in book screens, and controller glyphs on Spell Engine's spell hotbar. MIT licensed; no Controlify (LGPL)
code is copied.

2.0 is a rewrite for Controlify 4, which made actions, gestures (tap, long press, hold), chords and repeats resource
data. 1.x (Controlify 3.5) carried its own trigger engine, input masking and bind screen; see `DEVLOG.md`.

## Default layout

| Input | Does |
| --- | --- |
| LB + A / X / Y / B | Spells 1-4 (held as long as the buttons are, so charged spells work) |
| RB + A / X / Y / B | Spells 5-8 |
| LB + RB | Skill Forest |
| Tap LB / RB | Previous / next hotbar slot (taps, so LB/RB can be chord modifiers) |
| Hold Back | Guide (Oracle Index) |
| Tap Y / hold Y | Inventory / World Tier |
| D-up: tap / long press | Map / spyglass toggle (says so if you have no spyglass) |
| D-down: tap / hold | Crawl toggle (won't turn off without room to stand) / drop one item, repeating |
| D-left: tap / long press | Hotbar row / pick block |
| D-right: tap / long hold | Apotheosis boots bonuses toggle / radial menu |
| While scoped: LB / RB | Zoom out / in (repeats while held) |
| While scoped: Y / X | Star mode (normal, draw, select) / info on the selected object |
| While scoped: RT | Draw a constellation line (draw mode) / select (select mode) |
| Inventory: tap / hold RS | JEI recipes / uses of the item under the cursor |
| JEI recipe screen: Y | Previous recipes |

Unbound by default (Controlify's defaults collided with the layout): open chat, drop, drop stack, pick block with
data, player list, inventory offhand swap. Everything can be rebound in Controlify's own controls screen, under
"Gameoverse Controller Plus" for our actions.

## How it works

- `assets/controlify/controller/default_bind/default.json`: default buttons for our actions and for Controlify's
  automatic `controlify_modded:` actions (other mods' key mappings: Skill Forest, Guide, World Tier, map, hotbar row,
  boots toggle). Merged with Controlify's own file.
- `assets/controlify/controller/activators.json`: how each action triggers (span, pulse on tap/press/long press,
  repeating pulse). Overrides Controlify's LB/RB hotbar actions to taps.
- `assets/controlify/controller/contextual/guide/{in_game,container}.json`: button guide lines. A line only shows
  while its action is reachable, so the scoped and JEI lines follow our layers; `client.GuideFacts` contributes the
  facts they test (`scoped`, `spyglass_toggled`, `star_mode_0..2`).
- `client.ControllerPlusControlify` (Controlify entrypoint): three layers (`scoped` over in-game; `jei_keys` and
  `jei_recipes` over screens) and our actions. Crawl's and Spyglass Improvements' key mappings are not auto-proxied,
  since our toggles hold those keys.
- `client.ControllerPlus` (each client tick): spell slots hold the key `compat.SpellSlots` resolves for that slot;
  the spyglass and crawl toggles; one-item drops; zoom steps; Spyglass Astronomy (pick key pulse, `/sga:info`).
- `compat.JeiBridge` (JEI plugin, `jei_mod_plugin` entrypoint): recipes/uses through JEI's API for the ingredient
  under the cursor (JEI's list, bookmarks, recipe screen, else the hovered slot). A synthetic R/U press stopped
  reaching JEI in 2.0.0. "Previous recipes" has no API and is still a Backspace press (`compat.ScreenKeys`).

### Hooks into other mods (recheck on their updates; the log says whether each applied)

- Controlify `impl.screenop.VirtualMouseState.updateScroll`: whole-notch stick scrolling in the Guide, Field Guide,
  Scholar books and other screens listed in `client.StickScroll.RATES`. Also uses Controlify internals
  `impl.Controlify.inputFontMapper()`, `impl.gui.font.ComponentFontHelper` and `impl.action.ControlifyActions`.
  fabric.mod.json pins `controlify >=4.1.0 <4.2`.
- Spell Engine `HudRenderHelper` (`KeyBindingViewModel.from`, `SpellHotBarWidget.drawKeybinding`): controller glyphs
  on the spell hotbar.
- Spyglass Astronomy `SpyglassAstronomyClient.isntHoldingSpyglass`: counts scoping as holding a spyglass. Without it
  the star mode resets every tick when Spyglass Improvements scopes from the inventory or belt slot.

## Building

```
./gradlew build          # jar in build/libs/, runs the unit tests (needs network once for JUnit)
```

Compiles against local jars in `reference-jars/` (not committed): `controlify-4.1.0+mc26.1.2-universal.jar`,
`jei-26.1.2-fabric-29.54.0.123.jar` and `spell_engine-fabric-1.10.9+26.1.2.jar` from the Working instance's mods.

Install: client-only, into `fabric 26.1/automodpack/host-modpack/main/mods/` (server restart so AutoModpack's
manifest picks it up) and the Working test instance's `mods/`. Needs Controlify 4.1.x.

## Known limitations

- Do a Barrel Roll, Immersive Aircraft and Reese's Sodium Options ship Controlify 3 integrations, which 4.1 skips
  (one logged error each).
- Spyglass Astronomy naming needs typing (`/sga:name <name>`; Controlify's on-screen keyboard works).
- "Previous recipes" depends on JEI's Backspace key reaching the screen.
- Controlify's long press is 400 ms and tap 200 ms by default (its gesture settings); 1.x used 250 ms.
