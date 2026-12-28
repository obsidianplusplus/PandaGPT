package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.tools.ProjectTools.*;

import java.util.*;

final class MarketPlans {
    private MarketPlans() {}

    static List<Plan> list() {
        return List.of(
                plan(
                        "unit_offer",
                        "整包比价",
                        "Compare two pack deals using actual whole-pack purchase cost for a target",
                        v -> unitOffer(v[0], v[1], v[2], v[3], v[4]),
                        new Input("target", "目标件数", 1, 10000, 90),
                        new Input("size_a", "甲包件数", 1, 10000, 16),
                        new Input("price_a", "甲包总价", 1, 10000, 30),
                        new Input("size_b", "乙包件数", 1, 10000, 64),
                        new Input("price_b", "乙包总价", 1, 10000, 105)),
                plan(
                        "mixed_offer",
                        "混合采购优化",
                        "Minimize total payment using both bundle sizes, then minimize excess quantity",
                        v -> mixedOffer(v[0], v[1], v[2], v[3], v[4]),
                        new Input("target", "目标数量", 1, 10000, 90),
                        new Input("size_a", "甲包件数", 1, 10000, 16),
                        new Input("price_a", "甲包价", 1, 10000, 30),
                        new Input("size_b", "乙包件数", 1, 10000, 64),
                        new Input("price_b", "乙包价", 1, 10000, 105)),
                plan(
                        "commission_quote",
                        "手续费结算",
                        "Round the percentage fee up per sale and subtract a flat listing cost",
                        v -> commissionQuote(v[0], v[1], v[2]),
                        new Input("price", "成交额", 1, 10000, 1350),
                        new Input("rate_pct", "手续费百分比", 0, 100, 6),
                        new Input("flat", "固定费", 0, 1000000, 10)),
                plan(
                        "break_even",
                        "开店回本",
                        "Recover fixed cost with a whole-unit sales margin or identify a nonviable price",
                        v -> breakEven(v[0], v[1], v[2]),
                        new Input("fixed", "固定成本", 1, 10000, 5200),
                        new Input("variable", "单件成本", 0, 1000000, 32),
                        new Input("price", "单件售价", 1, 10000, 48)),
                plan(
                        "loot_split",
                        "队伍战利品分配",
                        "Reserve a common pool and distribute indivisible loot among equal participants",
                        v -> lootSplit(v[0], v[1], v[2]),
                        new Input("items", "总战利品", 1, 1000000, 271),
                        new Input("pool", "公会保留", 0, 1000000, 30),
                        new Input("members", "人数", 1, 10000, 7)),
                plan(
                        "weighted_shares",
                        "贡献分红",
                        "Split a whole amount by three contribution weights with largest remainders",
                        v -> weightedShares(v[0], v[1], v[2], v[3]),
                        new Input("total", "分红总额", 1, 10000, 101),
                        new Input("a", "甲权重", 1, 10000, 5),
                        new Input("b", "乙权重", 1, 10000, 3),
                        new Input("c", "丙权重", 1, 10000, 2)),
                plan(
                        "event_teams",
                        "组队平衡",
                        "Fit a roster into as few teams as possible within inclusive minimum and maximum sizes",
                        v -> eventTeams(v[0], v[1], v[2]),
                        new Input("players", "玩家人数", 1, 10000, 29),
                        new Input("minimum", "每队最少", 1, 10000, 4),
                        new Input("maximum", "每队最多", 1, 10000, 6)),
                plan(
                        "round_robin",
                        "循环赛赛程量",
                        "Plan a single round-robin tournament with parallel arenas and a barrier between rounds",
                        v -> roundRobin(v[0], v[1], v[2]),
                        new Input("teams", "队伍数量", 2, 1024, 9),
                        new Input("arenas", "场地数", 1, 10000, 3),
                        new Input("minutes", "每场分钟", 1, 10000, 12)),
                plan(
                        "drop_probability",
                        "掉落概率",
                        "At least one success over independent trials using a chance per 10000",
                        v -> dropProbability(v[0], v[1]),
                        new Input("chance_bp", "万分概率", 0, 10000, 125),
                        new Input("attempts", "尝试次数", 1, 1000000, 200)),
                plan(
                        "attempt_budget",
                        "目标把握次数",
                        "Minimum independent attempts to meet a target probability, rates per 10000",
                        v -> attemptBudget(v[0], v[1]),
                        new Input("chance_bp", "单次万分概率", 1, 10000, 50),
                        new Input("confidence_pct", "目标百分比", 1, 99, 95)));
    }

    static Report unitOffer(long target, long size_a, long price_a, long size_b, long price_b) {
        long a = ceil(target, size_a), b = ceil(target, size_b), ca = a * price_a, cb = b * price_b;
        return new Report()
                .add("cost_a", "甲花费", ca)
                .add("cost_b", "乙花费", cb)
                .add("surplus_a", "甲余量", a * size_a - target)
                .add("surplus_b", "乙余量", b * size_b - target)
                .add("cheaper", "低价方案", ca == cb ? "tie" : ca < cb ? "A" : "B");
    }

    static Report mixedOffer(long target, long size_a, long price_a, long size_b, long price_b) {
        long best = Long.MAX_VALUE, extra = Long.MAX_VALUE, ba = 0, bb = 0;
        for (long a = 0; a <= ceil(target, size_a); a++) {
            long b = ceil(Math.max(0, target - a * size_a), size_b),
                    c = a * price_a + b * price_b,
                    left = a * size_a + b * size_b - target;
            if (c < best || (c == best && left < extra)) {
                best = c;
                extra = left;
                ba = a;
                bb = b;
            }
        }
        return new Report()
                .add("packs_a", "甲包数", ba)
                .add("packs_b", "乙包数", bb)
                .add("cost", "花费", best)
                .add("excess", "超出", extra);
    }

    static Report commissionQuote(long price, long rate_pct, long flat) {
        long cut = ceil(price * rate_pct, 100);
        return new Report()
                .add("commission", "比例费用", cut)
                .add("total_fees", "总费用", cut + flat)
                .add("net", "到手", price - flat - cut);
    }

    static Report breakEven(long fixed, long variable, long price) {
        long margin = price - variable;
        return new Report()
                .add("margin", "每件毛利", margin)
                .add("possible", "能否回本", margin > 0)
                .add("units", "保本销量", margin > 0 ? ceil(fixed, margin) : "unreachable");
    }

    static Report lootSplit(long items, long pool, long members) {
        require(pool <= items, "Reserve exceeds total");
        long net = items - pool;
        return new Report()
                .add("per_person", "每人基础", net / members)
                .add("extra_recipients", "多一份人数", net % members)
                .add("standard_recipients", "基础份人数", members - net % members);
    }

    static Report weightedShares(long total, long a, long b, long c) {
        long[] shares = shares(total, a, b, c);
        return new Report()
                .add("a", "甲份额", shares[0])
                .add("b", "乙份额", shares[1])
                .add("c", "丙份额", shares[2]);
    }

    static Report eventTeams(long players, long minimum, long maximum) {
        require(minimum <= maximum, "Invalid team limits");
        long teams = ceil(players, maximum);
        return new Report()
                .add("teams", "最少队数", teams)
                .add("shortfall", "最低人数缺口", Math.max(0, teams * minimum - players))
                .add("base_size", "当前基础人数", players / teams)
                .add("one_extra_teams", "多一人的队数", players % teams);
    }

    static Report roundRobin(long teams, long arenas, long minutes) {
        long rounds = teams % 2 == 0 ? teams - 1 : teams, matches = teams / 2, slots = ceil(matches, arenas);
        return new Report()
                .add("rounds", "轮数", rounds)
                .add("games", "总场次", teams * (teams - 1) / 2)
                .add("byes_per_round", "每轮轮空", teams % 2)
                .add("minutes", "总分钟", rounds * slots * minutes);
    }

    static Report dropProbability(long chance_bp, long attempts) {
        double p = chance_bp / 10000.0, success = -Math.expm1(attempts * Math.log1p(-p));
        return new Report()
                .add("at_least_one_pct", "至少一次百分比", round(success * 100))
                .add("none_pct", "全空百分比", round((1 - success) * 100))
                .add("expected", "期望成功次数", round(attempts * p));
    }

    static Report attemptBudget(long chance_bp, long confidence_pct) {
        long n = chance_bp == 10000
                ? 1
                : Math.max(1, (long)
                        Math.ceil(Math.log1p(-confidence_pct / 100.0) / Math.log1p(-chance_bp / 10000.0) - 1e-10));
        return new Report()
                .add("attempts", "最少尝试", n)
                .add("target_pct", "目标百分比", confidence_pct)
                .add("expected_drops", "期望成功次数", round(n * chance_bp / 10000.0));
    }
}
