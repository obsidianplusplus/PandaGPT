package cn.panda.pandagpt.integration;

import static cn.panda.pandagpt.integration.VerifiedPublicApi.getter;
import static cn.panda.pandagpt.integration.VerifiedPublicApi.method;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.*;
import cn.panda.pandagpt.vision.BlockRaycaster;
import com.google.gson.Gson;
import java.lang.reflect.Method;
import java.util.*;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

/** Explicit, signature-checked public APIs. Queries never take an arbitrary location, player, or method name. */
public final class CommunityAdapters {
    private static final Gson JSON = new Gson();

    private CommunityAdapters() {}

    @FunctionalInterface
    interface Types {
        Class<?> type(String name) throws ClassNotFoundException;
    }

    @FunctionalInterface
    interface Read {
        Object snapshot(Player player) throws ReflectiveOperationException;
    }

    record Query(String name, String meaning, String permission) {
        Query(String name, String meaning) {
            this(name, meaning, "");
        }
    }

    abstract static class Link implements Integration {
        private final String id;
        private final String name;
        private final List<Query> queries;
        private Plugin owner;
        private List<Read> reads = List.of();

        Link(String id, String name, Query... queries) {
            this.id = id;
            this.name = name;
            this.queries = List.of(queries);
        }

        public final String id() {
            return id;
        }

        abstract List<Read> resolve(Types types, Plugin owner) throws ReflectiveOperationException;

        public final void validate(Plugin owner) throws ReflectiveOperationException {
            if (owner == null) throw new ClassNotFoundException(name);
            install(owner, n -> Class.forName(n, false, owner.getClass().getClassLoader()));
        }

        final void install(Plugin plugin, Types types) throws ReflectiveOperationException {
            owner = null;
            reads = List.copyOf(resolve(types, plugin));
            if (reads.size() != queries.size()) throw new NoSuchMethodException(name);
            owner = plugin;
        }

        private boolean available(Player p, Query query) {
            return owner != null
                    && owner.isEnabled()
                    && p.isOnline()
                    && p.hasPermission("pandagpt.use")
                    && p.hasPermission("pandagpt.community")
                    && (query.permission().isEmpty() || p.hasPermission(query.permission()))
                    && p.getServer().getPluginManager().getPlugin(name) == owner;
        }

        public final List<AgentTool> tools(ChatGPTIntegration plugin) {
            var tools = new ArrayList<AgentTool>();
            for (int i = 0; i < queries.size(); i++) {
                int index = i;
                var query = queries.get(i);
                var schema = Schema.object();
                schema.addProperty("additionalProperties", false);
                // Personal profile and social data are conversation-only. Do not mark as independent reads.
                tools.add(AgentTool.of(
                        query.name(), query.meaning(), schema, p -> available(p, query), null, (ctx, args) -> {
                            try {
                                var p = ctx.player();
                                if (args == null
                                        || !args.isEmpty()
                                        || ctx.turn() == null
                                        || ctx.turn().kind() != AgentTurn.Kind.CONVERSATION
                                        || !p.getUniqueId().equals(ctx.turn().player())
                                        || !available(p, query))
                                    return ToolResult.error(
                                            "Only the current player can request this read without arguments.");
                                var report = reads.get(index).snapshot(p);
                                return report == null ? unavailable() : ToolResult.ok(JSON.toJson(report));
                            } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
                                return unavailable();
                            }
                        }));
            }
            return List.copyOf(tools);
        }

        private ToolResult unavailable() {
            return ToolResult.error(
                    name + " did not provide a usable snapshot. Do not infer zero, absence, or permission.");
        }
    }

    private static String safe(Object raw) {
        String value = (String) Objects.requireNonNull(raw);
        return value.substring(0, Math.min(80, value.length())).replaceAll("[\\p{Cc}\\p{Cf}§]", " ");
    }

    private static Method flag(Class<?> type, String name) throws NoSuchMethodException {
        return method(type, name, boolean.class, false);
    }

    private static Method count(Class<?> type, String name) throws NoSuchMethodException {
        return method(type, name, int.class, false);
    }

    private static Method instance(Class<?> api) throws NoSuchMethodException {
        return method(api, "getInstance", api, true);
    }

    private static Object valueOf(Object optional) {
        return ((Optional<?>) optional).orElse(null);
    }

    private static ItemStack held(Player p) {
        var stack = p.getInventory().getItemInMainHand();
        if (stack == null || stack.getAmount() <= 0 || (stack.getType() == org.bukkit.Material.AIR))
            throw new IllegalArgumentException();
        return stack.clone();
    }

    private static Object finite(double x) {
        if (!Double.isFinite(x)) throw new IllegalArgumentException();
        return x;
    }

    public static final class Claims extends Link {
        public Claims() {
            super(
                    "huskclaims",
                    "HuskClaims",
                    new Query(
                            "huskclaims_here",
                            "Inspect the exact HuskClaims claim at the caller's position. Return only own ownership, child/admin status and whether the world supports claims.",
                            "huskclaims.command.claimslist"),
                    new Query(
                            "huskclaims_blocks",
                            "Read my cached HuskClaims claim block balance. Excludes region estimates and administrative actions.",
                            "huskclaims.command.claimblocks"));
        }

        List<Read> resolve(Types t, Plugin plugin) throws ReflectiveOperationException {
            var api = t.type("net.william278.huskclaims.api.BukkitHuskClaimsAPI");
            var get = instance(api);
            var adapt = getter(api, "getOnlineUser", Player.class);
            var supported = method(api, "isWorldClaimable", boolean.class, false, String.class);
            var find = method(api, "getExactClaimAt", Optional.class, false, adapt.getReturnType());
            var blocks = method(api, "getClaimBlocks", long.class, false, adapt.getReturnType());
            var claim = t.type("net.william278.huskclaims.claim.Claim");
            var owner = method(claim, "getOwner", Optional.class, false);
            var child = flag(claim, "isChildClaim");
            var admin = flag(claim, "isAdminClaim");
            return List.of(
                    p -> {
                        var service = get.invoke(null);
                        if (!(boolean) supported.invoke(service, p.getWorld().getName()))
                            return Map.of("world_claimable", false);
                        var here = valueOf(find.invoke(service, adapt.invoke(service, p)));
                        return here == null
                                ? Map.of("world_claimable", true, "claimed", false)
                                : Map.of(
                                        "world_claimable",
                                        true,
                                        "claimed",
                                        true,
                                        "is_child",
                                        child.invoke(here),
                                        "admin_claim",
                                        admin.invoke(here),
                                        "owned_by_me",
                                        p.getUniqueId().equals(valueOf(owner.invoke(here))));
                    },
                    p -> {
                        var service = get.invoke(null);
                        return Map.of("cached_claim_blocks", blocks.invoke(service, adapt.invoke(service, p)));
                    });
        }
    }

    public static final class Homes extends Link {
        public Homes() {
            super(
                    "huskhomes",
                    "HuskHomes",
                    new Query(
                            "huskhomes_limits",
                            "Read my HuskHomes total, free and public home limits. All are ceilings, not remaining slots.",
                            "huskhomes.command.sethome"),
                    new Query(
                            "huskhomes_warmup",
                            "Is the calling player currently warming up for a HuskHomes teleport? No destination or countdown.",
                            "huskhomes.command.home"));
        }

        List<Read> resolve(Types t, Plugin plugin) throws ReflectiveOperationException {
            var api = t.type("net.william278.huskhomes.api.HuskHomesAPI");
            var get = instance(api);
            var adapt = getter(api, "adaptUser", Player.class);
            var online = adapt.getReturnType();
            var max = method(api, "getMaxHomeSlots", int.class, false, online);
            var free = method(api, "getFreeHomeSlots", int.class, false, online);
            var published = method(api, "getMaxPublicHomeSlots", int.class, false, online);
            var warming =
                    method(api, "isUserWarmingUp", boolean.class, false, t.type("net.william278.huskhomes.user.User"));
            return List.of(
                    p -> {
                        var service = get.invoke(null);
                        var user = adapt.invoke(service, p);
                        return Map.of(
                                "total_limit",
                                max.invoke(service, user),
                                "free_limit",
                                free.invoke(service, user),
                                "public_limit",
                                published.invoke(service, user));
                    },
                    p -> {
                        var service = get.invoke(null);
                        return Map.of("warming_up", warming.invoke(service, adapt.invoke(service, p)));
                    });
        }
    }

    public static final class Towns extends Link {
        public Towns() {
            super(
                    "husktowns",
                    "HuskTowns",
                    new Query(
                            "husktowns_plot",
                            "Check the current HuskTowns claim, town name and plot roles of the requester. Roles alone never prove build access.",
                            "husktowns.command.town"),
                    new Query(
                            "husktowns_membership",
                            "Get my own HuskTowns role, town level and claim count, regardless of location.",
                            "husktowns.command.town"),
                    new Query(
                            "husktowns_modes",
                            "Read my HuskTowns auto-claim, town chat and town message preferences. Defaults may be returned.",
                            "husktowns.command.town"));
        }

        List<Read> resolve(Types t, Plugin plugin) throws ReflectiveOperationException {
            String base = "net.william278.husktowns.";
            var api = t.type(base + "api.BukkitHuskTownsAPI");
            var get = instance(api);
            var ready = flag(api, "isLoaded");
            var find = method(api, "getClaimAt", Optional.class, false, Location.class);
            var tc = t.type(base + "claim.TownClaim");
            var town = getter(tc, "town");
            var claim = getter(tc, "claim");
            var kind = method(claim.getReturnType(), "getType", Enum.class, false);
            var member = method(claim.getReturnType(), "isPlotMember", boolean.class, false, UUID.class);
            var manager = method(claim.getReturnType(), "isPlotManager", boolean.class, false, UUID.class);
            var profile = method(api, "getUserTown", Optional.class, false, Player.class);
            var me = t.type(base + "town.Member");
            var home = method(me, "town", town.getReturnType(), false);
            var role = getter(me, "role");
            var roleName = method(role.getReturnType(), "getName", String.class, false);
            var title = method(town.getReturnType(), "getName", String.class, false);
            var level = count(town.getReturnType(), "getLevel");
            var size = count(town.getReturnType(), "getClaimCount");
            var prefs = getter(api, "getUserPreferences", Player.class);
            var auto = flag(prefs.getReturnType(), "isAutoClaimingLand");
            var chat = flag(prefs.getReturnType(), "isTownChatTalking");
            var messages = flag(prefs.getReturnType(), "isTownMessages");
            return List.of(
                    p -> {
                        var service = get.invoke(null);
                        if (!(boolean) ready.invoke(service)) return null;
                        var current = valueOf(find.invoke(service, p.getLocation()));
                        if (current == null) return Map.of("claimed", false);
                        var plot = claim.invoke(current);
                        String type = ((Enum<?>) kind.invoke(plot)).name();
                        String name = safe(title.invoke(town.invoke(current)));
                        if (!"PLOT".equals(type)) return Map.of("type", type, "town", name);
                        return Map.of(
                                "type",
                                type,
                                "town",
                                name,
                                "plot_member",
                                member.invoke(plot, p.getUniqueId()),
                                "plot_manager",
                                manager.invoke(plot, p.getUniqueId()));
                    },
                    p -> {
                        var service = get.invoke(null);
                        if (!(boolean) ready.invoke(service)) return null;
                        var membership = valueOf(profile.invoke(service, p));
                        if (membership == null) return Map.of("in_town", false);
                        var own = home.invoke(membership);
                        return Map.of(
                                "my_town",
                                safe(title.invoke(own)),
                                "role",
                                safe(roleName.invoke(role.invoke(membership))),
                                "level",
                                level.invoke(own),
                                "claim_count",
                                size.invoke(own));
                    },
                    p -> {
                        var service = get.invoke(null);
                        if (!(boolean) ready.invoke(service)) return null;
                        var settings = prefs.invoke(service, p);
                        return Map.of(
                                "auto_claim",
                                auto.invoke(settings),
                                "talk_in_town_chat",
                                chat.invoke(settings),
                                "town_messages",
                                messages.invoke(settings));
                    });
        }
    }

    public static final class Residence extends Link {
        public Residence() {
            super(
                    "residence",
                    "Residence",
                    new Query(
                            "residence_here",
                            "Read Residence name, subzone and own ownership here. No third-party owner names.",
                            "residence.command.info"),
                    new Query(
                            "residence_size",
                            "Count the Residence areas at the current residence and its plugin-defined total size. Vertical billing depends on configuration.",
                            "residence.command.info"),
                    new Query(
                            "residence_market",
                            "Read current Residence rent, rented and sale flags. Does not quote a price or perform a transaction.",
                            "residence.command.info"));
        }

        List<Read> resolve(Types t, Plugin plugin) throws ReflectiveOperationException {
            var type = t.type("com.bekvon.bukkit.residence.protection.ClaimedResidence");
            var here = method(type, "getByLoc", type, true, Location.class);
            var name = method(type, "getName", String.class, false);
            var sub = flag(type, "isSubzone");
            var owner = method(type, "isOwner", boolean.class, false, UUID.class);
            var areas = count(type, "getAreaCount");
            var total = method(type, "getTotalSize", long.class, false);
            var rent = flag(type, "isForRent");
            var rented = flag(type, "isRented");
            var sale = flag(type, "isForSell");
            return List.of(
                    p -> {
                        var r = here.invoke(null, p.getLocation());
                        return r == null
                                ? Map.of("on_residence", false)
                                : Map.of(
                                        "residence",
                                        safe(name.invoke(r)),
                                        "subzone",
                                        sub.invoke(r),
                                        "owned_by_me",
                                        owner.invoke(r, p.getUniqueId()));
                    },
                    p -> {
                        var r = here.invoke(null, p.getLocation());
                        if (r == null) return Map.of("on_residence", false);
                        int n = (int) areas.invoke(r);
                        return n > 256
                                ? Map.of("areas", n, "size_omitted", true)
                                : Map.of("areas", n, "configured_size", total.invoke(r));
                    },
                    p -> {
                        var r = here.invoke(null, p.getLocation());
                        return r == null
                                ? Map.of("on_residence", false)
                                : Map.of(
                                        "for_rent",
                                        rent.invoke(r),
                                        "rented",
                                        rented.invoke(r),
                                        "for_sale",
                                        sale.invoke(r));
                    });
        }
    }

    public static final class Defender extends Link {
        public Defender() {
            super(
                    "griefdefender",
                    "GriefDefender",
                    new Query(
                            "griefdefender_here",
                            "Read GriefDefender wilderness, subdivision, town, admin and self-ownership flags at the caller's position, not a build permission."),
                    new Query(
                            "griefdefender_budget",
                            "Read the caller's remaining GriefDefender claim blocks, bonus, accrual and hourly rate in this world."));
        }

        List<Read> resolve(Types t, Plugin plugin) throws ReflectiveOperationException {
            String base = "com.griefdefender.api.";
            var api = t.type(base + "GriefDefender");
            var core = t.type(base + "Core");
            var get = method(api, "getCore", core, true);
            var enabled = method(core, "isEnabled", boolean.class, false, UUID.class);
            var claim = getter(core, "getClaimAt", UUID.class, int.class, int.class, int.class);
            var region = claim.getReturnType();
            var wilderness = flag(region, "isWilderness");
            var admin = flag(region, "isAdminClaim");
            var town = flag(region, "isTown");
            var sub = flag(region, "isSubdivision");
            var owner = method(region, "getOwnerUniqueId", UUID.class, false);
            var data = getter(core, "getPlayerData", UUID.class, UUID.class);
            var profile = data.getReturnType();
            var id = method(profile, "getUniqueId", UUID.class, false);
            var left = count(profile, "getRemainingClaimBlocks");
            var rate = count(profile, "getBlocksAccruedPerHour");
            var bonus = count(profile, "getBonusClaimBlocks");
            var earned = count(profile, "getAccruedClaimBlocks");
            return List.of(
                    p -> {
                        var service = get.invoke(null);
                        var world = p.getWorld().getUID();
                        if (!(boolean) enabled.invoke(service, world)) return Map.of("world_enabled", false);
                        var l = p.getLocation();
                        var c = claim.invoke(service, world, l.getBlockX(), l.getBlockY(), l.getBlockZ());
                        if (c == null) return null;
                        if ((boolean) wilderness.invoke(c)) return Map.of("wilderness", true);
                        return Map.of(
                                "wilderness",
                                false,
                                "admin",
                                admin.invoke(c),
                                "subdivision",
                                sub.invoke(c),
                                "town",
                                town.invoke(c),
                                "owned_by_me",
                                p.getUniqueId().equals(owner.invoke(c)));
                    },
                    p -> {
                        var service = get.invoke(null);
                        var world = p.getWorld().getUID();
                        if (!(boolean) enabled.invoke(service, world)) return Map.of("world_enabled", false);
                        var me = data.invoke(service, world, p.getUniqueId());
                        if (me == null || !p.getUniqueId().equals(id.invoke(me))) return null;
                        return Map.of(
                                "remaining",
                                left.invoke(me),
                                "accrued",
                                earned.invoke(me),
                                "bonus",
                                bonus.invoke(me),
                                "per_hour",
                                rate.invoke(me));
                    });
        }
    }

    public static final class Market extends Link {
        public Market() {
            super(
                    "advancedregionmarket",
                    "AdvancedRegionMarket",
                    new Query(
                            "arm_offer",
                            "Inspect the AdvancedRegionMarket region here, its sale type, sold flag and configured price per period. No purchase or renewal.",
                            "arm.member.info"),
                    new Query(
                            "arm_limits",
                            "Read AdvancedRegionMarket member and subdivision limits for this location, not remaining capacity.",
                            "arm.member.info"));
        }

        List<Read> resolve(Types t, Plugin plugin) throws ReflectiveOperationException {
            var manager = getter(plugin.getClass(), "getRegionManager");
            var regions = method(manager.getReturnType(), "getRegionsByLocation", List.class, false, Location.class);
            var r = t.type("net.alex9849.arm.regions.Region");
            var sold = flag(r, "isSold");
            var price = method(r, "getPricePerPeriod", double.class, false);
            var type = method(r, "getSellType", Enum.class, false);
            var allowed = flag(r, "isAllowSubregions");
            var sub = count(r, "getAllowedSubregions");
            var members = count(r, "getMaxMembers");
            Read here = p -> {
                var matches = (List<?>) regions.invoke(manager.invoke(plugin), p.getLocation());
                // A subregion can overlap its parent. Never quote an arbitrary one.
                return matches.size() == 1 ? matches.getFirst() : null;
            };
            return List.of(
                    p -> {
                        var current = here.snapshot(p);
                        return current == null
                                ? null
                                : Map.of(
                                        "sold",
                                        sold.invoke(current),
                                        "type",
                                        ((Enum<?>) type.invoke(current)).name(),
                                        "price_per_period",
                                        finite((double) price.invoke(current)));
                    },
                    p -> {
                        var current = here.snapshot(p);
                        return current == null
                                ? null
                                : Map.of(
                                        "member_limit",
                                        members.invoke(current),
                                        "subregions_allowed",
                                        allowed.invoke(current),
                                        "subregion_limit",
                                        sub.invoke(current));
                    });
        }
    }

    public static final class Parties extends Link {
        public Parties() {
            super(
                    "parties",
                    "Parties",
                    new Query(
                            "parties_roster",
                            "Read own cached Parties team size, leader status and open flag. A team may still have invite or join requirements.",
                            "parties.user.info"),
                    new Query(
                            "parties_level",
                            "Read own cached Parties team level and calculate missing XP if a next-level threshold exists.",
                            "parties.user.info"));
        }

        List<Read> resolve(Types t, Plugin plugin) throws ReflectiveOperationException {
            String base = "com.alessiodp.parties.api.";
            var get = method(t.type(base + "Parties"), "getApi", t.type(base + "interfaces.PartiesAPI"), true);
            var online = method(get.getReturnType(), "getOnlineParties", List.class, false);
            var party = t.type(base + "interfaces.Party");
            var members = method(party, "getMembers", Set.class, false);
            var lead = method(party, "getLeader", UUID.class, false);
            var open = flag(party, "isOpen");
            var full = flag(party, "isFull");
            var level = count(party, "getLevel");
            var earned = method(party, "getLevelUpCurrent", double.class, false);
            var threshold = method(party, "getLevelUpNecessary", double.class, false);
            // Avoid getPartyPlayer on cache miss (may use a database or initialize a profile).
            Read resolve = p -> {
                var active = (List<?>) online.invoke(get.invoke(null));
                if (active.size() > 512) return null;
                for (var group : active) if (((Set<?>) members.invoke(group)).contains(p.getUniqueId())) return group;
                return null;
            };
            return List.of(
                    p -> {
                        var group = resolve.snapshot(p);
                        return group == null
                                ? null
                                : Map.of(
                                        "team_size",
                                        ((Set<?>) members.invoke(group)).size(),
                                        "leader_is_me",
                                        p.getUniqueId().equals(lead.invoke(group)),
                                        "open",
                                        open.invoke(group),
                                        "full",
                                        full.invoke(group));
                    },
                    p -> {
                        var group = resolve.snapshot(p);
                        if (group == null) return null;
                        double xp = (double) earned.invoke(group), target = (double) threshold.invoke(group);
                        if (target <= 0)
                            return Map.of("reported_level", level.invoke(group), "next_level_available", false);
                        return Map.of(
                                "level",
                                level.invoke(group),
                                "level_xp",
                                finite(xp),
                                "next_threshold",
                                finite(target),
                                "shortfall",
                                finite(Math.max(0, target - xp)));
                    });
        }
    }

    public static final class Marriage extends Link {
        public Marriage() {
            super(
                    "marriagemaster",
                    "MarriageMaster",
                    new Query(
                            "marriage_status",
                            "Check for a loaded in-game MarriageMaster record and number of partners. Missing cached data is inconclusive.",
                            "marry.info"),
                    new Query(
                            "marriage_privacy",
                            "Read my own MarriageMaster backpack sharing and default private chat flags. No messages or contents.",
                            "marry.info"));
        }

        List<Read> resolve(Types t, Plugin plugin) throws ReflectiveOperationException {
            var type = t.type("at.pcgamingfreaks.MarriageMaster.Bukkit.API.MarriagePlayer");
            var lookup = method(plugin.getClass(), "getMarriages", Collection.class, false);
            var marriage = t.type("at.pcgamingfreaks.MarriageMaster.Bukkit.API.Marriage");
            var first = getter(marriage, "getPartner1");
            var second = getter(marriage, "getPartner2");
            var id = method(type, "getUUID", UUID.class, false);
            var married = flag(type, "isMarried");
            var partners = method(type, "getPartners", Collection.class, false);
            var share = flag(type, "isSharingBackpack");
            var chat = flag(type, "isPrivateChatDefault");
            Read own = p -> {
                // getPlayerData can initialize and persist an uncached profile. Only inspect the loaded view.
                var cache = (Collection<?>) lookup.invoke(plugin);
                if (cache.size() > 512) throw new IllegalStateException();
                for (var pair : cache) {
                    var a = first.invoke(pair);
                    if (p.getUniqueId().equals(id.invoke(a))) return a;
                    var b = second.invoke(pair);
                    if (p.getUniqueId().equals(id.invoke(b))) return b;
                }
                return null;
            };
            return List.of(
                    p -> {
                        var me = own.snapshot(p);
                        return me == null
                                ? Map.of("loaded_marriage_found", false)
                                : Map.of(
                                        "in_game_married",
                                        married.invoke(me),
                                        "partner_count",
                                        ((Collection<?>) partners.invoke(me)).size());
                    },
                    p -> {
                        var me = own.snapshot(p);
                        return me == null
                                ? null
                                : Map.of("sharing_backpack", share.invoke(me), "private_chat_default", chat.invoke(me));
                    });
        }
    }

    public static final class Cosmetics extends Link {
        public Cosmetics() {
            super(
                    "ultracosmetics",
                    "UltraCosmetics",
                    new Query(
                            "cosmetics_slots",
                            "Get equipped UltraCosmetics categories for this player. No pet names, third-party or ownership lists."),
                    new Query(
                            "cosmetics_gadgets",
                            "Inspect own gadget enablement and ability to be hit by other gadgets in UltraCosmetics."),
                    new Query(
                            "cosmetics_treasure",
                            "Read my UltraCosmetics treasure key balance and notification setting."));
        }

        List<Read> resolve(Types t, Plugin plugin) throws ReflectiveOperationException {
            var manager = getter(plugin.getClass(), "getPlayerManager");
            var cached = method(manager.getReturnType(), "getUltraPlayers", Collection.class, false);
            var type = t.type("be.isach.ultracosmetics.player.UltraPlayer");
            var id = method(type, "getUUID", UUID.class, false);
            String[] labels = {"Pet", "Mount", "Morph", "Hat", "ParticleEffect", "Gadget", "Emote"};
            Map<String, Method> slots = new LinkedHashMap<>();
            for (String label : labels) slots.put(label, getter(type, "getCurrent" + label));
            var suit = flag(type, "hasSuitOn");
            var gadgets = flag(type, "hasGadgetsEnabled");
            var hit = flag(type, "canBeHitByOtherGadgets");
            var keys = count(type, "getKeys");
            var notify = flag(type, "isTreasureNotifying");
            Read own = p -> {
                var profiles = (Collection<?>) cached.invoke(manager.invoke(plugin));
                if (profiles.size() > 512) return null;
                for (var profile : profiles) if (p.getUniqueId().equals(id.invoke(profile))) return profile;
                return null;
            };
            return List.of(
                    p -> {
                        var self = own.snapshot(p);
                        if (self == null) return null;
                        List<String> active = new ArrayList<>();
                        for (var slot : slots.entrySet())
                            if (slot.getValue().invoke(self) != null) active.add(slot.getKey());
                        return Map.of("equipped_categories", active, "suit_equipped", suit.invoke(self));
                    },
                    p -> {
                        var self = own.snapshot(p);
                        return self == null
                                ? null
                                : Map.of(
                                        "gadgets_enabled",
                                        gadgets.invoke(self),
                                        "can_be_hit_by_gadgets",
                                        hit.invoke(self));
                    },
                    p -> {
                        var self = own.snapshot(p);
                        return self == null
                                ? null
                                : Map.of("keys", keys.invoke(self), "treasure_notifications", notify.invoke(self));
                    });
        }
    }

    public static final class Packs extends Link {
        public Packs() {
            super(
                    "minepacks",
                    "Minepacks",
                    new Query(
                            "minepacks_access",
                            "Check Minepacks world blacklist mode and game mode restrictions for the requester.",
                            "backpack.use"),
                    new Query(
                            "minepacks_space",
                            "Count occupied and empty slots in the requester's own cached Minepacks backpack. No names, contents, creation, opening or disk loading.",
                            "backpack.use"));
        }

        List<Read> resolve(Types t, Plugin plugin) throws ReflectiveOperationException {
            var owner = plugin.getClass();
            var mode = method(owner, "isDisabled", Enum.class, false, Player.class);
            var game = method(owner, "isPlayerGameModeAllowed", boolean.class, false, Player.class);
            var pack = t.type("at.pcgamingfreaks.Minepacks.Bukkit.API.Backpack");
            var cached = method(owner, "getBackpackCachedOnly", pack, false, OfflinePlayer.class);
            var id = method(pack, "getOwnerId", UUID.class, false);
            var inventory = method(pack, "getInventory", Inventory.class, false);
            return List.of(
                    p -> Map.of(
                            "world_restriction",
                            ((Enum<?>) mode.invoke(plugin, p)).name(),
                            "game_mode_allowed",
                            game.invoke(plugin, p)),
                    p -> {
                        if (!"None".equals(((Enum<?>) mode.invoke(plugin, p)).name())
                                || !(boolean) game.invoke(plugin, p)) return null;
                        var current = cached.invoke(plugin, p);
                        if (current == null || !p.getUniqueId().equals(id.invoke(current))) return null;
                        var storage = (Inventory) inventory.invoke(current);
                        int total = storage.getSize(), used = 0;
                        if (total <= 0 || total > 54) return null;
                        for (int i = 0; i < total; i++) {
                            var stack = storage.getItem(i);
                            if (stack != null && stack.getAmount() > 0 && !(stack.getType() == org.bukkit.Material.AIR))
                                used++;
                        }
                        return Map.of("slots", total, "occupied", used, "empty", total - used);
                    });
        }
    }

    public static final class Slimefun extends Link {
        public Slimefun() {
            super(
                    "slimefun",
                    "Slimefun",
                    new Query(
                            "slimefun_identity",
                            "Identify a visible enabled Slimefun item in main hand and report recipe type key, never a hidden recipe."),
                    new Query(
                            "slimefun_research",
                            "Check the research gate for my held Slimefun item in my cached profile. Research alone does not grant access."),
                    new Query(
                            "slimefun_enchanting",
                            "Check Slimefun's enchanting and disenchanting flags on the held item. Individual enchantments still have separate rules."));
        }

        List<Read> resolve(Types t, Plugin plugin) throws ReflectiveOperationException {
            String base = "io.github.thebusybiscuit.slimefun4.api.";
            var type = t.type(base + "items.SlimefunItem");
            var find = method(type, "getByItem", type, true, ItemStack.class);
            var hidden = flag(type, "isHidden");
            var disabled = flag(type, "isDisabled");
            var id = method(type, "getId", String.class, false);
            var recipe = getter(type, "getRecipeType");
            var key = method(recipe.getReturnType(), "getKey", org.bukkit.NamespacedKey.class, false);
            var research = getter(type, "getResearch");
            var enabled = flag(research.getReturnType(), "isEnabled");
            var cost = count(research.getReturnType(), "getCost");
            var ptype = t.type(base + "player.PlayerProfile");
            var profile = method(ptype, "find", Optional.class, true, OfflinePlayer.class);
            var unlocked = method(ptype, "hasUnlocked", boolean.class, false, research.getReturnType());
            var enchant = flag(type, "isEnchantable");
            var remove = flag(type, "isDisenchantable");
            Read identify = p -> {
                var item = find.invoke(null, held(p));
                return item == null || (boolean) hidden.invoke(item) || (boolean) disabled.invoke(item) ? null : item;
            };
            return List.of(
                    p -> {
                        var item = identify.snapshot(p);
                        if (item == null) return null;
                        return Map.of(
                                "slimefun_id",
                                safe(id.invoke(item)),
                                "recipe_type",
                                safe(key.invoke(recipe.invoke(item)).toString()));
                    },
                    p -> {
                        var item = identify.snapshot(p);
                        if (item == null) return null;
                        var gate = research.invoke(item);
                        if (gate == null || !(boolean) enabled.invoke(gate))
                            return Map.of("active_research_gate", false);
                        var me = valueOf(profile.invoke(null, p));
                        return me == null
                                ? null
                                : Map.of(
                                        "active_research_gate",
                                        true,
                                        "unlocked",
                                        unlocked.invoke(me, gate),
                                        "configured_cost",
                                        cost.invoke(gate));
                    },
                    p -> {
                        var item = identify.snapshot(p);
                        return item == null
                                ? null
                                : Map.of("enchantable", enchant.invoke(item), "disenchantable", remove.invoke(item));
                    });
        }
    }

    public static final class Brewery extends Link {
        public Brewery() {
            super(
                    "breweryx",
                    "BreweryX",
                    new Query(
                            "breweryx_seal",
                            "Identify BreweryX brews in main hand and check sealing and immutability. Never reveal recipe data.",
                            "brewery.cmd.info"),
                    new Query(
                            "breweryx_distill",
                            "Read whether the held BreweryX brew can be distilled and its configured next distillation duration.",
                            "brewery.cmd.info"),
                    new Query(
                            "breweryx_effect",
                            "Read only my Minecraft character's BreweryX drunkenness value from an active game record.",
                            "brewery.cmd.info"));
        }

        List<Read> resolve(Types t, Plugin plugin) throws ReflectiveOperationException {
            var api = t.type("com.dre.brewery.api.BreweryApi");
            var brew = t.type("com.dre.brewery.Brew");
            var drink = method(api, "getBrew", brew, true, ItemStack.class);
            var sealed = flag(brew, "isSealed");
            var immutable = flag(brew, "isStatic");
            var distill = flag(brew, "canDistill");
            var time = count(brew, "getDistillTimeNextRun");
            var profile = t.type("com.dre.brewery.BPlayer");
            var get = method(api, "getBPlayer", profile, true, Player.class);
            var amount = count(profile, "getDrunkeness");
            return List.of(
                    p -> {
                        var bottle = drink.invoke(null, held(p));
                        return bottle == null
                                ? Map.of("brew_recognized", false)
                                : Map.of(
                                        "brew_recognized",
                                        true,
                                        "sealed",
                                        sealed.invoke(bottle),
                                        "immutable",
                                        immutable.invoke(bottle));
                    },
                    p -> {
                        var bottle = drink.invoke(null, held(p));
                        if (bottle == null) return Map.of("brew_recognized", false);
                        if (!(boolean) distill.invoke(bottle)) return Map.of("can_distill", false);
                        return Map.of("can_distill", true, "configured_next_run_time", time.invoke(bottle));
                    },
                    p -> {
                        var state = get.invoke(null, p);
                        return state == null
                                ? Map.of("active_game_record", false)
                                : Map.of("in_game_drunkenness", amount.invoke(state));
                    });
        }
    }

    public static final class Bolt extends Link {
        public Bolt() {
            super(
                    "bolt",
                    "Bolt",
                    new Query(
                            "bolt_floor",
                            "Check Bolt support, direct lock and effective protection for the block immediately under the player's feet.",
                            "bolt.command.info"),
                    new Query(
                            "bolt_mount",
                            "Check Bolt protection on my current non-player vehicle. Omit identities and lock lists.",
                            "bolt.command.info"));
        }

        List<Read> resolve(Types t, Plugin plugin) throws ReflectiveOperationException {
            var api = t.type("org.popcraft.bolt.BoltAPI");
            if (!api.isInstance(plugin)) throw new NoSuchMethodException("BoltAPI");
            var can = method(api, "isProtectable", boolean.class, false, Block.class);
            var exact = method(api, "isProtectedExact", boolean.class, false, Block.class);
            var locked = method(api, "isProtected", boolean.class, false, Block.class);
            var vehicle = method(api, "isProtectable", boolean.class, false, Entity.class);
            var protectedVehicle = method(api, "isProtected", boolean.class, false, Entity.class);
            return List.of(
                    p -> {
                        var l = p.getLocation();
                        var w = p.getWorld();
                        int x = l.getBlockX(), y = (int) Math.floor(l.getY() - 0.01), z = l.getBlockZ();
                        if (y < w.getMinHeight() || y >= w.getMaxHeight()) return null;
                        // Bolt may match a paired door, double chest or other adjacent protection.
                        for (int cx = (x - 1) >> 4; cx <= (x + 1) >> 4; cx++)
                            for (int cz = (z - 1) >> 4; cz <= (z + 1) >> 4; cz++)
                                if (!p.getSentChunkKeys().contains(BlockRaycaster.chunkKey(cx, cz))
                                        || !w.isChunkLoaded(cx, cz)) return null;
                        var block = w.getBlockAt(x, y, z);
                        return Map.of(
                                "block",
                                block.getType().name(),
                                "protectable",
                                can.invoke(plugin, block),
                                "direct_lock",
                                exact.invoke(plugin, block),
                                "effective_lock",
                                locked.invoke(plugin, block));
                    },
                    p -> {
                        var current = p.getVehicle();
                        if (current == null || current instanceof Player) return Map.of("non_player_vehicle", false);
                        if (!current.isValid() || !p.canSee(current)) return null;
                        return Map.of(
                                "protectable",
                                vehicle.invoke(plugin, current),
                                "protected",
                                protectedVehicle.invoke(plugin, current));
                    });
        }
    }
}
