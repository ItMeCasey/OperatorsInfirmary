# Scripting

ModJS startup and server scripts get the `OperatorsInfirmary` global. With KubeJS, the mod writes `kubejs/startup_scripts/oi.js`,
which puts the same object in `global.OperatorsInfirmary`. Both are optional.

Players are named. Health is in half hearts. Parts: `head`, `chest`, `stomach`, `left_arm`, `right_arm`, `left_leg`,
`right_leg`.

```js
OperatorsInfirmary.on('injured', e => {
  if (e.getPart() == 'head') e.cancel()
})
OperatorsInfirmary.bleed('Steve', 'left_leg', false)
```

## Events

| Name | Has | Cancel |
|---|---|---|
| `injured` | player, part, injury (`light_bleeding`, `heavy_bleeding`, `fracture`) | takes the injury back |
| `partDestroyed` | player, part | leaves the part with 1 health |
| `itemUse` | player, item | the item is not used |
| `itemUsed` | player, item | - |

## Methods

`body(player)`, `item(id)`, `items()`, `parts()`, `events()`, `hurt(player, part, amount)`, `bleed(player, part, heavy)`,
`fracture(player, part)`, `heal(player, amount)`, `stopBleeding(player)`, `fixFractures(player)`, `restore(player)`,
`setEnergy(player, value)`, `setHydration(player, value)`, `reset(player)`, `limbHealth()`, `injuries()`,
`energyAndHydration()`, `clearListeners()`.

## Data

Recipes are `data/oi/recipe/*.json`, chest contents `data/oi/loot_table/extra/*.json`, and what an item does
`data/oi/item_stats/*.json`. A datapack or a script's recipe and loot events change them. Enemies with body parts are the
`oi:has_limbs` entity type tag.
