# Operator's Infirmary

Injuries, limb health, medicine, food and drink for survival.

- Mod id: `oi`
- First target: NeoForge 26.3, on Barely Core. Other loaders and versions are ported after the first release, when asked.
- License: MIT

# Operator's Infirmary (`oi`)

Numbers marked here and in `Medical-Assets/STATS.md` are first values, all changeable.

## What it does
Injuries, limb health, pain, energy, hydration, medicine, food and drink for survival. Works alone; joins Armory, Exchange and Theater when they are installed. Requires only Barely Core.

## Content
- The 57 items in `Medical-Assets/STATS.md`: bandages, painkillers, splints, pens, food, drinks, with their finished models.
- New: **Surgery Kit** (restores a destroyed limb; 10 s, 3 uses, stacks to 1).
- Conditions: light bleeding, heavy bleeding, fracture, pain, destroyed limb.
- All ids are `oi:`.

## How it plays
**Limb health.** Seven parts replace the hearts, which are hidden. Sizes at 20 max health (they scale with max health):

| Part | Health | At zero |
|---|---|---|
| Head | 7 | death |
| Chest | 17 | death |
| Stomach | 14 | energy and hydration drain 3x faster |
| Each arm | 12 | sway x2, using things takes x1.5 as long |
| Each leg | 13 | walk at 60%, no sprint |

- Damage to an arm, leg or stomach that is already at zero spills evenly over the other parts.
- Where damage lands: arrows and other projectiles by hit height; mob melee random (chest 35%, arms 25%, legs 20%, stomach 15%, head 5%; low mobs hit legs); falls on the legs; explosions across all parts.
- Damage with no place (fire, drowning, starving, magic, poison, wither) takes the same share from every part, so it kills after the same amount as in vanilla. The void and `/kill` kill at once.
- Other mods still see a normal health value: it is the worse of head and chest. Healing from potions, regeneration, food or other mods goes to the worst part first, at vanilla speed.
- Medicine fills the worst part. The Surgery Kit brings a destroyed part back to 1 health.

**Injuries, by chance from damage** (armor lowers the damage first):

| Cause | Injury | Chance |
|---|---|---|
| Fall of 4+ damage | fracture in a leg | 15% per damage above 3 |
| Mob or projectile hit of 2+ damage | light bleeding on that part | 8% per damage, at most 60% |
| Hit or explosion of 6+ damage | heavy bleeding on that part | 5% per damage above 5, at most 40% |
| Explosion or hit of 8+ damage to an arm or leg | fracture there | 25% |
| Any fracture, destroyed part or bleeding | pain | always |

- Bleeding drains the bleeding part (and spills like other damage).
- **Treatment:** hold use; the item treats the worst matching injury. No screen. Treating another player comes later.
- **Energy and hydration** as in `STATS.md`; all other food and drink gets values from what the game knows about it.
- **Death:** everything resets.
- **Creative and Peaceful:** no injuries, no drain.
- **Getting items:** crafted from vanilla items, found in vanilla chests. Every recipe and loot table is datapack JSON.
- **Theater's enemies** have limb health too (crippled legs slow them, arms make them aim worse, head and chest kill). They are listed in an entity tag, so it needs no Theater code to start.
- **With Armory:** bullet wounds by hit zone, stamina and sway from pens, drinks and injuries, item weights. Without it pens use vanilla speed and effects.
- **Config:** limb health, injuries, energy and hydration can each be turned off; chances and drain rates are numbers.

## First iteration
Everything above, the HUD picked in the HUD session (a figure of blocks in the corner with energy, hydration and effect icons; a Health tab on the gear and inventory screens with all values and timers, and medicine dragged onto limbs), tooltips with names and values.

## Later
- Before the first release: BEI (JEI, REI, EMI where they exist), ModJS then KubeJS, wiki.
- Treating other players, setting items down in the world (shared code for Barely Core), Theater raid events, Exchange stock, Safehouse Sick Room and Kitchen jobs.

## Dependencies
Barely Core (required). Optional: Operator's Armory, Exchange, Theater. No Arc Effects, no Kitted. No guide book.

## Look
The finished models in `Medical-Assets`. Surgery Kit drawn to match them. Vanilla sounds and particles. HUD from the HUD session.

## Questions asked
- Q: Public or private repository? A: Public. (from the request)
- Q: Which target? A: NeoForge 26.3 on Barely Core. (from the request)
- Q: How do you get injuries without guns? A: Chance by damage.
- Q: How do you treat an injury? A: Hold use, automatic.
- Q: What is on screen? A: A HUD with a body figure of plain blocks showing limb injuries, fractures, bleeds and poison, plus a Health tab, designed in its own session.
- Q: What is in the first version? A: Everything designed.
- Q: Limb health or one health bar? A: Health per limb.
- Q: What replaces the hearts? A: The limbs are the health.
- Q: What does a limb at zero do? A: Blacked out, needs surgery.
- Q: How do limbs heal? A: Medicine and slow regeneration.
- Q: Who has limb health? A: Players and Theater's enemies.
- Q: What happens on death? A: Everything resets.
- Q: Other libraries of ours? A: None.
- Q: A guide book? A: No.

## Compatibility (required for the first release)

- [x] BEI, JEI, REI, EMI (BEI, JEI, and REI seen on a client; EMI has no NeoForge 26.3 build)
- [x] SMWTI or Jade, or "adds no blocks or entities" (adds no blocks or entities)
- [x] ModJS global, then the KubeJS bridge and datapack JSON (ModJS global seen on a server; KubeJS helper unit tested, no KubeJS 26.3 build)

## Compatibility

| With | What | State |
|---|---|---|
| BEI | chest contents and item information categories; crafting recipes are read by the viewer | seen on a client |
| JEI, REI | the same, as their own plugins (JEI stands aside when BEI is there) | seen on a client |
| EMI | no build for NeoForge 26.3 | - |
| ModJS | `OperatorsInfirmary` global, see `docs/scripting.md` | global seen working on a server; events and player methods not tried with a player |
| KubeJS | datapack JSON and a helper script that loads the same object | helper unit tested only; no KubeJS build for 26.3 in our builds |
| Operator's Armory | bullets hit their zone's limb, pens and injuries change stamina and sway, items have weights (reflection until `oa-api` is on our Maven) | needs Armory's unreleased calls; zones seen on a client with a Stray. enemies with hurt arms shoot wide |
| Operator's Theater | in a Raid world vanilla chests hold none of the items and medicine cannot be crafted | built, not tried in game; viewers still show the recipes and chest pages there |
| Operator's Armory screen | Health is a tab there: pick medicine from the list, then click a part; without Armory's tabs it stays the drawer | built, not tried in game; dragging needs a release call in `GearTabs` |
| Operator's Theater skills and stats | Surgery shortens treatment, Pharmacy strengthens what medicine heals and how long it works; medicine used and injuries treated are counted | built, not tried in game |
| Settings screen | rules in `oi-common.toml` (synced), display in `oi-client.toml` | built, not tried in game |
| Pain sounds and screen effects | grunts, groans, wincing, breathing (heard by those near), heartbeat, color drain, dark edges, head and pain blur, shake | built, not heard or seen in game; sounds are borrowed from the game |
| Jade, SMWTI | nothing to show: the mod adds no blocks or entities | - |
