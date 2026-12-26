package cn.panda.pandagpt.integration;

import com.sk89q.worldedit.IncompleteRegionException;
import com.sk89q.worldedit.LocalSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.bukkit.WorldEditPlugin;
import com.sk89q.worldedit.regions.CuboidRegion;
import com.sk89q.worldedit.regions.Region;
import com.sk89q.worldedit.session.SessionManager;
import com.sk89q.worldedit.session.SessionOwner;
import java.util.Map;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** Only read the current session. No disk session creation, clipboard load, edit session or block iteration. */
public final class WorldEditAdapter extends AtlasAdapters.Link {
    public WorldEditAdapter() {
        super(
                "worldedit",
                "WorldEdit",
                new AtlasAdapters.Query(
                        "worldedit_selection",
                        "Inspect my current WorldEdit selection, inclusive bounds, dimensions, cuboid volume and session edit limit. No changes.",
                        "worldedit.selection.pos"),
                new AtlasAdapters.Query(
                        "worldedit_materials",
                        "Price a cuboid WorldEdit selection in the currently held building block. Compare floor, open walls, hollow shell and solid counts with the player's stock. No world writes.",
                        "worldedit.selection.pos"));
    }

    Map<String, AtlasAdapters.Read> bind(AtlasAdapters.Types types, Plugin installed)
            throws ReflectiveOperationException {
        if (!(installed instanceof WorldEditPlugin)) throw new NoSuchMethodException("WorldEdit Bukkit required");
        VerifiedPublicApi.method(SessionManager.class, "getIfPresent", LocalSession.class, false, SessionOwner.class);
        VerifiedPublicApi.method(
                LocalSession.class, "getSelection", Region.class, false, com.sk89q.worldedit.world.World.class);
        return Map.of("worldedit_selection", p -> read(p, false), "worldedit_materials", p -> read(p, true));
    }

    record Costs(long floor, long openWalls, long shell, long solid) {}

    static Costs costs(long x, long y, long z) {
        if (x < 1 || y < 1 || z < 1) throw new IllegalArgumentException("Invalid selection");
        long floor = Math.multiplyExact(x, z), solid = Math.multiplyExact(floor, y);
        long inner = Math.max(0, x - 2) * Math.max(0, z - 2);
        return new Costs(floor, (floor - inner) * y, solid - inner * Math.max(0, y - 2), solid);
    }

    private Object read(Player p, boolean materials) {
        var session = WorldEdit.getInstance().getSessionManager().getIfPresent(BukkitAdapter.adapt(p));
        if (session == null) return Map.of("selected", false, "reason", "No loaded WorldEdit session");
        try {
            var r = session.getSelection(BukkitAdapter.adapt(p.getWorld()));
            var a = r.getMinimumPoint();
            var b = r.getMaximumPoint();
            long x = (long) b.x() - a.x() + 1, y = (long) b.y() - a.y() + 1, z = (long) b.z() - a.z() + 1;
            if (materials) {
                if (!(r instanceof CuboidRegion))
                    return Map.of("estimate_available", false, "reason", "Select a cuboid first");
                var block = p.getInventory().getItemInMainHand();
                var material = block.getType();
                if (material.isAir() || !material.isBlock())
                    return Map.of("estimate_available", false, "reason", "Hold a building block first");
                var cost = costs(x, y, z);
                long stock = 0;
                for (var stack : p.getInventory().getStorageContents())
                    if (stack != null && stack.getType() == material) stock += stack.getAmount();
                return Map.of(
                        "material",
                        material.name(),
                        "stock_by_material",
                        stock,
                        "blocks_if_empty",
                        cost,
                        "missing_for_solid",
                        Math.max(0, cost.solid - stock),
                        "missing_for_shell",
                        Math.max(0, cost.shell - stock),
                        "scope",
                        "One block per position, ignores existing blocks, item metadata and placement rules");
            }
            return Map.of(
                    "selected",
                    true,
                    "cuboid",
                    r instanceof CuboidRegion,
                    "min",
                    new int[] {a.x(), a.y(), a.z()},
                    "max",
                    new int[] {b.x(), b.y(), b.z()},
                    "bounding_xyz",
                    new long[] {x, y, z},
                    "bounding_volume",
                    costs(x, y, z).solid,
                    "session_limit",
                    session.getBlockChangeLimit());
        } catch (IncompleteRegionException e) {
            return Map.of("selected", false, "reason", "No complete selection in this world");
        }
    }
}
