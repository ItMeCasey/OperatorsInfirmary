"""python scripts/import_assets.py <Medical-Assets folder> : copies the models and item data and writes recipes, loot and names."""
import json
import shutil
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "neoforge-26.3/src/main/resources"
SOURCE = Path(sys.argv[1]) / "out"


def write(path, value):
    path = RES / path
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8", newline="\n")


# vanilla ingredients and how many come out; shapeless so that a pack can change any of them with one file
CAN = ["minecraft:iron_nugget", "minecraft:iron_nugget"]
BOTTLE = ["minecraft:glass_bottle"]
PACK = ["minecraft:paper"]
PEN = ["minecraft:iron_ingot", "minecraft:glass_pane"]
RECIPES = {
    "bandage": (["minecraft:paper", "minecraft:string"], 2),
    "pressure_bandage": (["minecraft:white_wool", "minecraft:string", "minecraft:paper"], 2),
    "clotting_gauze": (["minecraft:paper", "minecraft:string", "minecraft:clay_ball"], 2),
    "painkillers": (["minecraft:paper", "minecraft:sugar", "minecraft:dandelion"], 1),
    "strong_painkillers": (["minecraft:paper", "minecraft:sugar", "minecraft:poppy", "minecraft:fermented_spider_eye"], 1),
    "salve": (["minecraft:bowl", "minecraft:honeycomb", "minecraft:dandelion"], 1),
    "splint": (["minecraft:stick", "minecraft:stick", "minecraft:string"], 1),
    "splint_kit": (["minecraft:iron_ingot", "minecraft:leather", "minecraft:stick", "minecraft:stick", "minecraft:white_wool"], 1),
    "surgery_kit": (["minecraft:shears", "minecraft:leather", "minecraft:string", "minecraft:iron_ingot", "minecraft:white_wool"], 1),
    "morphine_pen": (PEN + ["minecraft:poppy", "minecraft:fermented_spider_eye"], 1),
    "adrenaline_pen": (PEN + ["minecraft:sugar", "minecraft:blaze_powder"], 1),
    "clotting_pen": (PEN + ["minecraft:redstone", "minecraft:clay_ball"], 1),
    "recovery_pen": (PEN + ["minecraft:glistering_melon_slice", "minecraft:ghast_tear"], 1),
    "focus_pen": (PEN + ["minecraft:golden_carrot", "minecraft:amethyst_shard"], 1),
    "antidote_pen": (PEN + ["minecraft:spider_eye", "minecraft:milk_bucket"], 1),
    "canned_stew": (CAN + ["minecraft:cooked_beef", "minecraft:carrot", "minecraft:potato"], 1),
    "canned_beans": (CAN + ["minecraft:cocoa_beans", "minecraft:wheat_seeds"], 1),
    "canned_corn": (CAN + ["minecraft:wheat_seeds", "minecraft:yellow_dye"], 1),
    "tomato_soup": (CAN + ["minecraft:beetroot", "minecraft:beetroot"], 1),
    "canned_peaches": (CAN + ["minecraft:apple", "minecraft:sugar"], 1),
    "canned_pineapple": (CAN + ["minecraft:melon_slice", "minecraft:sugar"], 1),
    "canned_fish": (CAN + ["minecraft:cooked_cod"], 1),
    "canned_tuna": (CAN + ["minecraft:cooked_salmon"], 1),
    "luncheon_meat": (CAN + ["minecraft:cooked_porkchop"], 1),
    "field_ration": (PACK + ["minecraft:bread", "minecraft:cooked_beef", "minecraft:cookie", "minecraft:apple"], 1),
    "instant_noodles": (PACK + ["minecraft:wheat", "minecraft:wheat"], 1),
    "bread_loaf": (PACK + ["minecraft:bread", "minecraft:bread", "minecraft:bread"], 1),
    "cereal": (PACK + ["minecraft:wheat", "minecraft:wheat", "minecraft:sugar"], 1),
    "peanut_butter": (BOTTLE + ["minecraft:cocoa_beans", "minecraft:sugar", "minecraft:wheat_seeds"], 1),
    "strawberry_jam": (BOTTLE + ["minecraft:sweet_berries", "minecraft:sweet_berries", "minecraft:sugar"], 1),
    "pickles": (BOTTLE + ["minecraft:sea_pickle"], 1),
    "cheese": (PACK + ["minecraft:milk_bucket", "minecraft:yellow_dye"], 1),
    "salami": (PACK + ["minecraft:porkchop", "minecraft:beef"], 1),
    "crackers": (PACK + ["minecraft:wheat"], 2),
    "cookies": (PACK + ["minecraft:cookie", "minecraft:cookie", "minecraft:cookie"], 1),
    "beef_jerky": (PACK + ["minecraft:cooked_beef"], 2),
    "trail_mix": (PACK + ["minecraft:wheat_seeds", "minecraft:sweet_berries", "minecraft:cocoa_beans"], 2),
    "potato_chips": (PACK + ["minecraft:baked_potato"], 1),
    "gummy_candy": (PACK + ["minecraft:sugar", "minecraft:sweet_berries"], 2),
    "chocolate": (PACK + ["minecraft:cocoa_beans", "minecraft:cocoa_beans", "minecraft:sugar"], 2),
    "protein_bar": (PACK + ["minecraft:egg", "minecraft:wheat", "minecraft:sugar"], 2),
    "granola_bar": (PACK + ["minecraft:wheat", "minecraft:honey_bottle"], 2),
    "water_bottle": (BOTTLE + ["minecraft:water_bucket"], 1),
    "water_pouch": (PACK + ["minecraft:water_bucket"], 4),
    "water_jug": (["minecraft:glass_bottle", "minecraft:glass_bottle", "minecraft:water_bucket", "minecraft:iron_nugget"], 1),
    "canteen": (["minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:leather"], 1),
    "cola": (CAN + ["minecraft:sugar", "minecraft:cocoa_beans", "minecraft:water_bucket"], 2),
    "lemon_soda": (CAN + ["minecraft:sugar", "minecraft:dandelion", "minecraft:water_bucket"], 2),
    "orange_soda": (CAN + ["minecraft:sugar", "minecraft:orange_tulip", "minecraft:water_bucket"], 2),
    "energy_drink": (CAN + ["minecraft:sugar", "minecraft:redstone", "minecraft:water_bucket"], 2),
    "iced_coffee": (CAN + ["minecraft:cocoa_beans", "minecraft:cocoa_beans", "minecraft:snowball"], 2),
    "hot_coffee": (PACK + ["minecraft:cocoa_beans", "minecraft:cocoa_beans", "minecraft:water_bucket"], 1),
    "iced_tea": (BOTTLE + ["minecraft:fern", "minecraft:sugar", "minecraft:water_bucket"], 1),
    "sports_drink": (BOTTLE + ["minecraft:sugar", "minecraft:glow_berries", "minecraft:water_bucket"], 1),
    "juice_carton": (PACK + ["minecraft:carrot", "minecraft:apple", "minecraft:sugar"], 1),
    "apple_juice": (PACK + ["minecraft:apple", "minecraft:apple"], 1),
    "milk_carton": (PACK + ["minecraft:milk_bucket"], 2),
    "coconut_water": (PACK + ["minecraft:melon_slice", "minecraft:melon_slice"], 1),
}

# chest -> how often any medical or food item is in it, and how many draws
CHESTS = {
    "village/village_plains_house": "food", "village/village_taiga_house": "food", "village/village_savanna_house": "food",
    "village/village_desert_house": "food", "village/village_snowy_house": "food", "village/village_temple": "medical",
    "simple_dungeon": "both", "abandoned_mineshaft": "both", "stronghold_corridor": "medical", "shipwreck_supply": "food",
    "pillager_outpost": "both", "ancient_city": "medical", "bastion_other": "medical", "igloo_chest": "medical",
}

names = sorted(p.stem for p in (SOURCE / "data/oi/item_stats").glob("*.json"))
assert set(names) == set(RECIPES), set(names) ^ set(RECIPES)
shutil.rmtree(RES, ignore_errors=True)
shutil.copytree(SOURCE / "assets/oi", RES / "assets/oi", ignore=shutil.ignore_patterns("lang"))
shutil.copytree(SOURCE / "data/oi/item_stats", RES / "data/oi/item_stats")
shutil.copy(SOURCE / "data/oi/other_food.json", RES / "data/oi/other_food.json")
stats = {n: json.loads((RES / f"data/oi/item_stats/{n}.json").read_text()) for n in names}
order = ["bandage", "painkiller", "surgery", "splint", "pen", "food", "drink"]
for name, stat in stats.items():
    write(f"data/oi/item_weight/{name}.json", {"weight": stat["weight"]})
write("oi_items.json", sorted(names, key=lambda n: (order.index(stats[n]["kind"]), n)))

for name, (ingredients, count) in RECIPES.items():
    # medicine cannot be crafted in a Raid world; food and drink can
    kind = "minecraft:crafting_shapeless" if stats[name]["kind"] in ("food", "drink") else "oi:medicine"
    write(f"data/oi/recipe/{name}.json", {"type": kind, "category": "misc", "ingredients": ingredients, "result": {"id": f"oi:{name}", "count": count}})

medical = [n for n in names if stats[n]["kind"] not in ("food", "drink")]
food = [n for n in names if stats[n]["kind"] in ("food", "drink")]


def entry(n):
    return {"type": "minecraft:item", "name": f"oi:{n}", "weight": 1 if stats[n]["kind"] in ("pen", "surgery") else 4}


def pool(items, rolls):
    return {"condition": {"type": "oi:outside_raid"}, "rolls": {"type": "minecraft:uniform", "min": 0, "max": rolls}, "entries": [entry(n) for n in items]}


for chest, what in CHESTS.items():
    pools = ([pool(medical, 2)] if what in ("medical", "both") else []) + ([pool(food, 3)] if what in ("food", "both") else [])
    write(f"data/oi/loot_table/extra/{chest}.json", {"type": "minecraft:chest", "pools": pools})
write("oi_chests.json", sorted(CHESTS))
TITLES = {chest: chest.split("/")[-1].replace("_", " ").title().replace("Chest", "").strip() for chest in CHESTS}

write("data/oi/tags/entity_type/has_limbs.json", {"values": [{"id": f"ot:{n}", "required": False} for n in ("stray", "warden", "crow", "black_guard", "foreman", "foreman_guard")]})

lang = {k: v for k, v in json.loads((SOURCE / "assets/oi/lang/en_us.json").read_text()).items()}
lang.update({
    "itemGroup.oi": "Operator's Infirmary",
    "subtitles.oi.hurt_grunt": "Grunt of pain",
    "subtitles.oi.hurt_gasp": "Gasp of pain",
    "subtitles.oi.broken_groan": "Groan",
    "subtitles.oi.limp": "Wince",
    "subtitles.oi.heartbeat": "Heart beats",
    "subtitles.oi.breath_ragged": "Ragged breathing",
    "oi.tooltip.stops_light": "Stops light bleeding", "oi.tooltip.stops_heavy": "Stops heavy bleeding", "oi.tooltip.fixes": "Fixes a fracture",
    "oi.tooltip.restores": "Restores a destroyed limb",
    "oi.tooltip.speed": "Speed x%s for %s", "oi.tooltip.haste": "Haste for %s", "oi.tooltip.no_bleeding": "No new bleeding for %s", "oi.tooltip.clears": "Clears %s", "oi.tooltip.heals": "Heals %s hearts", "oi.tooltip.painless": "No pain for %s",
    "oi.tooltip.energy": "Energy %s", "oi.tooltip.hydration": "Hydration %s", "oi.tooltip.uses": "Uses %s",
    "oi.part.head": "Head", "oi.part.chest": "Chest", "oi.part.stomach": "Stomach", "oi.part.left_arm": "Left arm", "oi.part.right_arm": "Right arm",
    "oi.part.left_leg": "Left leg", "oi.part.right_leg": "Right leg", "oi.hud.energy": "Energy", "oi.hud.hydration": "Hydration",
})
lang.update({"oi.chest." + chest.replace("/", "."): title for chest, title in TITLES.items()})
lang.update({"oi.viewer.chests": "Found in Chests", "oi.viewer.info": "Medical Information"})
# the HUD and the Health tab
lang.update({
    "oi.part.left_arm": "Left Arm",
    "oi.part.right_arm": "Right Arm",
    "oi.part.left_leg": "Left Leg",
    "oi.part.right_leg": "Right Leg",
    "oi.health": "Health",
    "oi.status.light_bleed": "Light Bleeding",
    "oi.status.heavy_bleed": "Heavy Bleeding",
    "oi.status.fracture": "Fracture",
    "oi.status.pain": "Pain",
    "oi.status.painkiller": "Painkiller",
    "oi.status.after": "%s After",
    "oi.value.no_pain": "No pain", "oi.value.heals": "Heals %s", "oi.value.walk": "Walk %s",
    "oi.value.sway": "Sway x%s",
    "oi.value.use_time": "Use time x%s",
    "oi.value.speed": "Speed x%s",
    "oi.value.stamina_use": "Stamina use x%s",
    "oi.value.stamina_back": "Stamina return x%s",
    "oi.value.aim_sway": "Aim sway x%s",
    "oi.value.arms_use": "Arm use x%s",
    "oi.value.no_bleeding": "No bleeding",
    "oi.value.no_poison": "No poison",
    "oi.value.no_wither": "No wither",
    "oi.value.energy": "Energy %s",
    "oi.value.hydration": "Hydration %s",
    "oi.value.health_max": "Max health %s",
    "oi.value.heavy_bleed": "Hydration -6/min",
    "oi.value.arm": "Sway x2, use time x1.5",
    "oi.value.leg": "Walk 60%%, no sprint"
})
write("assets/oi/lang/en_us.json", lang)
print(len(names), "items")
