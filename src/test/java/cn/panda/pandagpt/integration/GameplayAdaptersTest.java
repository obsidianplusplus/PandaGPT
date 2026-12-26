package cn.panda.pandagpt.integration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.*;
import com.google.gson.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.*;
import org.bukkit.plugin.*;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.*;

public class GameplayAdaptersTest {
    private final ChatGPTIntegration panda = mock(ChatGPTIntegration.class);
    private final Player player = mock(Player.class);
    private final Server server = mock(Server.class);
    private final PluginManager plugins = mock(PluginManager.class);
    private final UUID id = UUID.randomUUID();
    private final ToolContext context =
            new ToolContext(player, new AgentTurn(id, AgentTurn.Kind.CONVERSATION), "en_US");
    private final BlockingQueue<Runnable> main = new LinkedBlockingQueue<>();

    @BeforeEach
    void setup() {
        when(player.getUniqueId()).thenReturn(id);
        when(player.isOnline()).thenReturn(true);
        when(player.hasPermission(anyString())).thenReturn(true);
        when(player.getServer()).thenReturn(server);
        when(server.getPluginManager()).thenReturn(plugins);
        when(server.getPlayer(id)).thenReturn(player);
        when(panda.getServer()).thenReturn(server);
        when(panda.isEnabled()).thenReturn(true);
        var scheduler = mock(BukkitScheduler.class);
        when(server.getScheduler()).thenReturn(scheduler);
        when(scheduler.runTask(eq(panda), any(Runnable.class))).thenAnswer(i -> {
            main.add(i.getArgument(1));
            return null;
        });
    }

    private Plugin install(GameplayAdapter<?> adapter, Class<?>... interfaces) throws Exception {
        Plugin owner = interfaces.length == 0
                ? mock(Plugin.class)
                : mock(Plugin.class, withSettings().extraInterfaces(interfaces));
        when(plugins.getPlugin(adapter.name)).thenReturn(owner);
        when(owner.isEnabled()).thenReturn(true);
        adapter.bind(owner, n -> switch (n) {
            case "su.nightexpress.excellenteconomy.user.CoinsUser" -> Wallet.class;
            case "su.nightexpress.excellenteconomy.api.currency.ExcellentCurrency" -> Coin.class;
            case "com.Zrips.CMI.Containers.CMIUser" -> User.class;
            case "net.Indyuce.mmoitems.MMOItems" -> Mmo.class;
            case "com.bgsoftware.superiorskyblock.api.SuperiorSkyblockAPI" -> Sky.class;
            default -> throw new ClassNotFoundException(n);
        });
        return owner;
    }

    private AgentTool tool(Integration adapter, String name) {
        return adapter.tools(panda).stream()
                .filter(t -> name.equals(t.name()))
                .findFirst()
                .orElseThrow();
    }

    private CompletableFuture<ToolResult> ask(Integration adapter, String name, String params) {
        return tool(adapter, name).call(context, JsonParser.parseString(params).getAsJsonObject());
    }

    private String ok(Integration adapter, String name, String params) throws Exception {
        var result = ask(adapter, name, params).get(2, TimeUnit.SECONDS);
        assertEquals(ToolResult.State.READ, result.state(), result.content());
        return result.content();
    }

    private void error(Integration adapter, String name, String params) throws Exception {
        assertEquals(
                ToolResult.State.ERROR,
                ask(adapter, name, params).get(2, TimeUnit.SECONDS).state());
    }

    @Test
    void absentApisCannotExposeAnyReadAndEverySchemaRejectsForeignSelectors() throws Exception {
        Set<String> names = new HashSet<>();
        for (var a : List.<GameplayAdapter<?>>of(
                new PlayerPointsAdapter(),
                new ExcellentEconomyAdapter(),
                new CmiAdapter(),
                new SuperiorSkyblockAdapter(),
                new MythicMobsAdapter(),
                new MmoItemsAdapter())) {
            assertThrows(ReflectiveOperationException.class, () -> a.bind(mock(Plugin.class), n -> Object.class));
            for (var t : a.tools(panda)) {
                assertTrue(t.independentRead());
                assertTrue(names.add(t.name()));
                assertFalse(t.parameters().get("additionalProperties").getAsBoolean());
                assertFalse(t.available(player));
                error(a, t.name(), "{}");
            }
        }
        assertEquals(12, names.size());
    }

    public interface PointsPlugin {
        Points getAPI();
    }

    public static class Points {
        volatile UUID seen;
        volatile boolean virtual;

        public int look(UUID own) {
            seen = own;
            virtual = Thread.currentThread().isVirtual();
            return 105;
        }
    }

    @Test
    void pointsLookupOffloadsCacheMissAndHandlesLargeTotals() throws Exception {
        var a = new PlayerPointsAdapter();
        var installed = (PointsPlugin) install(a, PointsPlugin.class);
        Points points = new Points();
        when(installed.getAPI()).thenReturn(points);
        var result = ask(a, "playerpoints_budget", "{\"price\":1000000000,\"quantity\":1000000}");
        var callback = main.poll(2, TimeUnit.SECONDS);
        assertNotNull(callback);
        assertTrue(points.virtual);
        assertEquals(id, points.seen);
        assertFalse(result.isDone());
        callback.run();
        assertTrue(result.get().content().contains("total_cost=1000000000000000"));
        assertTrue(result.get().content().contains("shortfall=999999999999895"));
        assertTrue(result.get().content().contains("purchase_executed=false"));
    }

    @Test
    void pointsRejectsMalformedAmountsAndRevokedAccessDuringLookup() throws Exception {
        var a = new PlayerPointsAdapter();
        var installed = (PointsPlugin) install(a, PointsPlugin.class);
        for (String args : List.of(
                "{}",
                "{\"price\":2.1}",
                "{\"price\":0}",
                "{\"price\":2,\"quantity\":-1}",
                "{\"price\":2,\"uuid\":\"private\"}")) error(a, "playerpoints_budget", args);
        verify(installed, never()).getAPI();
        when(installed.getAPI()).thenReturn(new Points());
        var pending = ask(a, "playerpoints_balance", "{}");
        var callback = main.poll(2, TimeUnit.SECONDS);
        assertNotNull(callback);
        when(player.hasPermission("playerpoints.me")).thenReturn(false);
        callback.run();
        assertEquals(ToolResult.State.ERROR, pending.get().state());
        assertFalse(pending.get().content().contains("105"));
    }

    public interface EconomyPlugin {
        Economy getAPI();
    }

    public static class Coin {
        final String name;
        final boolean accessible;

        Coin(String name, boolean accessible) {
            this.name = name;
            this.accessible = accessible;
        }

        public String getId() {
            return name;
        }

        public String getName() {
            return name;
        }

        public String getSymbol() {
            return name;
        }

        public boolean hasPermission(Player player) {
            return accessible;
        }

        public boolean isDecimal() {
            return false;
        }

        public boolean isExchangeAllowed() {
            return accessible;
        }

        public boolean canExchangeTo(Coin other) {
            return name.equals("gold");
        }

        public double floorIfNeeded(double amount) {
            return Math.floor(amount);
        }

        public double getExchangeResult(Coin other, double amount) {
            return amount * 2;
        }

        public boolean isUnderLimit(double amount) {
            return amount < 25;
        }
    }

    public static class Wallet {
        public double getBalance(Coin coin) {
            return 7;
        }
    }

    public static class Economy {
        Map<String, Coin> currencies = Map.of(
                "gold",
                new Coin("gold", true),
                "silver",
                new Coin("silver", true),
                "secret",
                new Coin("secret", false));
        Wallet wallet = new Wallet();
        UUID requested;

        public Optional<Wallet> getCachedUserData(UUID id) {
            requested = id;
            return Optional.ofNullable(wallet);
        }

        public Set<Coin> getCurrencies() {
            return Set.copyOf(currencies.values());
        }

        public Coin getCurrency(String id) {
            return currencies.get(id);
        }

        public boolean canPerformOperations() {
            return true;
        }
    }

    @Test
    void currenciesEnforcePerCurrencyPermissionsAndCacheMissIsNotZero() throws Exception {
        var a = new ExcellentEconomyAdapter();
        var owner = (EconomyPlugin) install(a, EconomyPlugin.class);
        Economy economy = new Economy();
        when(owner.getAPI()).thenReturn(economy);
        String list = ok(a, "excellent_currencies", "{}");
        assertTrue(list.contains("silver"));
        assertFalse(list.contains("secret"));
        error(a, "excellent_balance", "{\"currency\":\"secret\"}");
        assertNull(economy.requested);
        assertTrue(ok(a, "excellent_balance", "{\"currency\":\"gold\"}").contains("7.0"));
        assertEquals(id, economy.requested);
        economy.wallet = null;
        error(a, "excellent_balance", "{\"currency\":\"silver\"}");
    }

    @Test
    void exchangeRespectsDirectionRoundingShortfallAndDestinationLimit() throws Exception {
        var a = new ExcellentEconomyAdapter();
        var owner = (EconomyPlugin) install(a, EconomyPlugin.class);
        when(owner.getAPI()).thenReturn(new Economy());
        String price = "{\"from\":\"gold\",\"to\":\"silver\",\"amount\":10.8}";
        var q = JsonParser.parseString(ok(a, "excellent_exchange_quote", price)).getAsJsonObject();
        assertEquals(10, q.get("rounded_cost").getAsDouble());
        assertEquals(20, q.get("expected_payout").getAsDouble());
        assertEquals(3, q.get("source_shortfall").getAsDouble());
        assertFalse(q.get("within_target_limit").getAsBoolean());
        assertFalse(q.get("exchange_executed").getAsBoolean());
        error(a, "excellent_exchange_quote", price.replace("silver", "secret"));
        error(a, "excellent_exchange_quote", "{\"from\":\"silver\",\"to\":\"gold\",\"amount\":10}");
        when(player.hasPermission("excellenteconomy.command.currency.balance")).thenReturn(false);
        assertFalse(tool(a, "excellent_exchange_quote").available(player));
        error(a, "excellent_exchange_quote", price);
    }

    public interface CmiPlugin {
        UserManager getPlayerManager();
    }

    public static class UserManager {
        Map<UUID, User> entries = new HashMap<>();

        public Map<UUID, User> getAllUsers() {
            return entries;
        }
    }

    public static class User {
        Map<String, Object> homes = new LinkedHashMap<>();

        public Map<String, Object> getHomes() {
            return homes;
        }

        public boolean isAfk() {
            return false;
        }

        public boolean isFlying() {
            return false;
        }

        public boolean isMuted() {
            return true;
        }

        public boolean isJailed() {
            return false;
        }
    }

    @Test
    void cmiBoundsSelfAccessAndChecksEveryCallAgainstPluginReplacement() throws Exception {
        var a = new CmiAdapter();
        var owner = (CmiPlugin) install(a, CmiPlugin.class);
        var users = new UserManager();
        when(owner.getPlayerManager()).thenReturn(users);
        User other = new User();
        other.homes.put("secret", new Object());
        users.entries.put(UUID.randomUUID(), other);
        error(a, "cmi_homes", "{}");
        User own = new User();
        for (int i = 0; i < 40; i++) own.homes.put("home-" + i, "private_location");
        users.entries.put(id, own);
        String homes = ok(a, "cmi_homes", "{}");
        assertTrue(homes.contains("\"partial\":true"));
        assertFalse(homes.contains("secret") || homes.contains("private_location") || homes.contains("home-24"));
        assertTrue(ok(a, "cmi_status", "{}").contains("\"muted\":true"));
        when(player.hasPermission("cmi.command.info")).thenReturn(false);
        error(a, "cmi_status", "{}");
        assertTrue(tool(a, "cmi_homes").available(player));
        when(plugins.getPlugin("CMI")).thenReturn(mock(Plugin.class));
        error(a, "cmi_homes", "{}");
    }

    public static class Sky {
        static Island island;

        public static Sky getPlayer(Player p) {
            return new Sky();
        }

        public Island getIsland() {
            return island;
        }
    }

    public static class Island {
        public String getName() {
            return "orchard";
        }

        public BigDecimal getIslandLevel() {
            return new BigDecimal("2.75");
        }

        public boolean isLocked() {
            return true;
        }

        public int getRatingAmount() {
            return 3;
        }

        public int getIslandSize() {
            return 100;
        }

        public int getEffectiveIslandSize() {
            return 50;
        }

        public int getTeamLimit() {
            return 10;
        }

        public int getCoopLimit() {
            return -1;
        }

        public int getWarpsLimit() {
            return 4;
        }
    }

    @Test
    void superiorIslandDistinguishesTwoRadiiAndNoIsland() throws Exception {
        var a = new SuperiorSkyblockAdapter();
        install(a);
        Sky.island = null;
        assertTrue(ok(a, "superior_island", "{}").contains("No current"));
        Sky.island = new Island();
        assertTrue(ok(a, "superior_island", "{}").contains("2.75"));
        var limits = ok(a, "superior_limits", "{}");
        assertTrue(limits.contains("\"radius_with_build_outside_setting\":100"));
        assertTrue(limits.contains("\"radius_ignoring_build_outside_setting\":50"));
        assertTrue(limits.contains("\"coop_limit\":-1"));
        when(player.hasPermission("superior.island.show")).thenReturn(false);
        error(a, "superior_island", "{}");
    }

    public static class Mmo {
        static ItemStack seen;

        public static String getTypeName(ItemStack item) {
            seen = item;
            return "SWORD";
        }

        public static String getID(ItemStack item) {
            return "RUBY";
        }
    }

    @Test
    void mmoReadsOnlyClonedSelfEquipmentAndChecksPermissions() throws Exception {
        var a = new MmoItemsAdapter();
        install(a);
        var inventory = mock(PlayerInventory.class);
        when(player.getInventory()).thenReturn(inventory);
        var original = mock(ItemStack.class);
        var copy = mock(ItemStack.class);
        var sword = spy(Material.DIAMOND_SWORD);
        doReturn(false).when(sword).isAir();
        when(original.getType()).thenReturn(sword);
        when(original.getAmount()).thenReturn(1);
        when(original.clone()).thenReturn(copy);
        when(copy.getType()).thenReturn(sword);
        when(copy.getAmount()).thenReturn(1);
        when(inventory.getItemInMainHand()).thenReturn(original);
        assertTrue(ok(a, "mmoitems_item", "{}").contains("SWORD:RUBY"));
        assertSame(copy, Mmo.seen);
        String result = ok(a, "mmoitems_equipment", "{}");
        assertTrue(result.contains("\"mainhand\":\"SWORD:RUBY\""));
        assertTrue(result.contains("\"offhand\":\"empty\""));
        error(a, "mmoitems_item", "{\"slot\":\"chest\"}");
        when(player.hasPermission("pandagpt.mmoitems")).thenReturn(false);
        error(a, "mmoitems_equipment", "{}");
    }

    public interface MythicPlugin {
        Helper getAPIHelper();
    }

    public static class Helper {
        int calls;

        public Active getMythicMobInstance(Entity entity) {
            calls++;
            return new Active();
        }
    }

    public static class Active {
        public String getDisplayName() {
            return "Guardian";
        }

        public Type getType() {
            return new Type();
        }

        public double getLevel() {
            return 3.5;
        }
    }

    public static class Type {
        public String getInternalName() {
            return "StoneWatcher";
        }
    }

    @Test
    void mythicOnlyResolvesVisibleTrackedMobsInSentChunks() throws Exception {
        var a = new MythicMobsAdapter();
        var owner = (MythicPlugin) install(a, MythicPlugin.class);
        Helper helper = new Helper();
        when(owner.getAPIHelper()).thenReturn(helper);
        var world = mock(World.class);
        when(player.getWorld()).thenReturn(world);
        when(player.getEyeLocation()).thenReturn(new Location(world, .5, 70, .5));
        when(player.getSentChunkKeys()).thenReturn(Set.of(0L));
        when(world.isChunkLoaded(0, 0)).thenReturn(true);
        var visible = mock(LivingEntity.class);
        var hidden = mock(LivingEntity.class);
        var untracked = mock(LivingEntity.class);
        var unsent = mock(LivingEntity.class);
        var occluded = mock(LivingEntity.class);
        var mobs = List.of(visible, hidden, untracked, unsent, occluded);
        for (var mob : mobs) {
            when(mob.isValid()).thenReturn(true);
            when(mob.isInvisible()).thenReturn(mob == hidden);
            when(mob.isTrackedBy(player)).thenReturn(mob != untracked);
            when(player.canSee(mob)).thenReturn(true);
            when(player.hasLineOfSight(mob)).thenReturn(mob != occluded);
            when(mob.getEyeLocation()).thenReturn(new Location(world, mob == unsent ? -1 : 1, 70, 4));
        }
        doReturn(mobs).when(world).getNearbyEntities(any(BoundingBox.class), any());
        error(a, "mythicmobs_nearby", "{\"radius\":17}");
        assertTrue(ok(a, "mythicmobs_nearby", "{}").contains("StoneWatcher"));
        assertEquals(1, helper.calls);
        when(player.hasPermission("pandagpt.mythicmobs")).thenReturn(false);
        error(a, "mythicmobs_nearby", "{}");
        verify(player, never()).hasLineOfSight(unsent);
        verify(world, never()).getBlockAt(anyInt(), anyInt(), anyInt());
    }
}
