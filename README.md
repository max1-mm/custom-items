# Custom Item Creator (Fabric, Minecraft 26.3)

Press **K** in a world to open the item designer (rebind it under Controls > Custom Item Creator).

* **Look** - draw a 16x16 texture (pen, eraser, fill, eyedropper, mirror, hex colour), choose the base item and a model.
* **Stats** - damage, attack speed, durability, glint, plus any number of attribute modifiers
  (attack knockback, movement speed, max health, armor, reach...), each tied to a slot.
* **Library** - give, edit or delete items you made earlier.

Stat boxes accept `11`, `+3` (relative to netherite), `2x`, `-25%`.

## How it works

Minecraft freezes its item registry at startup, so items can't be registered while you play. Instead each
custom item is a vanilla netherite tool (or a stick) carrying data components: `item_model`, `max_damage`,
`attribute_modifiers`, name and glint. The texture/model are written into a generated resource pack at
`resourcepacks/CustomItems/` (auto-enabled) and resources reload when you press **Create & Give**.

Files in your game folder:

* `customitems/items.json` - saved items
* `customitems/textures/` - drop square PNGs (max 64x64) here, then use **Import PNG**
* `customitems/models/` - drop model `.json` files (e.g. Blockbench exports) here; click the Model button to cycle to them

## Limits

* Giving items needs creative mode, or being the host of a singleplayer world. The mod must be on the server too.
* Other players only see your textures/models if they have the same `CustomItems` resource pack.
* Attack knockback is an attribute that starts at 0 and has a built-in maximum, so "10x" is entered as an absolute value.

## Build with GitHub Actions

Push this folder to a repo; the workflow in `.github/workflows/build.yml` builds it and uploads the jar as an artifact.
No Gradle wrapper is included, so the workflow installs Gradle itself. If you'd rather reuse the wrapper from your
chest mod repo, copy `gradlew`, `gradlew.bat` and `gradle/wrapper/` over and use `./gradlew build` instead.
