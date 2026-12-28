package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.tools.ProjectTools.*;

import java.util.*;

final class SupplyLinePlans {
    private SupplyLinePlans() {}

    static List<Plan> list() {
        return List.of(
                plan(
                        "line_bottleneck",
                        "瓶颈诊断",
                        "Compare supply per minute, processing capacity and output transport, all in common units",
                        v -> lineBottleneck(v[0], v[1], v[2], v[3]),
                        new Input("input", "每分钟供给", 1, 10000, 240),
                        new Input("machines", "设备数", 1, 10000, 4),
                        new Input("rate", "单机每分钟", 1, 10000, 45),
                        new Input("output", "出口每分钟", 1, 10000, 150)),
                plan(
                        "feed_buffer",
                        "停机缓冲",
                        "Size the input buffer for downstream downtime, then calculate catch-up time under continued input",
                        v -> feedBuffer(v[0], v[1], v[2], v[3]),
                        new Input("inflow", "每分钟流入", 1, 10000, 96),
                        new Input("minutes", "停机分钟", 1, 10000, 8),
                        new Input("recovery", "恢复后每分钟处理", 1, 10000, 160),
                        new Input("stack", "每格物品数", 1, 99, 64)),
                plan(
                        "parallel_furnaces",
                        "熔炉并行排产",
                        "Distribute items across furnaces with whole fuel units paid separately per furnace",
                        v -> parallelFurnaces(v[0], v[1], v[2], v[3]),
                        new Input("items", "物品数", 1, 1000000, 385),
                        new Input("furnaces", "炉数", 1, 10000, 8),
                        new Input("seconds", "单件秒数", 1, 10000, 10),
                        new Input("fuel_capacity", "单燃料可烧件数", 1, 10000, 8)),
                plan(
                        "nested_cargo",
                        "潜影盒运输",
                        "Minimize shulker boxes in a single inventory by mixing boxed and loose stacks",
                        v -> nestedCargo(v[0], v[1], v[2]),
                        new Input("items", "物品总数", 1, 1000000, 12000),
                        new Input("stack", "每组数量", 1, 99, 64),
                        new Input("slots", "可用格数", 1, 10000, 22)),
                plan(
                        "round_trip_time",
                        "运输工时",
                        "Account for loading, unloading and returns except the last trip",
                        v -> roundTripTime(v[0], v[1], v[2], v[3], v[4]),
                        new Input("items", "运输量", 1, 1000000, 2300),
                        new Input("capacity", "单趟装载", 1, 10000, 576),
                        new Input("outbound", "去程秒", 1, 10000, 120),
                        new Input("inbound", "返程秒", 1, 10000, 90),
                        new Input("handling", "每趟装卸秒", 1, 10000, 30)),
                plan(
                        "reorder_level",
                        "库存预警线",
                        "Compute a reorder point, time to safety stock and whole-batch refill target",
                        v -> reorderLevel(v[0], v[1], v[2], v[3], v[4]),
                        new Input("stock", "当前库存", 0, 1000000, 430),
                        new Input("consumption", "每分钟消耗", 1, 10000, 25),
                        new Input("lead", "到货分钟", 1, 10000, 14),
                        new Input("safety", "安全库存", 0, 1000000, 120),
                        new Input("batch", "每批数量", 1, 10000, 64)),
                plan(
                        "cascade_craft",
                        "两级合成反推",
                        "Reverse a two-stage craft with intermediate inventory and whole batches at both stages",
                        v -> cascadeCraft(v[0], v[1], v[2], v[3], v[4], v[5]),
                        new Input("goal", "成品目标", 1, 10000, 47),
                        new Input("out", "每次成品", 1, 10000, 4),
                        new Input("intermediate", "每次用中间件", 1, 10000, 3),
                        new Input("stored", "已有中间件", 0, 1000000, 7),
                        new Input("batch", "每次中间件产量", 1, 10000, 6),
                        new Input("raw", "每批原料", 1, 10000, 5)),
                plan(
                        "recipe_mix",
                        "双原料配平",
                        "Find maximum runs from two independently limited ingredients and shortages for the next run",
                        v -> recipeMix(v[0], v[1], v[2], v[3], v[4]),
                        new Input("stock_a", "甲库存", 0, 1000000, 80),
                        new Input("need_a", "每次甲", 1, 10000, 7),
                        new Input("stock_b", "乙库存", 0, 1000000, 95),
                        new Input("need_b", "每次乙", 1, 10000, 4),
                        new Input("yield_each", "每次产量", 1, 10000, 3)),
                plan(
                        "reserve_yield",
                        "损耗备料",
                        "Backsolve raw units for a target with a whole-percent retention floor and reserve",
                        v -> reserveYield(v[0], v[1], v[2]),
                        new Input("goal", "交付目标", 1, 10000, 600),
                        new Input("reserve", "额外备用", 0, 1000000, 64),
                        new Input("loss_pct", "预计损耗百分比", 0, 99, 12)),
                plan(
                        "storage_partition",
                        "分仓预算",
                        "Separate stack and container ceilings for three incompatible nonmixing stock lines",
                        v -> storagePartition(v[0], v[1], v[2], v[3]),
                        new Input("a", "甲数量", 1, 10000, 900),
                        new Input("b", "乙数量", 1, 10000, 72),
                        new Input("c", "丙数量", 1, 10000, 114),
                        new Input("slots", "每仓格数", 1, 10000, 27)));
    }

    static Report lineBottleneck(long input, long machines, long rate, long output) {
        long process = machines * rate, through = Math.min(input, Math.min(process, output));
        List<String> stops = new ArrayList<>();
        if (input == through) stops.add("input");
        if (process == through) stops.add("processing");
        if (output == through) stops.add("output");
        return new Report()
                .add("limits", "瓶颈", stops)
                .add("per_minute", "每分钟通过", through)
                .add("backlog", "每分钟积压", input - through)
                .add("minimum_machines_for_supply", "吃满供给所需机器", ceil(input, rate));
    }

    static Report feedBuffer(long inflow, long minutes, long recovery, long stack) {
        long pending = inflow * minutes;
        return new Report()
                .add("outage_stock", "停机积压", pending)
                .add("slots", "需留格数", ceil(pending, stack))
                .add("drain_minutes", "清空分钟", recovery > inflow ? ceil(pending, recovery - inflow) : "no_recovery");
    }

    static Report parallelFurnaces(long items, long furnaces, long seconds, long fuel_capacity) {
        long low = items / furnaces, extra = items % furnaces, high = ceil(items, furnaces);
        return new Report()
                .add("heavy_furnaces", "多装一件的炉", extra)
                .add("regular_load", "每炉基础量", low)
                .add("peak_load", "最忙炉件数", high)
                .add("seconds", "完工秒数", high * seconds)
                .add(
                        "fuel",
                        "独立燃料数",
                        (furnaces - extra) * ceil(low, fuel_capacity) + extra * ceil(low + 1, fuel_capacity));
    }

    static Report nestedCargo(long items, long stack, long slots) {
        long stacks = ceil(items, stack), boxes = ceil(Math.max(0, stacks - slots), 26);
        return new Report()
                .add("stacks", "总组数", stacks)
                .add("fits", "单次可装", boxes <= slots)
                .add("boxes_if_possible", "可行时盒数", boxes <= slots ? boxes : -1)
                .add("loose_stacks_if_possible", "可行时外置组数", boxes <= slots ? Math.max(0, stacks - 27 * boxes) : -1)
                .add("trips_with_full_boxes", "全盒最少趟数", ceil(stacks, 27 * slots));
    }

    static Report roundTripTime(long items, long capacity, long outbound, long inbound, long handling) {
        long trips = ceil(items, capacity);
        return new Report()
                .add("trips", "趟数", trips)
                .add("last_load", "末趟装载", items - (trips - 1) * capacity)
                .add("seconds", "总秒数", trips * (outbound + handling) + (trips - 1) * inbound);
    }

    static Report reorderLevel(long stock, long consumption, long lead, long safety, long batch) {
        long point = consumption * lead + safety;
        return new Report()
                .add("threshold", "预警线", point)
                .add("reorder_now", "立即补货", stock <= point)
                .add("minutes_above_safety", "安全余分钟", Math.max(0, stock - safety) / consumption)
                .add("batches_above_threshold", "补过线批次", ceil(Math.max(0, point + 1 - stock), batch));
    }

    static Report cascadeCraft(long goal, long out, long intermediate, long stored, long batch, long raw) {
        long finalRuns = ceil(goal, out),
                need = finalRuns * intermediate,
                first = ceil(Math.max(0, need - stored), batch);
        return new Report()
                .add("final_runs", "成品批数", finalRuns)
                .add("part_runs", "部件批数", first)
                .add("raw", "所需原料", first * raw)
                .add("part_extra", "部件结余", stored + first * batch - need)
                .add("product_extra", "成品结余", finalRuns * out - goal);
    }

    static Report recipeMix(long stock_a, long need_a, long stock_b, long need_b, long yield_each) {
        long n = Math.min(stock_a / need_a, stock_b / need_b);
        return new Report()
                .add("runs", "批数", n)
                .add("products", "总产量", n * yield_each)
                .add("next_a", "下一批缺甲", Math.max(0, (n + 1) * need_a - stock_a))
                .add("next_b", "下一批缺乙", Math.max(0, (n + 1) * need_b - stock_b));
    }

    static Report reserveYield(long goal, long reserve, long loss_pct) {
        long need = goal + reserve, input = ceil(need * 100, 100 - loss_pct);
        return new Report()
                .add("input", "原料", input)
                .add("kept", "预算保留", input * (100 - loss_pct) / 100)
                .add("extra_over_goal", "超过交付量", input - goal);
    }

    static Report storagePartition(long a, long b, long c, long slots) {
        long x = ceil(a, 64),
                y = ceil(b, 16),
                z = c,
                solo = ceil(x, slots) + ceil(y, slots) + ceil(z, slots),
                mix = ceil(x + y + z, slots);
        return new Report()
                .add("slots_by_type", "各类格数", List.of(x, y, z))
                .add("separate", "分仓", solo)
                .add("mixed", "合仓", mix)
                .add("saved", "可省", solo - mix);
    }
}
