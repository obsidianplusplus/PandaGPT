<!-- nav:top -->
<div align="right">

🌐 **简体中文** · [English](../en/Installation.md) · 📖 [README](../../../README.md) · 🏠 [Wiki 首页](Home.md)

</div>
<!-- /nav:top -->

# 📦 安装与升级

## 环境要求

| 项目 | 要求 |
|---|---|
| 服务端 | **Paper 26.3**（API 版本 `26.3`）；不支持 Spigot 1.12.2，未声明 Folia 兼容 |
| Java | **JDK 25** |
| 网络 | 服务器需要能访问所选的模型服务商；首次启动还会访问 Mojang 官方下载纹理 |
| 模型 | 支持<strong>函数调用（工具调用）</strong>的模型；想使用视觉功能还需要支持图片输入 |

## 三步上手

### 1️⃣ 放入插件

从 GitHub Actions 的构建产物（[Actions](https://github.com/obsidianplusplus/PandaGPT/actions) → 最新一次成功构建 → `PandaGPT-Paper-26.3`）下载 `PandaGPT-3.7.0.jar`，或[自行构建](#build)，放入 `plugins/`，然后重启服务器。升级时先删除旧版本的 JAR。

**升级到 3.7.0**　先停服备份 `plugins/PandaGPT/` 和旧 JAR。保留配置版本 3。重启后先用 `panda 功能 圆环` 验证本地菜单，再执行 `/pandaadmin integrations 玩家名`。核对[新增权限](Permissions-and-Admin.md)后逐项开放。若回退，停服并同时恢复旧 JAR 与对应数据备份。

升级检查建议先保留新权限的默认值。用普通账号发送 `panda 功能 新增` 和 `panda 试算 区块覆盖 -17 -2 17 35`，应能看到可用目录和 16 个区块。对准近处漏斗时测试 `pandagpt.vision`。再按需要授予 `pandagpt.community` 或 `pandagpt.pluginstats`，复核[直连组](Community-Plugins.md)和[扩展组](Expansion-Plugins.md)的上游权限与扩展注册情况。旧版通用占位符查询改由专用工具处理这 22 个扩展标识，使用自定义技能的服务器需要检查旧提示。

首次启动会生成：

```text
plugins/PandaGPT/
├── config.yml          # 主配置
├── knowledge.md        # 服务器资料（规则、玩法、插件说明）
├── lang/*.yml          # 12 种语言文件，可直接修改
├── skills/*.md         # 135 个技能，可修改、新增或关闭
├── prompts/*.md        # system.md、proactive.md、runtime.md
├── assets/             # 自动下载的官方纹理（vanilla-26.3.zip）
├── memory/<UUID>.json  # 地点、目标、笔记与游戏记忆（v3）
└── captures/<UUID>/    # 最近一次视觉采样的图片（可关闭）
```

### 2️⃣ 填写模型密钥

编辑 `plugins/PandaGPT/config.yml`，选择服务商并填写密钥：

```yaml
panda:
  model_selection:
    provider: 'deepseek'        # 20 个预设或自定义接口
    deepseek:
      api_key: 'sk-...'
      model: 'deepseek-chat'
```

> 💡 不想把密钥写进文件？设置环境变量 `PANDAGPT_<服务商>_API_KEY`，例如 `PANDAGPT_DEEPSEEK_API_KEY`。非空的环境变量优先于配置文件。

全部服务商及其区别见 [模型服务商](Model-Providers.md)。

### 3️⃣ 写一点服务器资料并重载

在 `knowledge.md` 中用 Markdown 标题分段写下本服的规则、经济、领地、传送方式和常用插件。Agent 会按需检索相关段落，而不是每次都读整份文件。

```text
/pandaadmin reload
/pandaadmin status
```

`status` 显示服务商是否已配置、技能与工具数量、队列、运行时与视觉状态。技能和工具的实际可用数量受插件集成、技能开关和权限影响。完成后，任何玩家在聊天里说 `panda 你好` 即可开始。

<a id="textures"></a>

## 🖼️ 官方纹理：自动下载

视觉功能需要 Minecraft 原版的方块模型与纹理。**插件会自动处理，不需要任何脚本：**

1. 启动或重载时，如果 `panda.vision.textures.packs` 中有名为 `vanilla-<版本>.zip` 的文件不存在，插件会在后台线程开始下载；
2. 只从 Mojang 官方 HTTPS 主机获取版本清单与客户端，逐层核对官方给出的 **SHA-1 与文件大小**；
3. 客户端 JAR 只当作 ZIP 读取，**绝不加载或执行其中的代码**；只提取方块状态、方块模型、方块纹理与颜色表（约 5,500 个文件）；
4. 先写入临时文件，校验通过后原子替换；完成后立即生效，不需要再重载。

控制台会看到：

```text
[PandaGPT] 正在从 Mojang 官方下载并校验 26.3 渲染资源…
[PandaGPT] 官方纹理已校验，提取了 5579 个渲染资源到 vanilla-26.3.zip。
```

| 场景 | 做法 |
|---|---|
| 服务器无法访问 Mojang | 在其他机器上让插件下载一次，再把 `assets/vanilla-26.3.zip` 复制过来；或填写 `panda.proxy` |
| 想用服务器资源包覆盖原版纹理 | 在 `packs` 中追加 `assets/server-pack.zip`，后面的包覆盖前面的包 |
| 不想自动下载 | `panda.vision.textures.auto_download: false` |
| 完全不需要视觉 | `panda.vision.enabled: false` |

只有文件名符合 `vanilla-<版本>.zip` 的条目会被自动下载，服主自备的资源包不会被改动。

## ⬆️ 从旧版本升级

| 从 | 会发生什么 |
|---|---|
| **3.1 / 3.0**（配置 v2） | 自动备份为 `config-v2-backup.yml`；顶层的 `openai:`、`gemini:` 密钥与地址移入 `panda.model_selection.<服务商>` |
| **2.x 及更早**（配置 v1） | 先备份为 `config-v1-backup.yml`，把 `history_size` 换算为问答轮数，再继续上面的迁移 |
| 旧的玩家命令 `/panda ...` | 3.0 起已全部移除，玩家直接在聊天中说话即可 |
| 记忆文件 | 读取旧 v1/v2，下一次成功写入升级为 v3；升级后不支持降级到旧格式插件 |
| `tools/download_vanilla_assets.py` | 3.2 起删除，由插件自动下载取代 |

旧的 Gemini 地址中的 `?key=%s` 会被自动移除，密钥改为放在请求头中发送。

### 从 3.2.0 升级

停服后备份数据目录与原 JAR，只保留一个启用的 PandaGPT JAR。`config_version` 仍为 3。旧冷却值不会重置，可按需要将 `panda.cooldown` 改为 `1000`。启动时会识别内容匹配旧默认版本的 `prompts/` 和 `skills/` 文件，运行时使用新版内置内容，磁盘原件保持不变。`/pandaadmin status` 的 `bundled_updates` 是这类文件数量，`custom_templates` 列出与内置版本不同的覆盖文件。改过的文件照常生效，建议核对自定义提示中关于命令、权限和结果的描述。

### 智能体运行时的升级行为

升级启动时会补齐新的 `panda.agent.runtime` 默认配置，并在缺少时复制 `prompts/runtime.md`；已有自定义系统提示、主动提示和技能文件不会被覆盖。运行时模板会追加到对话与主动回合；已有自定义核心 `panda` 技能即使未列出四个运行时工具，也可在运行时启用时使用它们。

默认允许 AI 为玩家的多步请求安排最多 3 个自动复查回合，每个回合可能调用模型多次。若先保留计划而不启用自动复查，设 `panda.agent.runtime.max_follow_ups: 0`；若关闭整个运行时，设 `panda.agent.runtime.enabled: false`。普通 AI 主动功能关闭或模型不可用时保持安静，旧版的内置文案回退已移除；紧急局部风险仍走即时动作栏。

重载或重启会清除临时计划与待复查，不会将旧任务自动恢复。长期记忆仍独立保存；旧 v1/v2 文件首次成功写入后升级为 v3，升级后不要再用只支持旧格式的插件读取。详情见[智能体运行时](Agent-Runtime.md)与[游戏记忆](Game-Memory.md)。

<a id="build"></a>

## 🔨 从源码构建

```bash
mvn --batch-mode --no-transfer-progress clean verify
```

产物位于 `target/PandaGPT-3.7.0.jar`。更多细节见 [开发指南](Development.md)。

<!-- nav:bottom -->
---

<div align="center">

⬅️ [🏠 首页](Home.md) &nbsp;·&nbsp; [📚 目录](Home.md) &nbsp;·&nbsp; [🤖 模型服务商](Model-Providers.md) ➡️

</div>
<!-- /nav:bottom -->
