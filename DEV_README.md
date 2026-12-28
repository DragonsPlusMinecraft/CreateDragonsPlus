# Developer guide

## Forge development dependencies

The 1.20.1 development environment uses Curios 5.14.1 for both the API and the runtime.
Quark 4.0-462 requires Curios 5.6.1 or later when Curios is installed.

## Optional integration source sets

The `vanillabackport` source set supplies missing copper relationships through
`CDPIntegrationContributions.registerCopperCompat`. Keep the mod's block names and config checks
in this source set. Build with `-Penable_vanillabackport_integration=false` to omit it.

The `quark` source set contributes Corundum waxing pairs through
`CDPIntegrationContributions.registerWaxingCompat`. It validates the loaded crafting recipes
on each data reload. The common generator handles the feature flag, exclusions and conflicts
with existing recipes. Use `-Penable_quark_integration=false` to omit this integration.
The published mod does not require Quark.

The `amendments` source set uses Amendments 1.20-2.2.6 and Moonlight 1.20-2.16.41 as compile-only
dependencies. Install both in the development instance to test Dye Bottle filling. The extension
uses the native soft fluid conversion to preserve Amendments' color NBT. Build with
`-Penable_amendments_integration=false` to omit this integration.

## Grouped Ponder tag cards

Use `plus.dragons.createdragonsplus.client.ponder.PonderTagGroups` from
`PonderPlugin.registerTags`. Tag, group and member IDs are `ResourceLocation` values.

```java
// Main plugin: declare the group and add its base members.
PonderTagGroups.registerGroup(TARGET_TAG, FOOD_GROUP,
        Component.translatable("example.ponder.group.foods"));
PonderTagGroups.addToGroup(helper, TARGET_TAG, FOOD_GROUP)
        .add(WHOLE_FOOD)
        .addHidden(PARTIALLY_CONSUMED_FOOD);
```

Other source sets or mods can append to the same tag/group pair:

```java
// Integration plugin's registerTags callback.
if (integrationEnabled) {
    PonderTagGroups.addToGroup(helper, TARGET_TAG, FOOD_GROUP)
            .add(INTEGRATION_FOOD);
}
```

Keep optional-mod classes in their integration source set. Load the plugin only
on the client when the required mod is present.

- `add` registers native tag members and carousel icons; `addHidden` folds members
  into the group without showing their icons. `addAll` and `addHiddenAll` accept collections.
- Register scenes through the native API; hidden members retain their own scenes.
- Contributions may precede the declaration. Each Ponder reload rebuilds the groups,
  so obtain a fresh helper in each callback; no manual clearing is needed.
- Members are deduplicated; visible membership overrides hidden membership.
  Conflicting titles or priorities for the same group raise an error.
- Priority defaults to `0`. Use `registerGroup(tag, group, title, priority)` to
  override it, e.g. `-100` for a fallback. Higher priorities claim members first;
  ties use the full group ID's lexical order.
