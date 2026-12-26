package cn.panda.pandagpt.integration;

import static cn.panda.pandagpt.agent.Schema.*;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.ToolResult;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.bukkit.entity.Player;

/** A PlayerPoints cache miss can synchronously load the database. Isolate look(UUID) from Bukkit. */
public final class PlayerPointsAdapter extends GameplayAdapter<PlayerPointsAdapter.Api> {
    private static final String ME = "playerpoints.me";
    private static final Semaphore LIMIT = new Semaphore(4);

    record Api(Method getAPI, Method look) {}

    public PlayerPointsAdapter() {
        super("PlayerPoints");
    }

    public String id() {
        return "playerpoints";
    }

    Api bind(Class<?> plugin, Resolver classes) throws ReflectiveOperationException {
        var getter = VerifiedPublicApi.getter(plugin, "getAPI");
        return new Api(getter, VerifiedPublicApi.method(getter.getReturnType(), "look", int.class, false, UUID.class));
    }

    public List<AgentTool> tools(ChatGPTIntegration plugin) {
        return List.of(
                async(
                        "playerpoints_balance",
                        "Own PlayerPoints point balance. No transfers or leaderboard.",
                        object(),
                        ME,
                        (p, args, a, installed) -> lookup(plugin, p, a.getAPI.invoke(installed), a.look, 0, 0)),
                async(
                        "playerpoints_budget",
                        "Calculate total cost, shortfall and maximum affordable count using own PlayerPoints. Quote only, not a purchase.",
                        object(
                                integer("price", "Whole points for one item (1–1,000,000,000)", true),
                                integer("quantity", "Requested amount (1–1,000,000), defaults to 1", false)),
                        ME,
                        (p, args, a, installed) -> {
                            int price, quantity;
                            try {
                                price = positive(args, "price", 1_000_000_000);
                                quantity = args.has("quantity") ? positive(args, "quantity", 1_000_000) : 1;
                            } catch (ArithmeticException | IllegalArgumentException invalid) {
                                return CompletableFuture.completedFuture(ToolResult.error(
                                        "Use a positive whole price up to 1 billion and quantity up to 1 million."));
                            }
                            return lookup(plugin, p, a.getAPI.invoke(installed), a.look, price, quantity);
                        }));
    }

    private CompletableFuture<ToolResult> lookup(
            ChatGPTIntegration plugin, Player p, Object api, Method look, int price, int quantity) {
        var scheduler = p.getServer().getScheduler();
        UUID id = p.getUniqueId();
        if (api == null || !LIMIT.tryAcquire()) return CompletableFuture.completedFuture(unavailable());
        var result = new CompletableFuture<ToolResult>();
        try {
            Thread.ofVirtual().name("pandagpt-points").start(() -> {
                try {
                    int points = (int) look.invoke(api, id);
                    if (result.isDone()) return;
                    scheduler.runTask(plugin, () -> {
                        if (result.isDone()) return;
                        if (!plugin.isEnabled()
                                || !allowed(p, ME)
                                || plugin.getServer().getPlayer(id) != p) {
                            result.complete(unavailable());
                            return;
                        }
                        String report = "PlayerPoints current_balance=" + points;
                        if (price > 0) {
                            long cost = (long) price * quantity;
                            report += " unit_price=" + price + " quantity=" + quantity + " total_cost=" + cost
                                    + " shortfall=" + Math.max(0L, cost - points) + " affordable_count="
                                    + Math.max(0, points / price) + " purchase_executed=false";
                        }
                        result.complete(ToolResult.ok(report));
                    });
                } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
                    result.complete(unavailable());
                } finally {
                    LIMIT.release();
                }
            });
        } catch (RuntimeException ex) {
            LIMIT.release();
            throw ex;
        }
        return result.completeOnTimeout(unavailable(), 3, TimeUnit.SECONDS);
    }
}
