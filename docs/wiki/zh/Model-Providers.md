<!-- nav:top -->
<div align="right">

🌐 **简体中文** · [English](../en/Model-Providers.md) · 📖 [README](../../../README.md) · 🏠 [Wiki 首页](Home.md)

</div>
<!-- /nav:top -->

# 🤖 模型服务商

PandaGPT 提供 **20 种服务商配置和 1 个自定义接口**。配置好目标服务商的密钥、地址与模型后，切换 `panda.model_selection.provider` 并重载即可。

## 一览

| 编号 `provider` | 服务商 | 接口格式 | 默认模型 | 默认图片输入 |
|---|---|---|---|:---:|
| `openai` | OpenAI | OpenAI | `gpt-4.1-mini` | ✅ |
| `gemini` | Google Gemini | Gemini 原生 | `gemini-3.8-flash` | ✅ |
| `anthropic` | Anthropic Claude | Claude Messages 原生 | `claude-sonnet-5-5` | ✅ |
| `azure` | Azure OpenAI | OpenAI（`api-key` 请求头） | 部署名 | ✅ |
| `xai` | xAI Grok | OpenAI 兼容 | `grok-4` | ✅ |
| `mistral` | Mistral AI | OpenAI 兼容 | `mistral-medium-latest` | ✅ |
| `groq` | Groq | OpenAI 兼容 | `openai/gpt-oss-120b` | ❌ |
| `openrouter` | OpenRouter（数百个模型） | OpenAI 兼容 | `openai/gpt-4.1-mini` | ✅ |
| `deepseek` | DeepSeek 深度求索 | OpenAI 兼容 | `deepseek-chat` | ❌ |
| `qwen` | 阿里云百炼 · 通义千问 | OpenAI 兼容 | `qwen-plus` | ❌ |
| `moonshot` | 月之暗面 · Kimi | OpenAI 兼容 | `kimi-k2-turbo-preview` | ❌ |
| `zhipu` | 智谱 · GLM | OpenAI 兼容 | `glm-4.6` | ❌ |
| `doubao` | 火山方舟 · 豆包 | OpenAI 兼容 | `doubao-seed-1-6-250615` | ✅ |
| `siliconflow` | 硅基流动 | OpenAI 兼容 | `deepseek-ai/DeepSeek-V3` | ❌ |
| `hunyuan` | [腾讯混元 · TokenHub](https://cloud.tencent.com/document/product/1823/131208) | OpenAI 兼容 | `hy4-flash` | ✅ |
| `stepfun` | [阶跃星辰](https://platform.stepfun.com/docs/zh/guides/models/step-5) | OpenAI 兼容 | `step-5` | ✅ |
| `together` | [Together AI](https://docs.together.ai/docs/serverless/models) | OpenAI 兼容 | `Qwen/Qwen3.5-9B` | ✅ |
| `fireworks` | [Fireworks AI](https://fireworks.ai/models/fireworks/glm-5p3-flash) | OpenAI 兼容 | `accounts/fireworks/models/glm-5p3-flash` | ✅ |
| `cerebras` | [Cerebras](https://inference-docs.cerebras.ai/capabilities/tool-use) | OpenAI 兼容 | `gpt-oss-120b` | ❌ |
| `sambanova` | [SambaNova](https://docs.sambanova.ai/docs/api-reference/chat-completions/create-chat-based-completion) | OpenAI 兼容 | `gpt-oss-120b` | ❌ |
| `custom` | 任意 OpenAI 兼容接口 | OpenAI 兼容 | 需填写 | ❌ |

> ⚠️ 模型名称会随服务商更新而变化，表中只是默认值。请以服务商控制台中你的账号实际可用的模型为准。

## 配置方式

每家服务商在 `panda.model_selection` 下有独立的一段，互不干扰，可以同时保存多家的密钥，随时切换：

```yaml
panda:
  model_selection:
    provider: 'anthropic'          # 当前使用的服务商
    anthropic:
      api_key: 'sk-ant-...'
      api_url: 'https://api.anthropic.com/v1/messages'
      model: 'claude-sonnet-5-5'
      vision: true                 # 模型是否接受图片
    deepseek:
      api_key: 'sk-...'
      api_url: 'https://api.deepseek.com/chat/completions'
      model: 'deepseek-chat'
      vision: false
```

| 字段 | 说明 |
|---|---|
| `api_key` | 密钥。也可以用环境变量 `PANDAGPT_<编号大写>_API_KEY`，非空时优先 |
| `api_url` | 接口地址。必须是 HTTPS，不能带查询参数、片段或 URL 凭据。留空时使用默认地址 |
| `model` | 模型名，只允许字母、数字和 `._:/-` |
| `vision` | 是否把视觉采样的图片发给模型。关闭后 Agent 只拿到文字形式的观察结果（对象编号、方块、距离、实体），视觉功能仍然可用，只是看不到像素 |

## 让服主和玩家切换模型

`panda.model_selection.provider` 可以填写上表中的编号，也可以填写 `profiles` 中的配置名。一个服务商可以有多个配置名，共用这一服务商的密钥和接口地址。下例假定已为 Together AI 与 Cerebras 配置密钥，将这些字段合并进已有的 `model_selection` 区域即可。

```yaml
panda:
  model_selection:
    provider: together
    profiles:
      text_only:
        provider: together
        model: Qwen/Qwen3.5-9B
        vision: false
    player_choices: [text_only, cerebras]
```

- 自定义配置最多 32 项。每项填写 `provider` 和 `model`，`vision` 可选，省略时沿用服务商配置。配置名限 1 至 32 个小写英文字母、数字、短横线或下划线，首字符须为字母或数字。`default` 和内置服务商编号是保留名。
- 服主执行 `/pandaadmin models` 可查当前模型、已配置的选项和玩家候选。`/pandaadmin model text_only` 更改全服默认值、保存配置并重载服务。配置完整不代表模型账号已取得访问权限。
- `player_choices` 默认空列表，最多列出 8 个不同的编号或配置名。只有显式列出、已配置密钥的备选项会向具备 `pandagpt.models` 的玩家开放。服主可先仅开放同一服务商的不同配置。
- 玩家在聊天发送 `panda 模型` 查看选项，发送 `panda 切换模型 text_only` 切换当前会话，发送 `panda 恢复默认模型` 回到服主默认值。请等待当前回答和排队消息完成。成功切换会清空临时对话、候选引用、任务计划和未确认命令，并取消相关后台工作。独立提醒和长期游戏记忆仍保留，后续回答可能把相关游戏记录发送给新服务商。
- 更换模型后可用 `panda 看看我的背包，做一把铁镐还差什么` 测试多步工具调用，再用 `panda 那斧头呢` 检查追问。

### 3.4.0 新预设的接入差异

| 编号 | 默认行为和官方参考 |
|---|---|
| `hunyuan` | 使用腾讯云 TokenHub 的标准接口和对应 API Key。`hy4-flash` 预设关闭深度思考，支持图片与函数调用。参见[深度思考设置](https://cloud.tencent.com/document/product/1823/131208)和[接入示例](https://developer.cloud.tencent.com/article/2793945)。 |
| `stepfun` | 默认使用国内地址。海外账号应按控制台修改为相应地址。`step-5` 使用低推理强度，保留工具请求的协议字段。参见[工具调用示例](https://platform.stepfun.com/cookbook/step-5-tool-calling)和[请求参数](https://platform.stepfun.com/docs/zh/api-reference/chat/chat-completion-create)。 |
| `together` | `Qwen/Qwen3.5-9B` 预设关闭推理模式，支持图片和工具调用。参见[模型清单](https://docs.together.ai/docs/serverless/models)和[推理开关](https://docs.together.ai/docs/inference/chat/reasoning)。 |
| `fireworks` | 使用完整的 `accounts/fireworks/models/...` 模型路径。参见[调用示例](https://docs.fireworks.ai/getting-started/quickstart)和[多步工具调用](https://docs.fireworks.ai/guides/reasoning)。 |
| `cerebras` | 使用文本模型 `gpt-oss-120b` 和低推理强度。参见[工具兼容性](https://inference-docs.cerebras.ai/capabilities/tool-use)和[推理设置](https://inference-docs.cerebras.ai/capabilities/reasoning)。 |
| `sambanova` | 使用 SambaNova 的独立密钥和接口，默认也是 `gpt-oss-120b` 和低推理强度。参见[聊天接口参数](https://docs.sambanova.ai/docs/api-reference/chat-completions/create-chat-based-completion)和[工具示例](https://docs.sambanova.ai/docs/en/integrations/smolagents)。 |

上述推理开关及强度只对对应预设中的默认模型 ID 生效。更换模型时请核对图片、工具和输出预算。推理模型可能先消耗部分输出额度，若频繁出现截断，请检查 `panda.max_output_tokens` 以及请求和回合超时。

## 工具调用兼容性

插件会在同一回合内逐步增加工具声明。请选支持多轮函数调用的模型，使用网关时保留工具名称、参数、调用编号、结果及下述协议字段。能进行普通文本聊天的接口也可能缺少工具能力。

模型的 `vision` 参数只控制是否发送图片。采样还需启用 `panda.vision.enabled` 并具有 `pandagpt.vision` 权限。准星工具 `inspect_target` 使用单射线，返回文字结果。

## 各家说明

<details>
<summary><b>OpenAI</b></summary>

使用 Chat Completions 接口与 `max_completion_tokens`。支持并行工具调用与图片输入。

</details>

<details>
<summary><b>Google Gemini</b></summary>

地址中的 `%s` 会替换为模型名。密钥通过 `x-goog-api-key` 请求头发送。工具调用后，插件会在回合内原样带回响应中的 `thoughtSignature`。

</details>

<details>
<summary><b>Anthropic Claude</b></summary>

使用原生 Messages 接口和 `x-api-key`、`anthropic-version` 请求头。连续工具结果合并为一条 user 消息，错误结果标为 `is_error: true`。思考内容块不会展示给玩家。

</details>

<details>
<summary><b>Azure OpenAI</b></summary>

`api_url` 必须填写，例如 `https://<资源名>.openai.azure.com/openai/v1/chat/completions`；`model` 填写**部署名**。密钥通过 `api-key` 请求头发送。

</details>

<details>
<summary><b>国内服务商（DeepSeek、通义千问、Kimi、智谱、豆包、硅基流动）</b></summary>

都使用 OpenAI 兼容接口，插件会自动改用 `max_tokens` 字段。

- **豆包**：`model` 可以填写模型名或火山方舟的推理接入点 ID（`ep-...`）。
- **通义千问**：想使用图片，请换成视觉模型（例如 `qwen-vl-plus`）并设置 `vision: true`。
- **DeepSeek** 使用 `provider: deepseek` 时，若模型返回 `reasoning_content`，插件会在后续带工具的请求中原样回传。开启历史且预算允许时，最终回复的这一字段也会随该轮一起暂存在会话内存。它不会作为答复显示、写入对话日志或存入游戏记忆。StepFun 和 Fireworks 仅对工具调用消息回传此字段。自定义接口与其他兼容预设不回传该字段。

</details>

<details>
<summary><b>OpenRouter、Groq、xAI、Mistral</b></summary>

OpenRouter 用一个密钥即可访问数百个模型，模型名写成 `厂商/模型`，例如 `anthropic/claude-sonnet-5-5`。Groq 以极快的推理速度著称，适合对响应时间敏感的服务器。

</details>

<details>
<summary><b>自定义兼容接口 <code>custom</code></b></summary>

适用于支持 `tools`、`tool_choice`（`auto` 和 `none`）及多轮结果回传的 OpenAI Chat Completions 兼容接口。必须填写 HTTPS `api_url` 与 `model`。

</details>

## 模型选择建议

| 需求 | 建议 |
|---|---|
| 完整体验（含看图） | 选择 `vision: true` 且工具调用稳定的模型，例如 Claude、GPT、Gemini、豆包 |
| 成本优先 | DeepSeek、通义千问、GLM 等，关闭 `vision` 后视觉功能仍以文字形式工作 |
| 国内网络 | 国内服务商直连；国际服务商可配置 `panda.proxy`（HTTP CONNECT 代理） |
| 速度优先 | Groq，或各家的 flash / mini / turbo 系列 |

> 每回合默认最多 8 个模型步骤，最后一步留给回答。最低值 2 只够一次工具阶段加最终回复。需要先查找工具、再调用并回答时请至少保留 3 步。详见[配置参考](Configuration.md#agent)。

## 网络与重试

- `panda.requests.timeout_seconds` 限制单次模型请求，包含网络重试与读取响应。`panda.agent.turn_timeout_seconds` 限制整个回合，包括工具等待。
- 只对 HTTP 429/502/503/504 与连接失败重试，遵守 `Retry-After`。重试只会重新获取模型回复，**不会重复执行工具**。
- 响应体大小有上限（默认 1 MiB），错误信息不会包含原始响应、地址或密钥。
- 代理：`panda.proxy` 支持 HTTP CONNECT 代理。使用账号密码时，需要在 JVM 参数中加入 `-Djdk.http.auth.tunneling.disabledSchemes=`，插件检测到未设置时会在控制台提醒。

<!-- nav:bottom -->
---

<div align="center">

⬅️ [📦 安装与升级](Installation.md) &nbsp;·&nbsp; [📚 目录](Home.md) &nbsp;·&nbsp; [💬 和 Panda 对话](Talking-to-Panda.md) ➡️

</div>
<!-- /nav:bottom -->