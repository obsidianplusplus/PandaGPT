package cn.panda.pandagpt.integration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.panda.pandagpt.agent.*;
import cn.panda.pandagpt.vision.BlockRaycaster;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.*;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class CommunityAdaptersTest {
    static final UUID ME = UUID.randomUUID(), OTHER = UUID.randomUUID();

    enum Kind {
        None,
        Message,
        PLOT,
        FARM
    }

    public interface Owner extends Plugin {
        Fixture getRegionManager();

        Collection<Fixture> getMarriages();

        Fixture getPlayerManager();

        Kind isDisabled(Player p);

        boolean isPlayerGameModeAllowed(Player p);

        Fixture getBackpackCachedOnly(OfflinePlayer p);

        boolean isProtectable(Block b);

        boolean isProtectedExact(Block b);

        boolean isProtected(Block b);

        boolean isProtectable(Entity e);

        boolean isProtected(Entity e);
    }
    /** Mock upstream method shapes without bundling third-party implementation classes. */
    public static final class Fixture {
        static Fixture current;
        UUID self = ME;
        boolean loaded = true, hidden = false;
        int overlaps = 1, profiles = 1;
        Kind kind = Kind.PLOT;
        Inventory storage = mock(Inventory.class);

        public static Fixture getInstance() {
            return current;
        }

        public static Fixture getCore() {
            return current;
        }

        public static Fixture getApi() {
            return current;
        }

        public static Fixture getByLoc(Location l) {
            assertEquals(64, l.getBlockY());
            return current;
        }

        public static Fixture getByItem(ItemStack stack) {
            return current;
        }

        public static Fixture getBrew(ItemStack stack) {
            return current;
        }

        public static Fixture getBPlayer(Player p) {
            return current;
        }

        public static Optional<Fixture> find(OfflinePlayer p) {
            return Optional.ofNullable(current);
        }

        public Fixture getOnlineUser(Player p) {
            return this;
        }

        public boolean isWorldClaimable(String name) {
            return loaded;
        }

        public Optional<Fixture> getExactClaimAt(Fixture user) {
            return Optional.of(this);
        }

        public long getClaimBlocks(Fixture user) {
            return 512L;
        }

        public Optional<UUID> getOwner() {
            return Optional.of(self);
        }

        public boolean isChildClaim() {
            return true;
        }

        public boolean isAdminClaim() {
            return false;
        }

        public Fixture adaptUser(Player p) {
            return this;
        }

        public int getMaxHomeSlots(Fixture p) {
            return 8;
        }

        public int getFreeHomeSlots(Fixture p) {
            return 2;
        }

        public int getMaxPublicHomeSlots(Fixture p) {
            return 3;
        }

        public boolean isUserWarmingUp(Fixture p) {
            return true;
        }

        public boolean isLoaded() {
            return loaded;
        }

        public Optional<Fixture> getClaimAt(Location location) {
            return Optional.of(this);
        }

        public Fixture town() {
            return this;
        }

        public Fixture claim() {
            return this;
        }

        public Kind getType() {
            return kind;
        }

        public boolean isPlotMember(UUID u) {
            assertEquals(Kind.PLOT, kind);
            return true;
        }

        public boolean isPlotManager(UUID u) {
            assertEquals(Kind.PLOT, kind);
            return false;
        }

        public Optional<Fixture> getUserTown(Player p) {
            return Optional.of(this);
        }

        public Fixture role() {
            return this;
        }

        public String getName() {
            return "Camp\nHills";
        }

        public int getLevel() {
            return 6;
        }

        public int getClaimCount() {
            return 20;
        }

        public Fixture getUserPreferences(Player p) {
            return this;
        }

        public boolean isAutoClaimingLand() {
            return false;
        }

        public boolean isTownChatTalking() {
            return true;
        }

        public boolean isTownMessages() {
            return true;
        }

        public boolean isSubzone() {
            return true;
        }

        public boolean isOwner(UUID u) {
            return self.equals(u);
        }

        public int getAreaCount() {
            return 2;
        }

        public long getTotalSize() {
            return 800L;
        }

        public boolean isForRent() {
            return true;
        }

        public boolean isRented() {
            return false;
        }

        public boolean isForSell() {
            return false;
        }

        public boolean isEnabled(UUID world) {
            return loaded;
        }

        public Fixture getClaimAt(UUID world, int x, int y, int z) {
            return this;
        }

        public boolean isWilderness() {
            return false;
        }

        public boolean isTown() {
            return false;
        }

        public boolean isSubdivision() {
            return true;
        }

        public UUID getOwnerUniqueId() {
            return self;
        }

        public Fixture getPlayerData(UUID world, UUID u) {
            assertEquals(ME, u);
            return this;
        }

        public UUID getUniqueId() {
            return self;
        }

        public int getRemainingClaimBlocks() {
            return 20;
        }

        public int getBlocksAccruedPerHour() {
            return 4;
        }

        public int getBonusClaimBlocks() {
            return 5;
        }

        public int getAccruedClaimBlocks() {
            return 40;
        }

        public List<Fixture> getRegionsByLocation(Location l) {
            return Collections.nCopies(overlaps, this);
        }

        public boolean isSold() {
            return false;
        }

        public double getPricePerPeriod() {
            return 33.5;
        }

        public Kind getSellType() {
            return kind;
        }

        public boolean isAllowSubregions() {
            return true;
        }

        public int getAllowedSubregions() {
            return 10;
        }

        public int getMaxMembers() {
            return -1;
        }

        public List<Fixture> getOnlineParties() {
            return Collections.nCopies(profiles, this);
        }

        public Set<UUID> getMembers() {
            return Set.of(ME, OTHER);
        }

        public UUID getLeader() {
            return OTHER;
        }

        public boolean isOpen() {
            return false;
        }

        public boolean isFull() {
            return false;
        }

        public double getLevelUpCurrent() {
            return 3.25;
        }

        public double getLevelUpNecessary() {
            return 10;
        }

        public Fixture getPartner1() {
            return this;
        }

        public Fixture getPartner2() {
            return this;
        }

        public UUID getUUID() {
            return self;
        }

        public boolean isMarried() {
            return true;
        }

        public Collection<UUID> getPartners() {
            return List.of(OTHER);
        }

        public boolean isSharingBackpack() {
            return false;
        }

        public boolean isPrivateChatDefault() {
            return true;
        }

        public Collection<Fixture> getUltraPlayers() {
            return Collections.nCopies(profiles, this);
        }

        public Object getCurrentPet() {
            return new Object();
        }

        public Object getCurrentMount() {
            return null;
        }

        public Object getCurrentMorph() {
            return null;
        }

        public Object getCurrentHat() {
            return OTHER;
        }

        public Object getCurrentParticleEffect() {
            return null;
        }

        public Object getCurrentGadget() {
            return null;
        }

        public Object getCurrentEmote() {
            return null;
        }

        public boolean hasSuitOn() {
            return false;
        }

        public boolean hasGadgetsEnabled() {
            return true;
        }

        public boolean canBeHitByOtherGadgets() {
            return false;
        }

        public int getKeys() {
            return 7;
        }

        public boolean isTreasureNotifying() {
            return true;
        }

        public UUID getOwnerId() {
            return self;
        }

        public Inventory getInventory() {
            return storage;
        }

        public boolean isHidden() {
            return hidden;
        }

        public boolean isDisabled() {
            return false;
        }

        public String getId() {
            return "SLIME_INVENTION";
        }

        public Fixture getRecipeType() {
            return this;
        }

        public NamespacedKey getKey() {
            return NamespacedKey.minecraft("slime");
        }

        public Fixture getResearch() {
            return this;
        }

        public boolean isEnabled() {
            return loaded;
        }

        public int getCost() {
            return 12;
        }

        public boolean hasUnlocked(Fixture gate) {
            return false;
        }

        public boolean isEnchantable() {
            return true;
        }

        public boolean isDisenchantable() {
            return false;
        }

        public boolean isSealed() {
            return true;
        }

        public boolean isStatic() {
            return true;
        }

        public boolean canDistill() {
            return false;
        }

        public int getDistillTimeNextRun() {
            throw new AssertionError("Cannot distill a sealed drink");
        }

        public int getDrunkeness() {
            return 37;
        }
    }

    private final Player player = mock(Player.class);
    private final PluginManager manager = mock(PluginManager.class);
    private final Owner owner = mock(Owner.class);
    private final World world = mock(World.class);
    private final Fixture api = new Fixture();
    private final ItemStack held = mock(ItemStack.class);

    @BeforeEach
    void setup() {
        Fixture.current = api;
        var server = mock(Server.class);
        var block = mock(Block.class);
        var vehicle = mock(Entity.class);
        var inv = mock(PlayerInventory.class);
        when(player.getUniqueId()).thenReturn(ME);
        when(player.getServer()).thenReturn(server);
        when(server.getPluginManager()).thenReturn(manager);
        when(manager.getPlugin(anyString())).thenReturn(owner);
        when(owner.isEnabled()).thenReturn(true);
        when(player.hasPermission(anyString())).thenReturn(true);
        when(player.isOnline()).thenReturn(true);
        when(player.getLocation()).thenReturn(new Location(world, 5, 64, 8));
        when(world.getName()).thenReturn("test");
        when(world.getUID()).thenReturn(UUID.randomUUID());
        when(world.getMaxHeight()).thenReturn(320);
        when(player.getWorld()).thenReturn(world);
        when(player.getSentChunkKeys()).thenReturn(Set.of(BlockRaycaster.chunkKey(0, 0)));
        when(world.isChunkLoaded(0, 0)).thenReturn(true);
        when(world.getBlockAt(5, 63, 8)).thenReturn(block);
        when(block.getType()).thenReturn(Material.CHEST);
        when(player.getVehicle()).thenReturn(vehicle);
        when(vehicle.isValid()).thenReturn(true);
        when(player.canSee(vehicle)).thenReturn(true);
        when(owner.isProtected(vehicle)).thenReturn(true);
        when(owner.isProtected(block)).thenReturn(true);
        when(player.getInventory()).thenReturn(inv);
        when(inv.getItemInMainHand()).thenReturn(held);
        when(held.getType()).thenReturn(Material.STONE);
        when(held.getAmount()).thenReturn(1);
        when(held.clone()).thenReturn(held);
        when(owner.getRegionManager()).thenReturn(api);
        when(owner.getMarriages()).thenReturn(List.of(api));
        when(owner.getPlayerManager()).thenReturn(api);
        when(owner.isDisabled(player)).thenReturn(Kind.None);
        when(owner.isPlayerGameModeAllowed(player)).thenReturn(true);
        when(owner.getBackpackCachedOnly(player)).thenReturn(api);
        when(api.storage.getSize()).thenReturn(27);
        when(api.storage.getItem(4)).thenReturn(held);
    }

    static List<CommunityAdapters.Link> adapters() {
        return List.of(
                new CommunityAdapters.Claims(),
                new CommunityAdapters.Homes(),
                new CommunityAdapters.Towns(),
                new CommunityAdapters.Residence(),
                new CommunityAdapters.Defender(),
                new CommunityAdapters.Market(),
                new CommunityAdapters.Parties(),
                new CommunityAdapters.Marriage(),
                new CommunityAdapters.Cosmetics(),
                new CommunityAdapters.Packs(),
                new CommunityAdapters.Slimefun(),
                new CommunityAdapters.Brewery(),
                new CommunityAdapters.Bolt());
    }

    private ToolContext context(UUID u, AgentTurn.Kind kind) {
        return new ToolContext(player, new AgentTurn(u, kind), "zh_CN");
    }

    private List<AgentTool> install(CommunityAdapters.Link link) throws Exception {
        link.install(owner, name -> name.equals("org.popcraft.bolt.BoltAPI") ? Owner.class : Fixture.class);
        return link.tools(null);
    }

    ToolResult result(AgentTool tool) {
        return tool.call(context(ME, AgentTurn.Kind.CONVERSATION), new JsonObject())
                .join();
    }

    @ParameterizedTest
    @MethodSource("adapters")
    void everyQueryRevalidatesCallerOwnerAndPermissionWithoutDisclosingIds(CommunityAdapters.Link link)
            throws Exception {
        assertThrows(NoSuchMethodException.class, () -> link.install(owner, n -> Object.class));
        var tools = install(link);
        for (var tool : tools) {
            assertTrue(tool.available(player));
            assertFalse(tool.independentRead());
            var read = result(tool);
            assertEquals(ToolResult.State.READ, read.state(), tool.name());
            assertFalse(read.content().contains(ME.toString()));
            assertFalse(read.content().contains(OTHER.toString()));
            assertTrue(JsonParser.parseString(read.content()).isJsonObject());
            var bad = new JsonObject();
            bad.addProperty("other", "name");
            assertEquals(
                    ToolResult.State.ERROR,
                    tool.call(context(ME, AgentTurn.Kind.CONVERSATION), bad)
                            .join()
                            .state());
            assertEquals(
                    ToolResult.State.ERROR,
                    tool.call(context(OTHER, AgentTurn.Kind.CONVERSATION), new JsonObject())
                            .join()
                            .state());
            assertEquals(
                    ToolResult.State.ERROR,
                    tool.call(context(ME, AgentTurn.Kind.PROACTIVE), new JsonObject())
                            .join()
                            .state());
            when(player.hasPermission("pandagpt.community")).thenReturn(false);
            assertFalse(tool.available(player));
            assertEquals(ToolResult.State.ERROR, result(tool).state());
            when(player.hasPermission("pandagpt.community")).thenReturn(true);
        }
        when(manager.getPlugin(anyString())).thenReturn(null);
        for (var tool : tools) assertEquals(ToolResult.State.ERROR, result(tool).state());
    }

    private JsonObject read(AgentTool tool) {
        var result = result(tool);
        assertEquals(ToolResult.State.READ, result.state(), tool.name());
        return JsonParser.parseString(result.content()).getAsJsonObject();
    }

    @Test
    void townsAndClaimsDoNotTreatEveryClaimAsAPlot() throws Exception {
        var towns = install(new CommunityAdapters.Towns());
        assertFalse(read(towns.getFirst()).get("plot_manager").getAsBoolean());
        assertEquals("Camp Hills", read(towns.get(1)).get("role").getAsString());
        api.kind = Kind.FARM;
        assertFalse(read(towns.getFirst()).has("plot_manager"));
        var claims = install(new CommunityAdapters.Claims());
        assertTrue(read(claims.getFirst()).get("is_child").getAsBoolean());
        assertEquals(512, read(claims.getLast()).get("cached_claim_blocks").getAsInt());
        api.loaded = false;
        assertFalse(read(claims.getFirst()).get("world_claimable").getAsBoolean());
        assertEquals(ToolResult.State.ERROR, result(towns.getFirst()).state());
    }

    @Test
    void exactAreaPricingAndQuotaUnits() throws Exception {
        var home = read(install(new CommunityAdapters.Homes()).getFirst());
        assertEquals(8, home.get("total_limit").getAsInt());
        assertEquals(2, home.get("free_limit").getAsInt());
        var arm = install(new CommunityAdapters.Market());
        assertEquals(33.5, read(arm.getFirst()).get("price_per_period").getAsDouble());
        assertEquals(-1, read(arm.getLast()).get("member_limit").getAsInt());
        api.overlaps = 2;
        assertEquals(ToolResult.State.ERROR, result(arm.getFirst()).state());
        assertEquals(
                800,
                read(install(new CommunityAdapters.Residence()).get(1))
                        .get("configured_size")
                        .getAsLong());
    }

    @Test
    void cacheMissAndWrongProfileAreUnknown() throws Exception {
        var packs = install(new CommunityAdapters.Packs());
        assertEquals(26, read(packs.getLast()).get("empty").getAsInt());
        api.self = OTHER;
        assertEquals(ToolResult.State.ERROR, result(packs.getLast()).state());
        assertEquals(
                ToolResult.State.ERROR,
                result(install(new CommunityAdapters.Marriage()).getLast()).state());
        assertEquals(
                ToolResult.State.ERROR,
                result(install(new CommunityAdapters.Defender()).getLast()).state());
        assertEquals(
                ToolResult.State.ERROR,
                result(install(new CommunityAdapters.Cosmetics()).getFirst()).state());
        api.self = ME;
        when(owner.isDisabled(player)).thenReturn(Kind.Message);
        assertEquals(ToolResult.State.ERROR, result(packs.getLast()).state());
        when(player.hasPermission("backpack.use")).thenReturn(false);
        assertFalse(packs.getFirst().available(player));
    }

    @Test
    void partyThresholdAndCosmeticCacheBound() throws Exception {
        var parties = install(new CommunityAdapters.Parties());
        var cosmetics = install(new CommunityAdapters.Cosmetics());
        assertEquals(6.75, read(parties.getLast()).get("shortfall").getAsDouble());
        assertEquals(
                2,
                read(cosmetics.getFirst()).getAsJsonArray("equipped_categories").size());
        api.profiles = 513;
        assertEquals(ToolResult.State.ERROR, result(parties.getFirst()).state());
        assertEquals(ToolResult.State.ERROR, result(cosmetics.getLast()).state());
    }

    @Test
    void restrictedSlimefunAndBreweryItemsStayOpaque() throws Exception {
        var slime = install(new CommunityAdapters.Slimefun());
        assertFalse(read(slime.get(1)).get("unlocked").getAsBoolean());
        assertTrue(read(slime.getLast()).get("enchantable").getAsBoolean());
        api.hidden = true;
        for (var tool : slime) assertEquals(ToolResult.State.ERROR, result(tool).state());
        var brew = install(new CommunityAdapters.Brewery());
        assertFalse(read(brew.get(1)).get("can_distill").getAsBoolean());
        assertEquals(37, read(brew.getLast()).get("in_game_drunkenness").getAsInt());
        verify(held, atLeast(1)).clone();
    }

    @Test
    void boltRejectsUnsentBordersAndHiddenOrPlayerVehicles() throws Exception {
        var bolt = install(new CommunityAdapters.Bolt());
        assertTrue(read(bolt.getFirst()).get("effective_lock").getAsBoolean());
        when(player.getLocation()).thenReturn(new Location(world, 0, 64, 8));
        assertEquals(ToolResult.State.ERROR, result(bolt.getFirst()).state());
        verify(world, never()).getBlockAt(0, 63, 8);
        when(player.canSee(any(Entity.class))).thenReturn(false);
        assertEquals(ToolResult.State.ERROR, result(bolt.getLast()).state());
        when(player.getVehicle()).thenReturn(player);
        assertFalse(read(bolt.getLast()).get("non_player_vehicle").getAsBoolean());
    }
}
