package cn.panda.pandagpt.integration;

import static cn.panda.pandagpt.agent.Schema.*;
import static cn.panda.pandagpt.integration.VerifiedPublicApi.*;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.ToolResult;
import com.google.gson.JsonObject;
import java.lang.reflect.Method;
import java.util.*;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** ExcellentEconomy 2.8. The Player overload calls getOrFetch, so only use the UUID cache overload. */
public final class ExcellentEconomyAdapter extends GameplayAdapter<ExcellentEconomyAdapter.Api> {
    private static final String BALANCE = "excellenteconomy.command.currency.balance";
    private static final String EXCHANGE = "excellenteconomy.command.currency.exchange";
    private static final String CURRENCY = "su.nightexpress.excellenteconomy.api.currency.ExcellentCurrency";

    public ExcellentEconomyAdapter() {
        super("ExcellentEconomy");
    }

    public String id() {
        return "excellenteconomy";
    }

    record Api(
            Method provider,
            Method currencies,
            Method currency,
            Method user,
            Method balance,
            Method permitted,
            Method id,
            Method name,
            Method symbol,
            Method decimal,
            Method exchangeAllowed,
            Method exchangeTo,
            Method floor,
            Method exchangeResult,
            Method withinLimit,
            Method operations) {}

    Api bind(Class<?> plugin, Resolver classes) throws ReflectiveOperationException {
        var provider = getter(plugin, "getAPI");
        var type = provider.getReturnType();
        var c = classes.find(CURRENCY);
        var u = classes.find("su.nightexpress.excellenteconomy.user.CoinsUser");
        return new Api(
                provider,
                method(type, "getCurrencies", Set.class, false),
                method(type, "getCurrency", c, false, String.class),
                method(type, "getCachedUserData", Optional.class, false, UUID.class),
                method(u, "getBalance", double.class, false, c),
                method(c, "hasPermission", boolean.class, false, Player.class),
                method(c, "getId", String.class, false),
                method(c, "getName", String.class, false),
                method(c, "getSymbol", String.class, false),
                method(c, "isDecimal", boolean.class, false),
                method(c, "isExchangeAllowed", boolean.class, false),
                method(c, "canExchangeTo", boolean.class, false, c),
                method(c, "floorIfNeeded", double.class, false, double.class),
                method(c, "getExchangeResult", double.class, false, c, double.class),
                method(c, "isUnderLimit", boolean.class, false, double.class),
                method(type, "canPerformOperations", boolean.class, false));
    }

    public List<AgentTool> tools(ChatGPTIntegration plugin) {
        var amount = new JsonObject();
        amount.addProperty("type", "number");
        amount.addProperty("description", "Positive source amount up to 1 billion. Currency rounding rules apply.");
        return List.of(
                read(
                        "excellent_currencies",
                        "List ExcellentEconomy currency IDs, names, decimal support and symbols permitted for this player.",
                        object(),
                        BALANCE,
                        this::catalog),
                read(
                        "excellent_balance",
                        "Return the current player's cached balance for an accessible ExcellentEconomy currency.",
                        object(string("currency", "Currency ID from excellent_currencies", true)),
                        BALANCE,
                        this::balance),
                read(
                        "excellent_exchange_quote",
                        "Estimate ExcellentEconomy exchange payout, rounding, available funds and target limit. Never exchanges money.",
                        object(
                                string("from", "Source currency ID", true),
                                string("to", "Destination currency ID", true),
                                new Field("amount", amount, true)),
                        EXCHANGE,
                        this::quote,
                        BALANCE));
    }

    private ToolResult catalog(Player p, JsonObject args, Api a, Plugin installed) throws ReflectiveOperationException {
        var provider = a.provider.invoke(installed);
        var currencies = (Set<?>) a.currencies.invoke(provider);
        var rows = new ArrayList<Map<String, Object>>();
        int inspected = 0;
        for (var c : currencies) {
            if (rows.size() >= 20 || inspected >= 128) break;
            inspected++;
            if (!(boolean) a.permitted.invoke(c, p)) continue;
            rows.add(Map.of(
                    "id",
                    NpcShopReadSupport.text((String) a.id.invoke(c)),
                    "name",
                    NpcShopReadSupport.text((String) a.name.invoke(c)),
                    "symbol",
                    NpcShopReadSupport.text((String) a.symbol.invoke(c)),
                    "decimals",
                    a.decimal.invoke(c)));
        }
        return ToolResult.ok(
                JSON.toJson(Map.of("available_currencies", rows, "partial", inspected < currencies.size())));
    }

    private static Object currency(Api a, Object provider, String id, Player p) throws ReflectiveOperationException {
        if (id.isBlank() || id.length() > 80) return null;
        var c = a.currency.invoke(provider, id);
        return c != null && (boolean) a.permitted.invoke(c, p) ? c : null;
    }

    private static Object cached(Api a, Object provider, Player p) throws ReflectiveOperationException {
        return ((Optional<?>) a.user.invoke(provider, p.getUniqueId())).orElse(null);
    }

    private ToolResult balance(Player p, JsonObject args, Api a, Plugin installed) throws ReflectiveOperationException {
        var provider = a.provider.invoke(installed);
        var c = currency(a, provider, text(args, "currency"), p);
        if (c == null) return ToolResult.error("Unknown or inaccessible currency. Check excellent_currencies.");
        var user = cached(a, provider, p);
        if (user == null) return unavailable();
        double balance = (double) a.balance.invoke(user, c);
        if (!Double.isFinite(balance)) return unavailable();
        return ToolResult.ok(JSON.toJson(Map.of("currency", a.id.invoke(c), "own_cached_balance", balance)));
    }

    private ToolResult quote(Player p, JsonObject args, Api a, Plugin installed) throws ReflectiveOperationException {
        double requested = args.get("amount").getAsDouble();
        if (!Double.isFinite(requested) || requested <= 0 || requested > 1_000_000_000)
            return ToolResult.error("Enter a positive amount up to 1 billion.");
        var provider = a.provider.invoke(installed);
        var source = currency(a, provider, text(args, "from"), p);
        var target = currency(a, provider, text(args, "to"), p);
        if (source == null || target == null || a.id.invoke(source).equals(a.id.invoke(target)))
            return ToolResult.error("Choose two different accessible currencies from excellent_currencies.");
        if (!(boolean) a.operations.invoke(provider)
                || !(boolean) a.exchangeAllowed.invoke(source)
                || !(boolean) a.exchangeTo.invoke(source, target))
            return ToolResult.error("This exchange route is currently unavailable. No funds moved.");
        var user = cached(a, provider, p);
        if (user == null) return unavailable();
        double amount = (double) a.floor.invoke(source, requested);
        if (!Double.isFinite(amount) || amount <= 0 || amount > requested)
            return ToolResult.error("Amount invalid after currency rounding.");
        double payout = (double) a.exchangeResult.invoke(source, target, amount);
        double funds = (double) a.balance.invoke(user, source);
        double current = (double) a.balance.invoke(user, target);
        if (!Double.isFinite(payout) || !Double.isFinite(funds) || !Double.isFinite(current + payout))
            return unavailable();
        if (payout <= 0) return ToolResult.error("Amount too small to exchange.");
        return ToolResult.ok(JSON.toJson(Map.of(
                "from",
                a.id.invoke(source),
                "to",
                a.id.invoke(target),
                "requested",
                requested,
                "rounded_cost",
                amount,
                "expected_payout",
                payout,
                "source_shortfall",
                Math.max(0, amount - funds),
                "within_target_limit",
                a.withinLimit.invoke(target, current + payout),
                "exchange_executed",
                false)));
    }
}
