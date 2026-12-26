package cn.panda.pandagpt.vision;

import java.util.*;
import java.util.function.BooleanSupplier;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.util.Vector;

/** 方块射线检测。线程：仅限服务器主线程；只读取玩家已接收且已加载的区块，绝不触发远处区块加载。 */
public final class BlockRaycaster {
    private final World world;
    private final Set<Long> sentChunks;
    private Set<Long> currentlySent;
    private final int minHeight, maxHeight, transparentLayers;

    private record Pos(int x, int y, int z) {}

    private static final class Cell {
        final Block block;
        final Material material;
        final boolean air;
        Surface surface;

        Cell(Block block) {
            this.block = block;
            material = block.getType();
            air = material.isAir();
        }
    }

    private record Surface(String state, int color, int light, RaySample.Tint tint) {}

    private Surface surface(Cell cell) {
        if (cell.surface == null) {
            var block = cell.block;
            var data = block.getBlockData();
            var biome = block.getBiome();
            cell.surface = new Surface(
                    data.getAsString(),
                    data.getMapColor().asRGB(),
                    block.getLightLevel(),
                    new RaySample.Tint(
                            block.getTemperature(),
                            block.getHumidity(),
                            biome == null ? "minecraft:plains" : biome.getKey().toString()));
        }
        return cell.surface;
    }

    private final Map<Pos, Cell> cells = new HashMap<>();
    private final Map<Long, Boolean> chunks = new HashMap<>();
    private long cacheTick = Long.MIN_VALUE;
    private long reads, cacheHits;

    public BlockRaycaster(World world, Set<Long> sentChunks) {
        this(world, sentChunks, 0);
    }

    /** transparentLayers 为允许继续推进的透明命中次数；0 表示在第一次命中时立即停止。 */
    public BlockRaycaster(World world, Set<Long> sentChunks, int transparentLayers) {
        if (transparentLayers < 0 || transparentLayers > 3)
            throw new IllegalArgumentException("transparentLayers must be in [0,3]");
        this.world = world;
        this.sentChunks = Set.copyOf(sentChunks);
        currentlySent = this.sentChunks;
        this.transparentLayers = transparentLayers;
        minHeight = world.getMinHeight();
        maxHeight = world.getMaxHeight();
    }
    /** 缓存寿命恰好一个 tick，绝不跨 tick 保留可变的方块状态。 */
    public void beginTick(long tick) {
        beginTick(tick, sentChunks);
    }

    /** 已发区块可能在跨 tick 采样时被撤回。仅访问开始时与当前 tick 均已发送的区块。 */
    public void beginTick(long tick, Set<Long> currentlySent) {
        this.currentlySent = currentlySent;
        if (cacheTick != tick) {
            cells.clear();
            chunks.clear();
            cacheTick = tick;
        }
    }

    public long reads() {
        return reads;
    }

    public long cacheHits() {
        return cacheHits;
    }

    private boolean accessible(int x, int z) {
        long key = chunkKey(x >> 4, z >> 4);
        return sentChunks.contains(key)
                && (currentlySent == sentChunks || currentlySent.contains(key))
                && chunks.computeIfAbsent(key, k -> world.isChunkLoaded(x >> 4, z >> 4));
    }

    private Cell cell(int x, int y, int z) {
        Pos pos = new Pos(x, y, z);
        Cell cached = cells.get(pos);
        if (cached != null) {
            cacheHits++;
            return cached;
        }
        Block block = world.getBlockAt(x, y, z);
        reads++;
        Cell value = new Cell(block);
        if (cells.size() < 32768) cells.put(pos, value);
        return value;
    }

    public final class Trace {
        private final Camera camera;
        private final Location start;
        private final Vector vector;
        private final int range;
        private final VoxelMarcher.Cursor cursor;
        private RaySample sample = RaySample.empty(RaySample.Kind.NO_HIT_WITHIN_RANGE);
        // 仅在确实命中透明材质后分配。玻璃后方沿原 DDA 继续，共享原始距离上限与逐格配额。
        private RaySample[] layers;
        private int layerCount;

        private Trace(Camera camera, Camera.Vec3 direction, int range) {
            this.camera = camera;
            this.range = range;
            start = new Location(
                    world,
                    camera.origin().x(),
                    camera.origin().y(),
                    camera.origin().z());
            vector = new Vector(direction.x(), direction.y(), direction.z());
            cursor = new VoxelMarcher.Cursor(camera.origin(), direction, range);
        }
        /** 返回 null 表示因预算暂停，而不是未知或天空；Bukkit 访问始终发生在调用方所在的主线程。 */
        public RaySample advance(BooleanSupplier permitCell) {
            if (!cursor.advance(permitCell, this::visit)) return null;
            while (layerCount > 0) sample = layers[--layerCount].withBehind(sample);
            return sample;
        }

        /** 跨 tick 暂停期间的命中也要参与控制器的方块变更检查。 */
        public boolean hasHit(int x, int y, int z) {
            for (int i = 0; i < layerCount; i++) {
                RaySample p = layers[i];
                if (p.blockX() == x && p.blockY() == y && p.blockZ() == z) return true;
            }
            return false;
        }

        // 保留首命中前的原版形状判定。透光采样遇到非空气且交点不可信时，保守截断，不暴露更远的数据。
        private boolean uncertainShape() {
            if (layerCount == 0) return true;
            sample = layers[--layerCount];
            return false;
        }

        private boolean visit(int x, int y, int z, double entry, double exit) {
            if (!accessible(x, z)) {
                sample = RaySample.empty(RaySample.Kind.UNSENT_OR_UNLOADED);
                return false;
            }
            if (y < minHeight || y >= maxHeight) return true;
            Cell cell = cell(x, y, z);
            Block block = cell.block;
            if (cell.air) return true;
            var hit = block.rayTrace(start, vector, range, FluidCollisionMode.ALWAYS);
            if (hit == null) return uncertainShape();
            var point = hit.getHitPosition();
            Camera.Vec3 position = new Camera.Vec3(point.getX(), point.getY(), point.getZ());
            double distance = camera.origin().distance(position);
            // 只接受落在当前遍历格子内的命中；部分形状的方块可能因此漏检。
            if (!Double.isFinite(distance)
                    || distance + 1e-6 < entry
                    || distance - 1e-6 > exit
                    || (layerCount > 0 && distance <= layers[layerCount - 1].distance())) return uncertainShape();
            Surface surface = surface(cell);
            int light = surface.light();
            var face = hit.getHitBlockFace();
            if (face != null
                    && face.getModX() * vector.getX() + face.getModY() * vector.getY() + face.getModZ() * vector.getZ()
                            < 0) {
                int nx = x + face.getModX(), ny = y + face.getModY(), nz = z + face.getModZ();
                if (ny >= minHeight && ny < maxHeight && accessible(nx, nz))
                    light = Math.max(light, cell(nx, ny, nz).block.getLightLevel());
            }
            RaySample surfaceHit = new RaySample(
                    RaySample.Kind.HIT,
                    distance,
                    cell.material.name(),
                    surface.state(),
                    face == null ? "UNKNOWN" : face.name(),
                    surface.color(),
                    light,
                    position,
                    x,
                    y,
                    z,
                    surface.tint());
            if (layerCount < transparentLayers && surfaceHit.translucent()) {
                if (layers == null) layers = new RaySample[transparentLayers];
                layers[layerCount++] = surfaceHit;
                return true;
            }
            sample = surfaceHit;
            return false;
        }
    }

    public Trace begin(Camera camera, Camera.Vec3 direction, int range) {
        return new Trace(camera, direction, range);
    }
    /** 不受预算限制的便捷方法，仅供小型测试使用；正式采样使用 Trace.advance。 */
    public RaySample trace(Camera camera, Camera.Vec3 direction, int range) {
        cells.clear();
        chunks.clear();
        return begin(camera, direction, range).advance(() -> true);
    }

    public static long chunkKey(int x, int z) {
        return (x & 0xffffffffL) | ((z & 0xffffffffL) << 32);
    }
}
