package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.tools.ProjectTools.*;

import java.util.*;

final class TimingLabPlans {
    private TimingLabPlans() {}

    static List<Plan> list() {
        return List.of(
                plan(
                        "container_signal",
                        "容器信号",
                        "Calculate a standard comparator reading for equal-stack items in a uniform container",
                        v -> containerSignal(v[0], v[1], v[2]),
                        new Input("slots", "容器格数", 1, 512, 27),
                        new Input("stack", "每格上限", 1, 99, 64),
                        new Input("items", "现有物品", 0, 50688, 648)),
                plan(
                        "sorter_threshold",
                        "分拣阈值",
                        "Solve minimum number of filter items for a target comparator strength after fixed filler items",
                        v -> sorterThreshold(v[0], v[1], v[2], v[3]),
                        new Input("slots", "槽数", 1, 512, 5),
                        new Input("stack", "每格上限", 1, 99, 64),
                        new Input("fillers", "占位件数", 0, 50688, 4),
                        new Input("strength", "目标强度", 1, 15, 3)),
                plan(
                        "clock_alignment",
                        "时钟交会",
                        "Find first simultaneous pulses and repeat period for two clocks with offsets in game ticks",
                        v -> clockAlignment(v[0], v[1], v[2], v[3]),
                        new Input("cycle_a", "甲周期", 1, 4096, 12),
                        new Input("offset_a", "甲起始刻", 0, 4095, 3),
                        new Input("cycle_b", "乙周期", 1, 4096, 20),
                        new Input("offset_b", "乙起始刻", 0, 4095, 7)),
                plan(
                        "pulse_train",
                        "脉冲工作量",
                        "Count rising edges and total active game ticks in a finite interval starting high",
                        v -> pulseTrain(v[0], v[1], v[2]),
                        new Input("on_ticks", "开启刻", 1, 10000, 4),
                        new Input("off_ticks", "关闭刻", 1, 10000, 7),
                        new Input("duration", "观察刻", 1, 10000, 83)),
                plan(
                        "binary_panel",
                        "二进制灯板",
                        "Encode an unsigned number on an ordered lamp bank, reporting lit bit indices from zero",
                        v -> binaryPanel(v[0], v[1]),
                        new Input("value", "无符号值", 0, 65535, 173),
                        new Input("bits", "灯数", 1, 16, 8)));
    }

    static Report containerSignal(long slots, long stack, long items) {
        long cap = slots * stack;
        require(items <= cap, "Contents exceed capacity");
        return new Report()
                .add("signal", "强度", items == 0 ? 0 : 1 + 14 * items / cap)
                .add("full_pct", "占用百分比", round(100.0 * items / cap))
                .add("space", "剩余容量", cap - items);
    }

    static Report sorterThreshold(long slots, long stack, long fillers, long strength) {
        long cap = slots * stack, min = Math.max(1, ceil((strength - 1) * cap, 14));
        require(fillers <= cap, "Too many fillers");
        long more = Math.max(0, min - fillers);
        return new Report()
                .add("min_total", "最低总量", min)
                .add("filter_items", "需补目标物", more)
                .add("fits_empty_single_slot", "数量不超过一组", more <= stack)
                .add("below_if_one_removed", "移走一个低于阈值", fillers + more == min);
    }

    static Report clockAlignment(long cycle_a, long offset_a, long cycle_b, long offset_b) {
        require(offset_a < cycle_a && offset_b < cycle_b, "Offset must fall within cycle");
        long period = cycle_a / gcd(cycle_a, cycle_b) * cycle_b, first = -1;
        for (long t = offset_a; t < period; t += cycle_a)
            if (t % cycle_b == offset_b) {
                first = t;
                break;
            }
        return new Report()
                .add("coincide", "有交点", first >= 0)
                .add("first_tick", "首个交点", first < 0 ? "none" : first)
                .add("period", "共同周期", period);
    }

    static Report pulseTrain(long on_ticks, long off_ticks, long duration) {
        long cycle = on_ticks + off_ticks, high = duration / cycle * on_ticks + Math.min(duration % cycle, on_ticks);
        return new Report()
                .add("rising_edges", "上升沿", ceil(duration, cycle))
                .add("high_ticks", "总高电平刻", high)
                .add("actual_duty_pct", "实际占空比百分比", round(100.0 * high / duration));
    }

    static Report binaryPanel(long value, long bits) {
        require(value < (1L << bits), "More lamps are needed");
        List<Integer> lit = new ArrayList<>();
        for (int i = 0; i < bits; i++) if ((value & (1L << i)) != 0) lit.add(i);
        String encoded = Long.toBinaryString(value);
        return new Report()
                .add("high_bit_left", "高位在左", "0".repeat((int) bits - encoded.length()) + encoded)
                .add("lit_bits_from_zero", "亮灯位号", lit)
                .add("dark", "熄灭数量", bits - lit.size());
    }
}
