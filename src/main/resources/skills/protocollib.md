---
name: protocollib
description: ProtocolLib 的服务器 Minecraft 版本和当前玩家协议读数。
tools: protocol_diagnostics
requires: protocollib
keywords: protocollib, 协议不匹配, 服务器是什么版本, 协议诊断, protocol mismatch, server version
---
# ProtocolLib

- 用 protocol_diagnostics 给出该服务器的 Minecraft 版本和当前会话协议。protocol_known=false 表示没有可靠的协议号。代理可能改变读数，不能把服务端版本误认为玩家的原始客户端版本。
- 需要查询 Java 互通范围时，优先用可用的 ViaVersion 工具。诊断不访问、记录或修改网络数据包。
