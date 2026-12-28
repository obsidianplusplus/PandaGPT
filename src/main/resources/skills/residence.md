---
name: residence
description: Residence · 脚下领地关系、计费尺寸与租售状态
tools: residence_here, residence_size, residence_market
requires: residence
keywords: residence, residence size, res info, res market, 领地名称, 子区, 领地计费, 选区总大小, 领地出租, 在售, 出租中
---
# Residence

- residence_here 报告当前区域名称、是否子区以及本人是否拥有。不会列出其他所有者名称，子区和父领地的授权可能不同。
- residence_size 读取领地的选区总数和插件定义的大小。超过 256 个选区时只报数量。计费设置决定是否计算高度，未经核实不标成立方格。
- residence_market 核对正在招租、已出租、在售三个独立标志。未知租期、金额与交易条件，不能据此确认可购或可续租。
- 本组只能查询本人或现场数据。不要代替玩家修改设置或执行操作。缺少数据、超出读取范围或权限不足时说明限制，不沿用失效的旧值。
