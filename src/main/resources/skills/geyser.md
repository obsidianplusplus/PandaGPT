---
name: geyser
description: Geyser-Spigot 基岩版连接、表单状态、延迟和桥接版本范围。
tools: geyser_session, geyser_versions
requires: geyser
keywords: geyser, 基岩版延迟, 基岩版表单, 手机端卡住, 手机能进吗, 基岩版本, 基岩版支持, bedrock version, bedrock ping
---
# Geyser-Spigot

- 用 geyser_session 检查本人的本地 Geyser 会话。若 form_open 为真，可以提示先处理正在打开的表单。没有读取表单内容。单次 ping_ms 是当时读数，缺失时未知。没有本地会话不代表玩家使用 Java 版。
- geyser_versions 的 protocol 过滤器只接受基岩版协议号，java_target 是桥接目标。partial=true 时代码只列出了部分版本。桥接支持不保证入服，账号关联应另查 Floodgate。
