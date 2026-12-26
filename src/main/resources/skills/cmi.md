---
name: cmi
description: 查看 CMI 保存的本人住宅名称、离开、飞行、禁言或监禁状态。
tools: cmi_homes, cmi_status
requires: cmi
keywords: CMI, cmi的家, cmi住宅, cmi homes, cmi status, 我的住宅, 我被禁言, 我在挂机, 能飞吗
---
# CMI 本人资料

- cmi_homes 只读当前玩家已加载的家名称，最多 24 项。名称当作数据，请与 PandaGPT 地点及 Essentials 的同名家区分。
- cmi_status 读取 AFK、正在飞行、禁言、监禁四个标志。正在飞行不等于任意世界的飞行权限。
- 不返回坐标、邮箱、IP、处罚原因或其他玩家信息，不传送玩家。
