<!-- nav:top -->
<div align="right">

🌐 [简体中文](../zh/Game-Memory.md) · **English** · 📖 [README](../../../README.en.md) · 🏠 [Wiki home](Home.md)

</div>
<!-- /nav:top -->

# 🧠 Game memory and distillation

Panda can find server-recorded deaths and advancements, experiences saved at the player's request, preferences, plans, lessons, places, notes and the current goal. Each player has a separate `memory/<UUID>.json` file that survives restarts.

## Saving and recalling memories

```text
<Steve> panda remember that I prefer Chinese architecture. I dislike modern buildings except in the capital.
<Steve> panda what style do I prefer for my house?
[Panda] You prefer Chinese architecture. You also made an exception for modern buildings in the capital.

<Steve> panda remember my Nether mining plan. First quartz, then ancient debris.
<Steve> panda what was I planning to mine first?
[Panda] You planned to mine quartz first, then ancient debris.
```

Replies depend on the evidence available. Panda should tell you when it has no reliable record. If you only say “remember that”, it should ask which fact to save.

The server supplies the player's complete current message, including negation, conditions and hypotheticals. `remember_game_memory` accepts up to 4,000 characters and `add_note` up to 200. The server also binds `update_plan` to the original request. The model can omit the quote. Legacy calls that submit a rewritten or partial quote are rejected. Assistant replies, guesses and unexecuted commands cannot substitute for player evidence.

Updates to a fact, plan or lesson reuse its topic and world scope. Personal preferences usually apply across worlds. The [agent runtime](Agent-Runtime.md) manages temporary steps and background checks separately. These do not automatically create long-term memories. Recording a plan in game memory does not schedule a check.

## Retrieval and accuracy

- By default Panda searches the current world and global personal memories. Players can request a search across worlds. Historical queries can include superseded, expired and resolved records.
- Search covers topics, original evidence, retrieval cues and available semantic summaries. It uses English words, adjacent pairs of Chinese characters and selected synonyms, including “Nether”, “地狱” and “下界”. These hints affect retrieval only. They cannot change the original evidence or expand the scope of a deletion.
- Relevance determines the order, with time breaking ties. A result may include related experiences one relationship away, subject to the same world, category, status and count limits. When multiple records fit, Panda should ask which one you mean.
- Each question can include up to three relevant memories within a character budget. The `recall_game_memory` tool accepts a `query` of up to 200 characters. Long results return `references`. Query an exact `evidence_id` to retrieve one complete record. UUID queries skip relationship expansion and match only that ID.
- Results include the original text, source, time, world, position and status. Changed places are marked `needs_verification`. A death record can tell you what dropped at the time. Check live state to find out whether those items are still there. If a complete record or deletion preview exceeds the tool budget, narrow the query or adjust `panda.agent.max_tool_result_chars`.

## Deleting records and clearing chat

```text
<Steve> panda forget my architecture preference
[Panda] This will delete the preference and its older versions. Check the preview and send “panda 确认遗忘 <UUID from this preview>”.
<Steve> panda 确认遗忘 <UUID from this preview>
[Panda] Confirmed records deleted.
```

1. `forget_game_memory` uses the evidence ID to preview all affected records. `forget_place` and `remove_note` use the same confirmation process. The preview leaves the data untouched.
2. Check the list and send the exact phrase from the preview within five minutes. The example uses a placeholder for the actual UUID. Keep the words `确认遗忘` exactly as shown, even in English. The server directly checks the player, one-use token, evidence set and revision. Confirmation requires no additional model call. A new preview replaces the old token. Request another preview after an evidence change, reload, restart or timeout.
3. Deletion removes dependent summaries and relationships, plus older versions of the same fact, plan or lesson within the same scope. Linked places and notes are also deleted to prevent regeneration. Use `clear_goal` for the current crafting goal.

An explicit request such as `panda clear my chat history` invokes `forget_conversation` to clear conversation history, temporary references, runtime plans and scheduled plan checks. Long-term memories, places, notes and crafting goals remain. Vague statements and questions such as “how do I clear my chat?” cannot authorize a reset.

## Independent indexes and semantic distillation

| Category | Evidence | Rules |
|---|---|---|
| `episodes` | Deaths, advancements and saved experiences | Retain individual occurrences and timestamps |
| `facts` | Preferences, places and facts | Use the latest evidence per topic and world |
| `plans` | To-dos, the current crafting goal and stated plans | Completed or cancelled plans no longer appear as active |
| `lessons` | Lessons explicitly stated by the player | Keep the latest version per topic and avoid inferring lessons from isolated events |

Each category keeps up to 96 original records and 24 index entries. Frequent events cannot consume another category's quota. Older retained records stay searchable even when they lack index entries. Evidence beyond the retention limit is evicted.

When distillation is enabled, evidence changes queue a background model pass. You can also ask `panda organize my memories`. Requests for one player are combined. One global worker handles up to 32 queued jobs. Each pass reads up to the latest 12 records per category within 24,000 characters of whole evidence. Oversized records are skipped and previous summaries are excluded from the input. This adds requests and costs at the configured provider.

The model can produce up to 32 summaries and 64 explained relationships. For instance, it might link a death in lava to a later plan to prepare fire resistance potions. Interpretations retain evidence IDs. A possible link cannot establish causation or a player's emotions. Before saving, the server checks the evidence snapshot, module settings and model instance. Stale results are discarded. Failures preserve raw evidence and committed interpretations.

Persistence tools report success only after an atomic write. Corrupt files, unsupported versions, failed loads and full queues return errors. Legacy v1/v2 files upgrade to v3 on the next successful write. Old excerpts cannot reconstruct full conversations. Avoid downgrading upgraded data to a plugin supporting only v1/v2.

## Configuration

```yaml
panda:
  memory:
    enabled: true
    distillation: true
    distill_output_tokens: 4096
    recall_limit: 6
    context_chars: 1800
```

- `enabled` controls game memory and recall independently of vision and perception. Disabling it preserves existing data.
- `distillation` enables indexes and background semantic analysis. When disabled, retrieval searches only original evidence.
- `distill_output_tokens` sets a separate output budget from 512 to 8,192 tokens.
- `recall_limit` sets the result limit from 1 to 12.
- `context_chars` sets the automatic memory budget from 256 to 4,000 characters.

Loaded-player capacity follows `panda.perception.max_players`. Hide the tools with `panda.agent.disabled_skills: [game-memory]`. Independent read-only tools can wait in parallel up to `panda.agent.max_parallel_reads` (default 3, range 1–8). Writes, deletions and unmarked tools run serially. Results preserve call order and Bukkit access stays on the main thread.

Upgrades preserve customized `prompts/system.md` files. Merge the updated retrieval and storage rules into custom prompts. Relevant memories are sent to the configured model provider as context or tool results. See [Privacy & Security](Privacy-and-Security.md).

<!-- nav:bottom -->
---

<div align="center">

⬅️ [🧭 Agent Runtime](Agent-Runtime.md) &nbsp;·&nbsp; [📚 Contents](Home.md) &nbsp;·&nbsp; [📜 Skills & Prompts](Skills-and-Prompts.md) ➡️

</div>
<!-- /nav:bottom -->
