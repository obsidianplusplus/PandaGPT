---
name: viaversion
description: ViaVersion 的本人客户端协议、服务器协议与跨版本支持范围。
tools: via_client, via_versions
requires: viaversion
keywords: viaversion, 跨版本, 版本互通, Java版能进吗, 协议版本, 哪些版本能进, 客户端版本, java protocol, supported versions
---
# ViaVersion

- 查询本人的 Java 连接时用 via_client。代理或桥接层可能会翻译协议，版本段不能还原用户实际安装的补丁号。protocol_known=false 时说明读数未知。
- 查询允许互通的 Java 版本用 via_versions，可传 protocol 整数协议号。默认按协议号降序显示最多 32 条，partial=true 表示不完整。版本号与协议号不同，不要把 1.21 写成整数。列表无法证明玩家能通过白名单或其他入服条件。
