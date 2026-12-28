## Tags

### Fluid

* `forge:dyes` contains all Create: Dragons Plus dye fluids.
* `forge:dyes/<serialized_name>` contains one dye variant. Examples include
  `forge:dyes/red`, `forge:dyes/dye_depot_amber`, `forge:dyes/dyenamics_amber`, and
  `forge:dyes/arts_and_crafts_bleached`.
* `forge:dragon_breath` contains Liquid Dragon's Breath.
* `create_dragons_plus:fan_processing_catalysts/coloring/<serialized_name>` selects the
  fluid catalyst for one Bulk Coloring variant.
* `create_dragons_plus:fan_processing_catalysts/ending` contains fluid catalysts for Bulk Ending.

### Item

* `forge:buckets/dye` contains dye-fluid buckets, with
  `forge:buckets/dye/<serialized_name>` for an individual variant.
* `forge:buckets/dragon_breath` contains the Bucket of Liquid Dragon's Breath.
* `forge:buckets` includes both bucket groups above.
* `create_dragons_plus:dyes/<namespace>/<color>` contains source dye items used by dye-fluid
  recipes. Keeping the namespace in this tag distinguishes colors shared by Dye Depot and
  Dyenamics.
* `create_dragons_plus:not_applicable_for_coloring` excludes inputs from automatically converted
  Bulk Coloring recipes.

### Block

* `create_dragons_plus:passive_block_freezers` contains passive Bulk Freezing catalysts.
* `create_dragons_plus:fan_processing_catalysts/sanding` contains exactly `minecraft:sand` by
  default. Datapacks may extend the tag.
* `create_dragons_plus:fan_processing_catalysts/ending` contains block catalysts for Bulk Ending.
* `create_dragons_plus:fan_processing_catalysts/coloring/<serialized_name>` selects block
  catalysts for an individual Bulk Coloring variant. These tags are empty by default so packs can
  extend them without replacing generated data.
* `create_dragons_plus:not_applicable_for_polishing` excludes blocks from automatic polished-block
  recipes.
* `create_dragons_plus:not_applicable_for_waxing` excludes unwaxed blocks from automatic
  Deployer waxing recipes.

## Fluid Hatch

Place a Fluid Hatch against any of the six sides of a tank. A floor hatch connects to the
tank below it and a ceiling hatch connects to the tank above it. Your horizontal facing sets
the filter's orientation on top and bottom mounts. Use a wrench to rotate the filter there
without changing the connected tank.

All mounts support waterlogging. Existing hatches load as wall mounts with their original
facing. The block states are `face=wall|floor|ceiling`, horizontal `facing` and `waterlogged`.

## Recipes

### Bulk Coloring

`Bulk Coloring` uses the fan recipe type `create_dragons_plus:coloring`. It follows Create's 1.20.1
processing-recipe format and adds a `color` field containing the dye variant ID.

```json
{
  "type": "create_dragons_plus:coloring",
  "color": "dyenamics:amber",
  "ingredients": [
    {
      "item": "minecraft:white_wool"
    }
  ],
  "results": [
    {
      "item": "minecraft:orange_wool"
    }
  ]
}
```

Every 1:1 and 1:8 dyeing crafting recipe is eligible for automatic conversion unless its input is
in `create_dragons_plus:not_applicable_for_coloring`. Vanilla variants can also recolor vanilla
colorable entities. Non-vanilla variants process matching recipes and equipment without forcing an
unrelated vanilla entity color.

Each variant gets matching fluid and block catalyst tags at
`create_dragons_plus:fan_processing_catalysts/coloring/<serialized_name>`. The generated fluid tag
contains the CDP dye source and flowing fluids. The 16 vanilla-color tags also contain optional
Create: Garnished mastic resin source and flowing fluids.

### Automated Coloring

The Mechanical Mixer can use Dye Fluid in a Basin. For automatic recipes that dye eight identical
items with one dye, the mixer prefers four matching items and 125 mB per cycle. Items must have
the same NBT. Eight terracotta cost 250 mB and 32 cost one bucket. JEI shows the batch and
single-item recipes separately.

If a full batch is unavailable, the mixer can process one item for 32 mB. Feed groups of four for
the exact ratio. Automatic one-to-one recipes cost 250 mB. Explicit `create_dragons_plus:coloring`
recipes retain their `dye_fluid_amount` (32 mB by default), and compatibility recipes keep their
original costs. Fan processing is unchanged.

### Bulk Freezing

`Bulk Freezing` uses `create_dragons_plus:freezing` and Create 6.0.8 processing-recipe JSON. The
built-in recipes include `ice -> packed_ice`, `packed_ice -> blue_ice`, and
`magma_cream -> slime_ball`.

When The Aether integration is enabled and The Aether is loaded, Bulk Freezing also processes
`aether:freezing` recipes. The Aether Freezer is not a catalyst; these recipes use the normal CDP
Bulk Freezing catalysts.

### Bulk Enchanting

When The Aether integration is enabled and The Aether is loaded, CDP registers the Aether-only fan
processing type `create_dragons_plus:aether_enchanting`. An Encased Fan blowing through
`aether:golden_aercloud` processes `aether:enchanting` Altar recipes, including equipment repair.
The same airflow can process `aether:incubation` recipes: Moa Eggs are consumed and spawn the
recipe's entity at the item or transported-stack position. Both operations have dedicated JEI
displays, and Bulk Enchanting has a Ponder scene.

### Bulk Ending

`Bulk Ending` uses `create_dragons_plus:ending`. Its catalysts are controlled by the block and fluid
tags named `create_dragons_plus:fan_processing_catalysts/ending`.

### Bulk Sanding

`Bulk Sanding` uses `create_dragons_plus:sanding`. Its built-in catalyst is normal sand only; red
sand is not included.

Bulk Sanding supports automatable Sandpaper Polishing recipes. CDP also generates runtime sanding
and polishing recipes for vanilla/registered copper oxidation and waxing relationships, and for
eligible `<name> -> polished_<name>` block pairs. These runtime recipes are rebuilt after resource
reload. Add a block to `create_dragons_plus:not_applicable_for_polishing` to opt it out of the
polished-name rule.

Each pass removes wax first or reverses one oxidation stage on an unwaxed item. Existing
polishing recipes take priority. Automatic copper conversions skip items with custom NBT,
including named blocks and chests carrying items. The switches
`recipe/sand_paper_polishing/waxed_blocks` and `recipe/sand_paper_polishing/oxidized_blocks`
are independent. Disabling wax removal leaves waxed items untouched.

### Bulk Washing and Oxidation

Set `recipe/splashing/oxidation` to `true` in the common config and restart to enable oxidation
by Bulk Washing. It is **off by default**. Each pass advances an unwaxed block item by one
oxidation stage. Wash a copper block to get exposed copper, then feed it through again for
weathered copper and once more for oxidized copper.

Existing washing recipes take priority. Waxed and fully oxidized items and stacks with custom
NBT are excluded. This affects item processing only. Placed blocks and plain air currents are
unchanged.

### Deployer Waxing

A Deployer holding a Honeycomb Block can wax a block item without consuming the Honeycomb Block.
CDP fills gaps in the registered waxable block pairs and skips items with custom NBT. Existing
Deployer and item application recipes take priority, including recipes that use tags.

Set `recipe/deploying/waxing` to `false` to disable automatic waxing, or add the input block to
`create_dragons_plus:not_applicable_for_waxing` to exclude specific blocks. Both options preserve
recipes from Create and data packs.

## Optional Compatibility

### Amendments

Use a Spout or a Fluid Hatch to fill a glass bottle with **250 mB** of a vanilla Dye Fluid.
This produces an Amendments Dye Bottle of the matching color for all 16 vanilla colors.
Use the bottle on a cauldron to add or mix colors through Amendments. This integration does
not convert mixed cauldron contents or Dye Bottles back into Dye Fluid.

Enable `fluid/dye` under `[features.fluid]` in `config/create_dragons_plus-common.toml`.
Keep both `enhanced_cauldron` and `dye_water` enabled under `[cauldron]` in
`config/amendments-common.toml`. Removing or replacing the original `amendments:dye_bottle`
crafting recipe disables automatic filling. Existing filling recipes for the same bottle
and fluid take priority.

### Vanilla Backport

CDP supplements Forge's copper mappings for Vanilla Backport, including copper lanterns,
bars, chains and chests. Sand a waxed weathered copper lantern once to remove its wax,
then again to obtain an exposed copper lantern. The integration respects the Copper block-set
and Weathering Lightning Rods switches in `vanillabackport-common.toml`.

### Quark

The Deployer can wax Quark's nine Corundum colors. Each color requires Quark's crafting recipe
to still turn that color of Corundum and a honeycomb into the matching waxed block. Disabling
the Corundum module or removing a color's recipe also disables its automatic conversion.

### Dye Depot

When Dye Depot is loaded, CDP registers fluids, buckets, mixing recipes, catalyst tags, and Bulk
Coloring support for its official 1.20.1 colors. Overlapping names remain namespaced; for example,
`dye_depot:amber` and `dyenamics:amber` are distinct variants.

### Dyenamics

When Dyenamics is loaded, CDP registers fluids, buckets, mixing recipes, catalyst tags, and Bulk
Coloring support for its official 1.20.1 colors.

### Arts & Crafts

When Arts & Crafts and its JinxedLib dependency are loaded, `arts_and_crafts:bleachdew` supplies the
`arts_and_crafts:bleached` variant. This creates the corresponding dye fluid and bucket and connects
it to Bulk Coloring; it is not a separate fan processing type.

### Create: Garnished

CDP consumes the official Garnished 2.1.7.b dye-blowing recipes for the 16 vanilla colors and its
freezing recipes. While the corresponding CDP feature is enabled, the equivalent Garnished fan
processing type and duplicate JEI recipe supplier are disabled so only the CDP category processes
those recipes. Garnished's own Dragon's Breath ending catalyst data is left untouched.

### The Aether

The Aether integration adds its Freezer recipes to Bulk Freezing and adds Bulk Enchanting for Altar
and Moa incubation recipes. It is runtime-optional and can be omitted from a build with
`-Penable_aether_integration=false`.

### Immersive Engineering

The Fluid Hatch accepts Immersive Engineering potion fluid through Forge fluid capabilities. IE
1.20.1 stores potion data in NBT without a bottle type, so the hatch outputs a normal potion item,
copies the complete potion NBT, and consumes 250 mB.

## Configuration

### Feature Flags

Edit `config/create_dragons_plus-common.toml` and restart after changing feature flags.
Recipe flags are under `[features.recipe]` and fluid flags are under `[features.fluid]`.

* `fluid/dye`
* `fluid/dragon_breath`
* `fluid/dragon_breath/dripstone_duplication`
* `fluid/dye/lava_interaction_generate_colored_concrete`
* `block/fluid_hatch`
* `item/blaze_upgrade_smithing_template`
* `recipe/automatic_brewing/dragon_breath`
* `recipe/sand_paper_polishing/polished_blocks`
* `recipe/sand_paper_polishing/oxidized_blocks`
* `recipe/sand_paper_polishing/waxed_blocks`
* `recipe/deploying/waxing` defaults to `true`.
* `recipe/splashing/oxidation` defaults to `false`.

Mods depending on a feature may force it enabled or disabled. In that case the corresponding config
value is ignored.

### Recipe Switches

The normal server config exposes:

* `enableBulkColoring`
* `enableAutomatedColoring` controls automatic dye fluid recipes in the Mechanical Mixer and their JEI category. It defaults to `true` and works independently of Bulk Coloring.
* `enableBulkFreezing`
* `enableBulkSanding`
* `enableBulkEnding`

The condition serializer remains `create_dragons_plus:config_feature`; generated Forge 1.20.1
conditional recipes use it to reference the feature IDs above.

### The Aether Integration

When The Aether is loaded, `create_dragons_plus-aether-integration-server.toml` exposes:

* `enableBulkEnchanting`
* `enableBulkMoaIncubation`
