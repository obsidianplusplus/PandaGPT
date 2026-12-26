<!-- nav:top -->
<div align="right">

🌐 [简体中文](../zh/Player-Workbench.md) · **English** · [README](../../../README.en.md) · [Wiki home](Home.md)

</div>
<!-- /nav:top -->

# Player workbench

These 22 tools use Paper 26.3 item components, attributes, status effects and statistics. Players can ask a normal question. The assistant can combine several read-only queries. Administrators can use the tool names and parameters below to reproduce a problem.

## Try it

1. Hold the item you want to move and ask `panda Can I pick up another 120 of these?`
2. If space is short, ask `panda Which stacks could I merge to make room?`
3. After merging by hand, ask `panda Will they fit now?` The assistant needs another snapshot after any changes.

### Access and scope

- Each query checks the requesting player's online state, `pandagpt.use` and the player UUID bound to the current turn. Each skill can be disabled independently through `panda.agent.disabled_skills`. No extra plugins are required.
- Server-thread snapshots cover at most 36 storage slots, the offhand and four armor slots. Queries inspect the items themselves. They never open or recursively scan shulker boxes, bundles, ender chests, external inventories or other players' packs.
- These tools leave equipment, materials, experience and trades unchanged. A selected hotbar stack counts once. Separate calls can run in different ticks. Check again after moving items or equipping gear.

### Slot numbers

| Input | Meaning |
|---|---|
| `0` | Alias for the selected hotbar slot in the main hand |
| `1–9` | Hotbar from left to right |
| `10–36` | Three storage rows from top to bottom, left to right |
| `37` | Offhand |
| `38–41` | Head, chest, legs and feet |

PandaGPT displays these numbers to players. Bukkit raw indices differ. Examples below omit the wake word. A question mark marks an optional argument.

## Inventory and supplies

Skill `pack-audit`. Use vanilla IDs or supported common Chinese names. Prefer an exact ID such as `minecraft:iron_ingot` when the name is ambiguous.

| Tool and parameters | Example | What the result means |
|---|---|---|
| `locate_stack(item)` | Which slots hold my iron ingots? | Reports slots and separates storage, offhand and equipped totals. Counts by material, including variants with different names or enchantments. |
| `pickup_capacity(slot?, quantity?)` | Can I carry another 120 identical copies of this item? | Defaults to the main hand sample. Adds free-slot capacity and space in compatible stacks using the smaller item or inventory limit. Optional `quantity` ranges from 1 to 1,000,000. Pickup rules may further constrain capacity. |
| `merge_stacks()` | Which stacks can I consolidate? | Reports proposed manual transfers as `source→destination` and estimates free slots before and after. Uses `isSimilar` to check compatibility. The number of moves may exceed the mathematical minimum. |
| `hotbar_plan(activity)` | What should I keep handy while mining? | Select `mining`, `combat` or `travel`. Prefers common items already in the hotbar or offhand and identifies storage candidates. Other substitutions can work. |
| `supply_checklist(needs)` | Have I packed 32 ingots and 16 redstone? | Accepts 1–12 `{item, quantity}` entries with quantities 1–1,000,000. Combines duplicate materials and reports shortages first. Counts storage and offhand by material and excludes armor slots. |

### Repeated materials

In this `supply_checklist` example, the first and third entries require 32 iron ingots in total. With 22 ingots in storage and offhand, the result reports `missing=10`. The shortage already accounts for carried stock.

```json
{
  "needs": [
    {"item": "iron_ingot", "quantity": 24},
    {"item": "redstone", "quantity": 16},
    {"item": "minecraft:iron_ingot", "quantity": 8}
  ]
}
```

## Gear and enchanting

Skill `enchant-lab`. Use `inspect_item` to read additional details on one item. A comparison needs two distinct physical slots.

| Tool and parameters | Example | What the result means |
|---|---|---|
| `compare_gear(first?, second?)` | Compare the two picks I am holding. | Defaults to main hand and offhand. Compares durability and enchantment levels. Level zero means absent. Books show stored enchantments. Choose based on the task and server mechanics. |
| `enchant_compatibility(target?, book?)` | Can I apply this offhand book to my main pick? | Defaults to the main hand target and offhand book. Checks applicability, conflicts and potential upgrades against the existing target independently for each candidate. Check combined output and cost in the actual anvil. |
| `find_enchantment(enchantment, min_level?)` | Which pieces have Protection III or better? | Use a key such as `minecraft:protection`. The namespace defaults to `minecraft`. Minimum level 1–255, default 1. Distinguishes applied and stored effects. Empty results can also indicate an unknown key. |
| `mending_queue()` | Why is my pick missing out on repairs? | Lists damaged candidates in hand or worn separately from stowed Mending items. Excludes books and unbreakable items. Selection order and XP yield remain uncertain. |

`conflicts_with` identifies incompatible enchantments on the target, `incompatible` means an unsuitable target, and `no_upgrade` means no expected level increase. Out-of-range levels produce `nonstandard levels`. A component with over 32 enchantments stops analysis.

## Combat and flight

Skill `combat-kit`. Cooldowns, posture and health can change before the answer reaches the player.

| Tool | Example | What the result means |
|---|---|---|
| `ranged_readiness()` | Why can't I shoot my Infinity bow? | Separates ordinary, spectral and tipped arrows, rockets and up to five loaded projectiles per crossbow. Reports loaded and loose stock separately. |
| `defense_profile()` | What's my armor and toughness? Did I forget a piece? | Compares base and effective armor, toughness and knockback resistance. Includes protection enchantments, blocking and absorption. Final mitigation depends on the incoming damage. |
| `attack_readiness()` | Is my attack charged and how fast is this axe? | Shows melee charge, period, attack damage, speed and sweeping ratio. Critical hits, defenses and plugin events can change actual damage. |
| `item_cooldowns()` | How much longer for my shield and pearl? | Checks the actual stacks and groups positive remaining ticks from shortest to longest. Server rules may still prevent use after expiry. |
| `flight_supplies()` | Are my wings about to break? Do any rockets explode? | Separates worn and spare elytra. Groups plain rockets by flight duration and counts explosive and unknown variants separately. Flight range and landing safety remain unverified. |

## Effects, movement and progression

Skill `player-coach`. Time estimates assume 20 TPS. Server lag, refreshed effects and plugin mechanics can affect elapsed time.

| Tool and parameters | Example | What the result means |
|---|---|---|
| `potion_stock()` | Which bottle gives speed? What tipped arrows do I have? | Counts potion, splash, lingering and tipped arrow stacks in storage and offhand. Lists the first 12 stacks and the first three effects each. Raw durations precede delivery and custom scale modifiers. |
| `effect_timeline(seconds?)` | Which effects end in the next 30 seconds? | Sorts active effects by expiry and groups upcoming, later and infinite durations separately. Window 1–3,600 seconds, default 60. Analysis stops above 64 effects. |
| `choose_food()` | What's the least wasteful serving right now? | Ranks at most three candidate slots by hunger restored, then less waste and greater saturation gain. Excludes known special foods and candidates with additional consume effects. |
| `hazard_status()` | Am I low on air? Is Water Breathing active? | Reports remaining air, fire and freezing ticks, accumulated fall distance and relevant protective effects. Flags air at or below 25%. Actual time to damage depends on conditions. |
| `movement_profile()` | Why am I moving and jumping differently? | Shows posture and base versus effective movement, step height, jump strength, gravity, water efficiency and safe fall attributes. Actual blocks per second can differ. |
| `experience_goal(level?)` | How many more XP points do I need to reach 30? | Default 30, target 1–10,000. Compares Paper's current points including partial progress against a vanilla threshold. Rejects inconsistent level and point snapshots. |
| `item_history(item?)` | How many iron picks have I broken? | Defaults to main hand, or supply an item ID. Shows server counters for crafting, use, breakage, pickup and drops. |
| `mob_history(mob)` | How many zombies have I defeated and how often did they kill me? | Supply a living non-player mob ID such as `zombie`. Shows kills and deaths attributed to that mob. Both history queries use resettable statistics. |

## Administrator checks

1. Use `/pandaadmin status <player>` to check which tools qualify for this player. Check custom skill headers, `tools` and disabled skills, then run `/pandaadmin reload` after editing.
2. Prepare two ordinary stacks and one renamed stack of the same material. Expect `locate_stack` to count all three by material. Check that `merge_stacks` excludes incompatible pairs.
3. Put an enchanted book in the offhand and move a tool into the main hand. Verify the actual slot numbers and keys returned by `compare_gear` and `enchant_compatibility`. Check the namespace of custom enchantments.
4. Queries using the standard layout stop if a server replaces the usual 36 storage slots. For missing cooldowns, components or registry data, test against the installed server build.
5. Offline tests use simulated player and item data. Live event handlers, registry extensions and custom items need verification on the relevant server.

## Implementation references

- [Paper data components](https://docs.papermc.io/paper/dev/data-component-api/), [item stacks](https://jd.papermc.io/paper/26.3/org/bukkit/inventory/ItemStack.html), [food properties](https://jd.papermc.io/paper/26.3/io/papermc/paper/datacomponent/item/FoodProperties.html) and [potion contents](https://jd.papermc.io/paper/26.3/io/papermc/paper/datacomponent/item/PotionContents.html).
- [Enchantment compatibility](https://jd.papermc.io/paper/26.3/org/bukkit/enchantments/Enchantment.html), [attributes](https://jd.papermc.io/paper/26.3/org/bukkit/attribute/Attribute.html) and [cooldowns](https://jd.papermc.io/paper/26.3/org/bukkit/entity/HumanEntity.html).
- [Player experience](https://jd.papermc.io/paper/26.3/org/bukkit/entity/Player.html), [Paper's level thresholds](https://github.com/PaperMC/Paper/blob/main/paper-server/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java) and [statistics](https://jd.papermc.io/paper/26.3/org/bukkit/Statistic.html).

[Back to the wiki](Home.md)
