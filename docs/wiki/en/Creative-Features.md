<!-- nav:top -->
<div align="right">

🌐 [简体中文](../zh/Creative-Features.md) · **English** · 📖 [README](../../../README.en.md) · 🏠 [Wiki home](Home.md)

</div>
<!-- /nav:top -->

# ✨ Creative Features

Try `panda help`. Click an example to put it in the chat box, edit it and send when ready. The examples below use the default trigger `panda`.

## 🎒 Before you leave

> `panda What am I missing for the Nether? Give me the two most important things first.`

Panda can check whether you're wearing gold armor, carrying a pickaxe and bringing supplies to relight a portal. It can also check your food. Only worn gold armor counts toward the checklist. Ask Panda to check your bag for a spare pair of boots before crafting more. You can also ask about mining, visiting the End or heading out to sea. Adapt the checklist to the terrain and server rules.

- `panda Which of my items are about to break?` checks all four armor slots and both hands. Items with at most 20% durability remaining are flagged. Enchantments and usage affect how long they'll last.
- `panda How much food have I got if we leave out risky food like pufferfish?` counts the hotbar, main storage and off-hand. Common risky foods appear separately. Nominal food points ignore overfill. Items inside containers are outside the count.

## 🌀 Coordinates and distances

> `panda Where does an Overworld portal at X=-9, Z=15 line up in the Nether?`

Vanilla scaling gives an estimate of X=-2, Z=1 in the Nether. Negative coordinates round down. Y stays unscaled. You can also ask about the block you're standing on. Existing portals, local rules and terrain may affect linking and safe arrival.

> `panda Which way is 13 76 16 from 10 64 20? How far in a straight line?`

Move 3 blocks east and 4 north. That's 5 horizontal blocks toward the northeast. The target is 12 blocks higher, giving a straight-line distance of 13 blocks. Supply just X and Z to skip elevation. Both points must be in the same dimension. The calculation does not load chunks or start guidance.

## 🧱 Building, trading and transport estimates

> `panda How much more cobblestone do I need for 5×4 walls, 3 high, with a 1×2 doorway?`

Counting each corner once gives 14 blocks per layer. Three layers minus the doorway use **40 cobblestone blocks**. If you're carrying 27, that leaves 13 to collect. A count alone won't create a preview. Other estimates work with the figures you give Panda.

| Task | Try asking | How to read the estimate |
|---|---|---|
| Trade cost | `panda At 3 emeralds for 4 items, what would 10 more cost?` | Three whole trades cost 9 emeralds and yield 12 items. Check actual prices and stock separately |
| Gathering trips | `panda I want 100 iron ingots in total. Each trip yields 20 and takes 6 minutes. How much longer?` | With 45 carried, you'd need 55 more. At that yield, allow 3 trips or about 18 minutes |
| Storage | `panda How many empty 27-slot chests do I need for 433 ender pearls?` | If the server allows 16 per stack, that's 27 full stacks plus 1 loose pearl, requiring 28 slots and at least 2 empty chests. No chest contents are read |
| Furnace fuel | `panda Have I got enough coal to smelt 65 sand into glass in one ordinary furnace?` | Panda checks the server's recipe and fuel times. At 200 ticks per item and 1,600 per coal, one cold furnace running continuously needs 9 coal. Recalculate for interruptions or multiple furnaces |

Stock checks for these estimates count base materials in main storage and the hotbar. They exclude off-hand, armor and container contents. For several materials, estimate each separately and combine the shortfalls.

## 🧩 Six guided scenarios

Version 3.4.0 adds six ways to combine existing tools. Describe your situation and goal. Panda chooses steps based on available evidence, the current task and your permissions.

| Scenario | Try asking | What Panda can help with |
|---|---|---|
| Recovery `rescue` | “I just died in a cave. What should I bring before going back?” | Check the recorded death point and drops. Identify what still needs verifying |
| Outpost `outpost` | “I want a temporary camp here. Start with the cost of a 5×5 floor.” | Clarify the purpose and dimensions and estimate materials. Ask separately for a preview or a saved place |
| Transport `logistics` | “How do I move 12 stacks of cobblestone from the mine to my base?” | Check both endpoints, carrying capacity and item count before estimating distance and trips |
| Projects `projects` | “Break my storage hall into supplies, construction and finishing. Where do I start?” | Plan steps, distinguish current progress from a future check |
| Coaching `coaching` | “I'm learning redstone. Give me one hint and wait until I try it.” | Set one small task with a way to check your result. Use `panda style coach` for the session's coaching style |
| Trade comparison `barter` | “Which of these two villagers is cheaper if I need 30 emeralds?” | Verify visible offers and compare whole-batch costs and carried stock for the same target. No trades are executed |

## 🏗️ Ghost-block building preview

> `panda design a 7×7 wooden cabin here with a stone-brick base and a dark oak roof`

The agent composes a building from geometric parts and shows it in place as **fake blocks only you can see**. The world is never changed, and the preview disappears after a few minutes. Afterwards the agent compares the bill of materials with your inventory.

| `shape` | Use |
|---|---|
| `block` | A single block |
| `fill` | Solid box |
| `hollow` | Hollow box (with floor and roof) |
| `walls` | Four walls only |
| `line` | Straight line between two points, for ridges and railings |
| `cylinder` | Cylinder, optionally hollow, for towers |
| `sphere` | Sphere, optionally hollow |
| `pyramid` | Pyramid, optionally hollow, for roofs |

- Coordinates follow the player's facing: x right, y up, z forward. The origin is 2 blocks in front by default (`anchor=front`) or at your feet (`anchor=feet`).
- Parts draw in order and later ones overwrite earlier ones; use `AIR` to cut doors and windows.
- When you're happy, the agent can turn missing materials into a goal or save the design as a note.

| Setting | Default | Meaning |
|---|---|---|
| `features.preview_max_blocks` | 2048 | Blocks per preview; extra blocks are cut off |
| `features.preview_seconds` | 180 | Seconds before it disappears |

## 🧭 Particle guidance

> `panda take me home` · `panda take me to where I just died` · `panda take me to 100 64 -200`

- Action bar shows arrow, distance and height: `🧭 home ↗ 128 blocks · height +12`
- A private particle trail ahead of you
- Ends on arrival, or when you leave the target's world
- Lasts at most `features.guidance_seconds` (600 by default)

With `features.map_url` set, the agent can also hand out clickable web-map links (BlueMap, Dynmap, squaremap…):

```yaml
panda:
  features:
    map_url: 'https://map.example.com/#{world}:{x}:{y}:{z}:50:0:0:0:0:perspective'
```

## ⏰ Reminders

> `panda remind me to harvest wheat in ten minutes` · `panda tell me to head home before dark` · `panda wake me at sunrise`

| Trigger | Meaning |
|---|---|
| `minutes` | After N real minutes |
| `sunset` | Next sunset in the current world |
| `night` | Next nightfall (when mobs start spawning) |
| `sunrise` | Next sunrise |

When due, a chime plays and `[Panda Reminder] ⏰ harvest wheat` appears. Up to `features.max_reminders` per player (10 by default; 0 disables).

## 💀 Death recall

> `panda where did I just die? Is my stuff still there?`

Records your last death's location, time, cause and drops. The time estimate assumes about five minutes in a loaded chunk. Server rules may change that timer. If a death point is recorded, try asking “take me back”. The death point is stored as a special place.

## 📊 Statistics and advancements

> `panda how many diamonds did I mine today?` · `panda what advancement should I do next?`

- Lifetime statistics and changes this session: play time, deaths, kills, blocks mined, distance travelled and more
- Unfinished advancements sorted by how close you are, with what's left

## 📝 Personal notes

> `panda note that I like Japanese-style builds` · `panda to-do: wall in the village` · `panda what's left on my list?`

Notes are to-dos, facts about you (preferences, play style) or plain memos, saved long-term and used in later advice. To remove a finished task, ask Panda to preview matching notes, then follow the confirmation prompt.

## 🗡️ Item inspection

> `panda how long will this sword last?` · `panda is this chestplate worth repairing?`

Durability left, enchantments, anvil repair cost, name and lore of held or worn items.

## 🧑‍🌾 Villager trades

> `panda who nearby sells Mending?` · `panda which villager buys wheat?`

Lists trades from villagers and wandering traders you can see, including enchanted books.

## 💡 More ideas

These emerge naturally from combining tools and skills:

| Scenario | Combination |
|---|---|
| 🗺️ "Plan tonight's expedition" | exploration skill + inventory check + nightfall reminder + saving the start point |
| ⚔️ "Am I ready for the Ender Dragon?" | combat skill + item inspection + player status |
| 🏠 "Design a storage hall in my style" | preferences from notes + ghost preview + material goal |
| 💰 "Can I afford that plot yet?" | Vault balance + prices from server docs |
| 🧭 "Fastest way back to town?" | teleport skill + Essentials warps + distance comparison + command proposal |

<!-- nav:bottom -->
---

<div align="center">

⬅️ [👁️ Vision & Perception](Vision-and-Perception.md) &nbsp;·&nbsp; [📚 Contents](Home.md) &nbsp;·&nbsp; [🔌 Plugin Integrations](Plugin-Integrations.md) ➡️

</div>
<!-- /nav:bottom -->
