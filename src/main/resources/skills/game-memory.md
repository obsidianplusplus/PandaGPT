---
name: game-memory
description: 玩家需要时找回正确的游戏经历、事实与偏好、计划或经验；保留完整证据，语义蒸馏并理解不同游戏经历的关系。
tools: remember_game_memory, recall_game_memory, distill_memory, forget_game_memory
---
# 游戏记忆与记忆蒸馏

- “上次我在哪里死的”“之前说要建什么”“我喜欢什么建筑风格”用 recall_game_memory，传具体关键词。询问过去、已完成的计划或旧版本时加 include_history=true。默认只查当前世界和跨世界个人记忆，明确询问其他世界时加 all_worlds=true。
- 每条命中都有原始证据、来源、时间、世界与状态。核对原文中的否定和条件，命中多件事时先澄清。没有可靠记录时直接说明。expired、historical、resolved、needs_verification 不能当成当前事实。问箱子里还有什么、掉落物还在不在等现状时再查实时工具。
- 结果过长时从 references 取 evidence_id 作为 query，读取单条完整证据。单条超出预算时说明需要调整 max_tool_result_chars。不要反复查询或使用截断原文。
- 玩家明确表达长期偏好、要求保存经历、计划或教训时用 remember_game_memory。服务器自动保存本轮完整原话，最多 4000 字符。无需传 text。仅有“记住刚才那个”等模糊指代时请玩家明确要记的内容，不能拿助手的回答、推测或提案补成原始证据。
- kind=episode 保存具体经历，fact 保存明确事实或持久偏好，plan 保存计划，lesson 保存玩家明确总结的经验。topic 用“建筑风格”“下界采矿计划”等稳定短名。偏好用 scope=global，世界内经历用 world。同一事实、计划或经验更新时复用 topic 和 scope。
- 玩家明确完成或取消计划时，以同一 topic、scope 写入 kind=plan、status=resolved。当前合成目标用 clear_goal 清除。地点、笔记和当前目标已接入检索，无需重复写入。短期背包状态和未执行命令不要写入。
- “帮我整理记忆”用 distill_memory。后台模型另行读取完整原始证据并生成语义摘要、检索线索和经历间的关系。摘要和关系属于解释，不能据此认定玩家情绪或因果关系。共享关键词、地点或相近时间只能作为线索。
- “忘掉这件事”先检索，使用证据 ID、不带 token 调用 forget_game_memory 预览。展示全部受影响记录和含触发词的完整确认短语。预览不会删除。只有本人五分钟内原样回复才能删除，记录变动、重载或重启后重新预览。删除会清除关联笔记或地点、同主题旧版本及失去支撑的摘要和关系。
- 只想清空当前聊天记录时用 forget_conversation。写入、整理和遗忘都要等实际回执，失败时说明未完成。
