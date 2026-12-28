package cn.panda.pandagpt.agent.tools;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.*;
import cn.panda.pandagpt.vision.BlockRaycaster;
import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockSupport;
import org.bukkit.block.data.*;
import org.bukkit.block.data.type.*;
import org.bukkit.entity.*;
import org.bukkit.util.BoundingBox;

/**
 * Typed surface observations. Each call re-acquires the first target, never a model-selected
 * entity, tile inventory, sign, arbitrary coordinate or hidden entity. Player turns only.
 */
public final class SightTools {
    private SightTools() {}

    private static final int REACH = 8;
    private static final Gson JSON = new Gson();
    private static final List<BlockFace> HORIZONTAL =
            List.of(BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST);
    private static final List<BlockFace> SIDES =
            List.of(BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST, BlockFace.UP, BlockFace.DOWN);

    @FunctionalInterface
    interface Observation {
        Object read(Player player);
    }

    @FunctionalInterface
    interface Detail<D> {
        Object get(Player player, Block block, D state);
    }

    record Probe(String id, String description, Class<?> target, Observation observe) {}

    static List<Probe> probes() {
        return List.of(
                block(
                        "crop_stage",
                        "Read age, cap and stages left. Max age alone does not guarantee drops",
                        org.bukkit.block.data.Ageable.class,
                        (p, b, d) -> crop(b, d)),
                block(
                        "soil_moisture",
                        "Read farmland moisture and deficit, without inferring a water source",
                        Farmland.class,
                        (p, b, d) -> Map.of(
                                "moisture",
                                d.getMoisture(),
                                "max",
                                d.getMaximumMoisture(),
                                "dry",
                                d.getMoisture() == 0,
                                "deficit",
                                d.getMaximumMoisture() - d.getMoisture())),
                block(
                        "hive_harvest",
                        "Honey readiness and exit direction, no occupant or smoke check",
                        Beehive.class,
                        (p, b, d) -> Map.of(
                                "honey",
                                d.getHoneyLevel(),
                                "capacity",
                                d.getMaximumHoneyLevel(),
                                "full",
                                d.getHoneyLevel() == d.getMaximumHoneyLevel(),
                                "exit",
                                d.getFacing())),
                block(
                        "compost_stage",
                        "Distinguish filling, maturing and ready levels, never promise a number of inputs",
                        Levelled.class,
                        (p, b, d) -> compost(b, d)),
                block(
                        "sapling_stage",
                        "Read sapling growth stage and cap without a growth timer",
                        Sapling.class,
                        (p, b, d) -> Map.of(
                                "stage",
                                d.getStage(),
                                "max_stage",
                                d.getMaximumStage(),
                                "at_last_stage",
                                d.getStage() == d.getMaximumStage())),
                block(
                        "leaf_decay",
                        "Evaluate leaf decay risk from persistence and support distance",
                        Leaves.class,
                        (p, b, d) -> Map.of(
                                "persistent",
                                d.isPersistent(),
                                "distance",
                                d.getDistance(),
                                "limit",
                                d.getMaximumDistance(),
                                "decay_risk",
                                !d.isPersistent() && d.getDistance() == d.getMaximumDistance())),
                block(
                        "egg_hatch",
                        "Crack stage and clutch size, with no exact hatch time",
                        Hatchable.class,
                        (p, b, d) -> Map.of(
                                "cracks",
                                d.getHatch(),
                                "max_cracks",
                                d.getMaximumHatch(),
                                "eggs",
                                d instanceof TurtleEgg egg ? egg.getEggs() : 1)),
                block(
                        "ghast_hydration",
                        "Dried ghast waterlogging and hydration progress",
                        DriedGhast.class,
                        (p, b, d) -> Map.of(
                                "waterlogged",
                                d.isWaterlogged(),
                                "hydration",
                                d.getHydration(),
                                "capacity",
                                d.getMaximumHydration(),
                                "remaining_stages",
                                d.getMaximumHydration() - d.getHydration())),
                block(
                        "pickle_light",
                        "Sea pickle space, waterlogging and emitted light",
                        SeaPickle.class,
                        (p, b, d) -> Map.of(
                                "pickles",
                                d.getPickles(),
                                "space",
                                d.getMaximumPickles() - d.getPickles(),
                                "submerged",
                                d.isWaterlogged(),
                                "emission",
                                d.getLightEmission())),
                block(
                        "wire_topology",
                        "Per-side wire connections, rising edges and current dust power",
                        RedstoneWire.class,
                        (p, b, d) -> wire(d)),
                block(
                        "repeater_state",
                        "Actual repeater lock, facing, power and delay in redstone and game ticks",
                        Repeater.class,
                        (p, b, d) -> Map.of(
                                "facing",
                                d.getFacing(),
                                "locked",
                                d.isLocked(),
                                "powered",
                                d.isPowered(),
                                "redstone_ticks",
                                d.getDelay(),
                                "game_ticks",
                                2 * d.getDelay())),
                block(
                        "comparator_mode",
                        "Read comparator mode, direction and active flag, not analogue output",
                        org.bukkit.block.data.type.Comparator.class,
                        (p, b, d) -> Map.of("mode", d.getMode(), "powered", d.isPowered(), "facing", d.getFacing())),
                block(
                        "piston_state",
                        "Read piston base, extension and coordinate on the head side",
                        Piston.class,
                        (p, b, d) -> Map.of(
                                "sticky",
                                b.getType() == Material.STICKY_PISTON,
                                "extended",
                                d.isExtended(),
                                "toward",
                                d.getFacing(),
                                "head_cell",
                                offset(b, d.getFacing()))),
                block(
                        "hopper_flow",
                        "Read hopper enabled flag and outlet coordinates, never contents",
                        Hopper.class,
                        (p, b, d) -> Map.of(
                                "enabled",
                                d.isEnabled(),
                                "outlet",
                                d.getFacing(),
                                "destination_cell",
                                offset(b, d.getFacing()))),
                block(
                        "crafter_cycle",
                        "Distinguish crafter trigger from active crafting and report orientation",
                        Crafter.class,
                        (p, b, d) -> Map.of(
                                "triggered",
                                d.isTriggered(),
                                "crafting",
                                d.isCrafting(),
                                "orientation",
                                d.getOrientation())),
                block(
                        "detector_output",
                        "Current daylight detector polarity and analogue level",
                        DaylightDetector.class,
                        (p, b, d) ->
                                Map.of("inverted", d.isInverted(), "signal", d.getPower(), "max", d.getMaximumPower())),
                block(
                        "tripwire_alarm",
                        "Tripwire attachment, disarm status, contacts and power",
                        Tripwire.class,
                        (p, b, d) -> Map.of(
                                "attached",
                                d.isAttached(),
                                "disarmed",
                                d.isDisarmed(),
                                "powered",
                                d.isPowered(),
                                "contacts",
                                d.getFaces())),
                block(
                        "bulb_latch",
                        "Compare copper bulb input with latched light state",
                        CopperBulb.class,
                        (p, b, d) -> Map.of(
                                "powered",
                                d.isPowered(),
                                "lit",
                                d.isLit(),
                                "lit_without_power",
                                d.isLit() && !d.isPowered(),
                                "light",
                                d.getLightEmission())),
                block(
                        "sensor_phase",
                        "Sculk phase, signal and waterlogging without tracing vibration sources",
                        SculkSensor.class,
                        (p, b, d) -> Map.of(
                                "phase",
                                d.getSculkSensorPhase(),
                                "power",
                                d.getPower(),
                                "submerged",
                                d.isWaterlogged())),
                block(
                        "dispenser_pulse",
                        "Dispenser trigger and launch cell, without item access",
                        Dispenser.class,
                        (p, b, d) -> Map.of(
                                "triggered",
                                d.isTriggered(),
                                "facing",
                                d.getFacing(),
                                "front_cell",
                                offset(b, d.getFacing()))),
                block(
                        "rail_junction",
                        "Rail geometry, water and power where supported",
                        Rail.class,
                        (p, b, d) -> rail(d)),
                block(
                        "mining_fit",
                        "Estimate break ticks with the held item and check tool requirements, no loot or protection test",
                        BlockData.class,
                        (p, b, d) -> mining(p, b, d)),
                block(
                        "push_reaction",
                        "Inspect piston reaction and replaceability of one block, not an entire push chain",
                        BlockData.class,
                        (p, b, d) -> Map.of(
                                "reaction",
                                d.getPistonMoveReaction(),
                                "replaceable",
                                d.isReplaceable(),
                                "chain_checked",
                                false)),
                block(
                        "mount_faces",
                        "Compare full, center and rigid support on all six faces",
                        BlockData.class,
                        (p, b, d) -> supports(d)),
                block(
                        "collision_fit",
                        "Read passability and up to eight local collision boxes, not a path guarantee",
                        BlockData.class,
                        (p, b, d) -> collision(b)),
                block(
                        "block_lighting",
                        "Compare emission with sky, block and combined light at the hit cell",
                        BlockData.class,
                        (p, b, d) -> Map.of(
                                "emission",
                                d.getLightEmission(),
                                "sky",
                                b.getLightFromSky(),
                                "block",
                                b.getLightFromBlocks(),
                                "combined",
                                b.getLightLevel(),
                                "occluding",
                                d.isOccluding())),
                block(
                        "water_state",
                        "Trace fluids and distinguish source, flowing, falling and waterlogged states",
                        BlockData.class,
                        (p, b, d) -> fluid(b, d)),
                block(
                        "scaffold_reach",
                        "Compute support margin before the scaffolding distance limit",
                        Scaffolding.class,
                        (p, b, d) -> Map.of(
                                "distance",
                                d.getDistance(),
                                "limit",
                                d.getMaximumDistance(),
                                "additional_below_limit",
                                Math.max(0, d.getMaximumDistance() - 1 - d.getDistance()),
                                "bottom",
                                d.isBottom())),
                block(
                        "stair_joint",
                        "Stair corner, facing, half and waterlogging",
                        Stairs.class,
                        (p, b, d) -> Map.of(
                                "shape",
                                d.getShape(),
                                "facing",
                                d.getFacing(),
                                "half",
                                d.getHalf(),
                                "waterlogged",
                                d.isWaterlogged())),
                block(
                        "slab_pair",
                        "Slab half, double status and remaining half-space",
                        Slab.class,
                        (p, b, d) -> Map.of(
                                "type",
                                d.getType(),
                                "single",
                                d.getType() != Slab.Type.DOUBLE,
                                "waterlogged",
                                d.isWaterlogged())),
                block(
                        "door_hinge",
                        "Door hinge, half, facing, open and power flags, no actor attribution",
                        Door.class,
                        (p, b, d) -> Map.of(
                                "hinge",
                                d.getHinge(),
                                "facing",
                                d.getFacing(),
                                "half",
                                d.getHalf(),
                                "open",
                                d.isOpen(),
                                "powered",
                                d.isPowered())),
                block(
                        "wall_posts",
                        "Inspect each wall connection height and the post",
                        Wall.class,
                        (p, b, d) -> wall(d)),
                block(
                        "snow_depth",
                        "Snow layers left and nominal visual height, separate from collision",
                        Snow.class,
                        (p, b, d) -> Map.of(
                                "layers",
                                d.getLayers(),
                                "max",
                                d.getMaximumLayers(),
                                "space",
                                d.getMaximumLayers() - d.getLayers(),
                                "fraction",
                                d.getLayers() / (double) d.getMaximumLayers())),
                block(
                        "trial_phase",
                        "Current trial spawner phase and ominous flag without loot predictions",
                        TrialSpawner.class,
                        (p, b, d) -> Map.of("phase", d.getTrialSpawnerState(), "ominous", d.isOminous())),
                block(
                        "vault_key_match",
                        "Check held vanilla key kind against vault state and omen, not reward eligibility",
                        Vault.class,
                        (p, b, d) -> vault(p, d)),
                block(
                        "shrieker_risk",
                        "Read summon eligibility, shrieking and fluid state without predicting a spawn",
                        SculkShrieker.class,
                        (p, b, d) -> Map.of(
                                "summon_capable",
                                d.isCanSummon(),
                                "shrieking",
                                d.isShrieking(),
                                "waterlogged",
                                d.isWaterlogged())),
                block(
                        "anchor_fuel",
                        "Compare charges and dimension support. Warn against activating in unsupported dimensions",
                        RespawnAnchor.class,
                        (p, b, d) -> Map.of(
                                "charges",
                                d.getCharges(),
                                "space",
                                d.getMaximumCharges() - d.getCharges(),
                                "dimension_supports_anchor",
                                p.getWorld().isRespawnAnchorWorks())),
                block(
                        "frame_eye",
                        "Check this single frame for an eye and orientation, not the whole portal",
                        EndPortalFrame.class,
                        (p, b, d) -> Map.of("eye", d.hasEye(), "facing", d.getFacing(), "needs_eye", !d.hasEye())),
                block(
                        "brush_progress",
                        "Report visible archaeology stage and remaining stages, never buried items",
                        Brushable.class,
                        (p, b, d) -> Map.of(
                                "stage",
                                d.getDusted(),
                                "max_stage",
                                d.getMaximumDusted(),
                                "remaining_stages",
                                d.getMaximumDusted() - d.getDusted())),
                block(
                        "campfire_smoke",
                        "Campfire flame, signal and water state, not smoke clearance to a hive",
                        Campfire.class,
                        (p, b, d) -> Map.of(
                                "lit",
                                d.isLit(),
                                "signal_fire",
                                d.isSignalFire(),
                                "waterlogged",
                                d.isWaterlogged(),
                                "emitting_signal_smoke",
                                d.isLit() && d.isSignalFire())),
                block(
                        "bed_safety",
                        "Bed support, occupancy and part, no guarantee that sleep is allowed",
                        Bed.class,
                        (p, b, d) -> Map.of(
                                "bed_works",
                                p.getWorld().isBedWorks(),
                                "occupied",
                                d.isOccupied(),
                                "part",
                                d.getPart(),
                                "facing",
                                d.getFacing())),
                block(
                        "brewing_slots",
                        "Visible brewing bottle occupancy and free positions, numbered from one, without contents",
                        BrewingStand.class,
                        (p, b, d) -> slots(d.getMaximumBottles(), d.getBottles())),
                block(
                        "shelf_spaces",
                        "Chiseled shelf occupied and empty slot numbers only, one-based",
                        ChiseledBookshelf.class,
                        (p, b, d) -> slots(d.getMaximumOccupiedSlots(), d.getOccupiedSlots())),
                block(
                        "cake_portions",
                        "Use maximum bites plus one as total cake portions",
                        Cake.class,
                        (p, b, d) ->
                                Map.of("bites", d.getBites(), "remaining", 1 + d.getMaximumBites() - d.getBites())),
                block(
                        "candle_cluster",
                        "Candle count, space, flame, water and light",
                        Candle.class,
                        (p, b, d) -> Map.of(
                                "candles",
                                d.getCandles(),
                                "space",
                                d.getMaximumCandles() - d.getCandles(),
                                "lit",
                                d.isLit(),
                                "waterlogged",
                                d.isWaterlogged(),
                                "emission",
                                d.getLightEmission())),
                block(
                        "lectern_readout",
                        "Lectern book, facing and pulse flags without page access",
                        Lectern.class,
                        (p, b, d) ->
                                Map.of("book_present", d.hasBook(), "powered", d.isPowered(), "facing", d.getFacing())),
                block(
                        "bell_mount",
                        "Bell attachment, orientation and power, no actor attribution",
                        Bell.class,
                        (p, b, d) ->
                                Map.of("mount", d.getAttachment(), "facing", d.getFacing(), "powered", d.isPowered())),
                mob(
                        "animal_breeding",
                        "Read breed readiness, signed age and love ticks. Age may be locked",
                        Animals.class,
                        (p, d) -> Map.of(
                                "adult",
                                d.isAdult(),
                                "age_ticks",
                                d.getAge(),
                                "age_locked",
                                d.getAgeLock(),
                                "can_breed",
                                d.canBreed(),
                                "love_ticks",
                                d.getLoveModeTicks())),
                mob(
                        "animal_food",
                        "Test both held items for this animal's breeding diet without feeding",
                        Animals.class,
                        (p, d) -> Map.of(
                                "main",
                                d.isBreedItem(p.getInventory().getItemInMainHand()),
                                "off",
                                d.isBreedItem(p.getInventory().getItemInOffHand()),
                                "adult",
                                d.isAdult())),
                mob(
                        "pet_bond",
                        "Taming and own bond without owner identity, plus sitting when supported",
                        Tameable.class,
                        (p, d) -> Map.of(
                                "tamed",
                                d.isTamed(),
                                "bonded_to_caller",
                                d.isTamed() && p.getUniqueId().equals(d.getOwnerUniqueId()),
                                "sitting",
                                d instanceof Sittable s ? String.valueOf(s.isSitting()) : "not_applicable")),
                mob(
                        "sheep_wool",
                        "Sheep color and apparent shearing readiness from age and fleece",
                        Sheep.class,
                        (p, d) -> Map.of(
                                "color",
                                d.getColor(),
                                "shorn",
                                d.isSheared(),
                                "adult",
                                d.isAdult(),
                                "fleece_on_adult",
                                d.isAdult() && !d.isSheared())),
                mob(
                        "bee_return",
                        "Nectar, sting and anger state without revealing a hive",
                        Bee.class,
                        (p, d) -> Map.of(
                                "nectar",
                                d.hasNectar(),
                                "stung",
                                d.hasStung(),
                                "anger_ticks",
                                d.getAnger(),
                                "targeting_caller",
                                d.getTarget() == p)),
                mob(
                        "goat_horns",
                        "Goat horn sides, screaming trait and maturity",
                        Goat.class,
                        (p, d) -> Map.of(
                                "left",
                                d.hasLeftHorn(),
                                "right",
                                d.hasRightHorn(),
                                "screaming",
                                d.isScreaming(),
                                "adult",
                                d.isAdult())),
                mob(
                        "llama_cargo",
                        "Potential llama cargo slots at three per strength point, chest and caravan flags",
                        Llama.class,
                        (p, d) -> Map.of(
                                "strength",
                                d.getStrength(),
                                "potential_slots",
                                3 * d.getStrength(),
                                "has_chest",
                                d.isCarryingChest(),
                                "in_caravan",
                                d.inCaravan())),
                mob(
                        "turtle_nesting",
                        "Read nesting stages without revealing the turtle's home",
                        Turtle.class,
                        (p, d) -> Map.of("egg", d.hasEgg(), "returning", d.isGoingHome(), "laying", d.isLayingEgg())),
                mob(
                        "wolf_mood",
                        "Wolf wetness, anger, interest and caller targeting",
                        Wolf.class,
                        (p, d) -> Map.of(
                                "wet",
                                d.isWet(),
                                "angry",
                                d.isAngry(),
                                "interested",
                                d.isInterested(),
                                "targeting_caller",
                                d.getTarget() == p)),
                mob(
                        "mob_focus",
                        "Read awareness, aggression and whether the target is the caller only",
                        Mob.class,
                        (p, d) -> Map.of(
                                "aware",
                                d.isAware(),
                                "aggressive",
                                d.isAggressive(),
                                "targeting_caller",
                                d.getTarget() == p)),
                mob(
                        "mob_vitals",
                        "Non-player health, absorption, fire and freeze counters at this instant",
                        LivingEntity.class,
                        (p, d) -> Map.of(
                                "health",
                                d.getHealth(),
                                "absorption",
                                d.getAbsorptionAmount(),
                                "fire_ticks",
                                d.getFireTicks(),
                                "freeze_ticks",
                                d.getFreezeTicks(),
                                "freeze_max",
                                d.getMaxFreezeTicks())),
                mob(
                        "creeper_fuse",
                        "Charge, fuse progress, ignition and configured radius. Never rely on a snapshot for timing",
                        Creeper.class,
                        (p, d) -> Map.of(
                                "charged",
                                d.isPowered(),
                                "ignited",
                                d.isIgnited(),
                                "fuse_ticks",
                                d.getFuseTicks(),
                                "fuse_max",
                                d.getMaxFuseTicks(),
                                "configured_radius",
                                d.getExplosionRadius())),
                mob(
                        "villager_career",
                        "Villager profession, level, XP and restocks today, no prediction of the next restock",
                        Villager.class,
                        (p, d) -> Map.of(
                                "profession",
                                d.getProfession().getKey().toString(),
                                "level",
                                d.getVillagerLevel(),
                                "experience",
                                d.getVillagerExperience(),
                                "restocks_today",
                                d.getRestocksToday())),
                mob(
                        "zombie_cure",
                        "Check conversion before reading remaining cure ticks, omit actor identity",
                        ZombieVillager.class,
                        (p, d) -> d.isConverting()
                                ? Map.of("converting", true, "remaining_ticks", d.getConversionTime())
                                : Map.of("converting", false)),
                mob(
                        "allay_duplicate",
                        "Allay dance and duplication eligibility with cooldown, no item use",
                        Allay.class,
                        (p, d) -> Map.of(
                                "dancing",
                                d.isDancing(),
                                "can_duplicate",
                                d.canDuplicate(),
                                "cooldown_ticks",
                                d.getDuplicationCooldown())),
                mob(
                        "piglin_conversion",
                        "Check piglin immunity and conversion state before reading the timer",
                        PiglinAbstract.class,
                        (p, d) -> Map.of(
                                "immune",
                                d.isImmuneToZombification(),
                                "converting",
                                d.isConverting(),
                                "timer_if_converting",
                                d.isConverting() ? d.getConversionTime() : -1)),
                mob(
                        "golem_condition",
                        "Player-built flag and missing health using the current max-health attribute",
                        IronGolem.class,
                        (p, d) -> golem(d)),
                mob(
                        "entity_opening",
                        "Current hitbox and minimum whole-block bounding dimensions, no path claim",
                        Entity.class,
                        (p, d) -> bounds(d)));
    }

    public static final Set<String> NAMES =
            probes().stream().map(Probe::id).collect(java.util.stream.Collectors.toUnmodifiableSet());

    public static List<AgentTool> create(ChatGPTIntegration plugin) {
        return probes().stream()
                .map(q -> AgentTool.of(
                        q.id(),
                        q.description() + " Aim within 8 blocks. No arguments.",
                        Schema.object(),
                        p -> allowed(plugin, p),
                        null,
                        (ctx, args) -> {
                            if (args == null
                                    || !args.isEmpty()
                                    || ctx.turn() == null
                                    || ctx.turn().kind() != AgentTurn.Kind.CONVERSATION
                                    || !ctx.player()
                                            .getUniqueId()
                                            .equals(ctx.turn().player())
                                    || !allowed(plugin, ctx.player()))
                                return ToolResult.error("Use an authorized player's own crosshair without arguments.");
                            try {
                                if (!ready(ctx.player()))
                                    return ToolResult.error("Ray crosses unavailable chunks. Move closer and retry.");
                                var result = q.observe().read(ctx.player());
                                return result == null
                                        ? ToolResult.error(
                                                "No matching visible target. Aim closer at the requested type. Do not infer absence.")
                                        : ToolResult.ok(JSON.toJson(result));
                            } catch (RuntimeException | LinkageError error) {
                                return ToolResult.error("This observation is unavailable. Do not infer a state.");
                            }
                        }))
                .toList();
    }

    private static boolean allowed(ChatGPTIntegration plugin, Player p) {
        return p.isOnline() && p.hasPermission("pandagpt.use") && ToolSupport.vision(plugin, p);
    }

    // Paper ray tracing can load chunks. Reject an unobserved span BEFORE tracing, including a guard band.
    static boolean ready(Player p) {
        Location start = p.getEyeLocation(),
                end = start.clone().add(start.getDirection().multiply(REACH));
        return covers(p.getWorld(), p.getSentChunkKeys(), start, end);
    }

    static boolean covers(World world, Set<Long> sent, Location a, Location b) {
        int x0 = Math.min(a.getBlockX(), b.getBlockX()) - 2, x1 = Math.max(a.getBlockX(), b.getBlockX()) + 2;
        int z0 = Math.min(a.getBlockZ(), b.getBlockZ()) - 2, z1 = Math.max(a.getBlockZ(), b.getBlockZ()) + 2;
        if ((long) x1 - x0 > REACH + 4 || (long) z1 - z0 > REACH + 4) return false;
        for (int x = x0 >> 4; x <= x1 >> 4; x++)
            for (int z = z0 >> 4; z <= z1 >> 4; z++)
                if (!sent.contains(BlockRaycaster.chunkKey(x, z)) || !world.isChunkLoaded(x, z)) return false;
        return true;
    }

    private static <D extends BlockData> Probe block(String name, String desc, Class<D> type, Detail<D> read) {
        return new Probe(name, desc, type, p -> {
            var hit = p.rayTraceBlocks(
                    REACH, name.equals("water_state") ? FluidCollisionMode.ALWAYS : FluidCollisionMode.NEVER);
            if (hit == null || hit.getHitBlock() == null) return null;
            var b = hit.getHitBlock();
            if (b.getWorld() != p.getWorld()
                    || !p.getSentChunkKeys().contains(BlockRaycaster.chunkKey(b.getX() >> 4, b.getZ() >> 4))
                    || !b.getWorld().isChunkLoaded(b.getX() >> 4, b.getZ() >> 4)) return null;
            var data = b.getBlockData();
            if (!type.isInstance(data)) return null;
            var info = read.get(p, b, type.cast(data));
            return info == null
                    ? null
                    : Map.of(
                            "block",
                            b.getType().name(),
                            "xyz",
                            List.of(b.getX(), b.getY(), b.getZ()),
                            "observation",
                            info);
        });
    }

    private static <E extends Entity> Probe mob(
            String name, String desc, Class<E> type, BiFunction<Player, E, Object> read) {
        return new Probe(name, desc, type, p -> {
            Entity e = p.getTargetEntity(REACH, false);
            if (!type.isInstance(e)
                    || e instanceof Player
                    || !e.isValid()
                    || e.isInvisible()
                    || !p.canSee(e)
                    || !e.isTrackedBy(p)
                    || e.getWorld() != p.getWorld()
                    || !covers(p.getWorld(), p.getSentChunkKeys(), p.getEyeLocation(), e.getLocation())
                    || !p.hasLineOfSight(e)) return null;
            return Map.of("entity_type", e.getType().name(), "observation", read.apply(p, type.cast(e)));
        });
    }

    private static Object crop(Block b, org.bukkit.block.data.Ageable d) {
        return switch (b.getType()) {
            case WHEAT,
                    BEETROOTS,
                    POTATOES,
                    CARROTS,
                    COCOA,
                    NETHER_WART,
                    SWEET_BERRY_BUSH,
                    TORCHFLOWER_CROP,
                    PITCHER_CROP,
                    MELON_STEM,
                    PUMPKIN_STEM ->
                Map.of(
                        "age",
                        d.getAge(),
                        "max_stage",
                        d.getMaximumAge(),
                        "remaining_stages",
                        d.getMaximumAge() - d.getAge(),
                        "at_max_stage",
                        d.getAge() == d.getMaximumAge());
            default -> null;
        };
    }

    private static Object compost(Block b, Levelled d) {
        if (b.getType() != Material.COMPOSTER) return null;
        int left = d.getMaximumLevel() - d.getLevel();
        return Map.of(
                "level",
                d.getLevel(),
                "state",
                left == 0 ? "ready" : left == 1 ? "maturing" : "filling",
                "levels_before_maturing",
                Math.max(0, left - 1));
    }

    private static Object wire(RedstoneWire d) {
        var connections = new EnumMap<BlockFace, RedstoneWire.Connection>(BlockFace.class);
        for (var f : d.getAllowedFaces()) connections.put(f, d.getFace(f));
        return Map.of("power", d.getPower(), "connections", connections);
    }

    private static Object rail(Rail d) {
        String shape = d.getShape().name();
        return Map.of(
                "shape",
                shape,
                "geometry",
                shape.startsWith("ASCENDING")
                        ? "slope"
                        : shape.equals("EAST_WEST") || shape.equals("NORTH_SOUTH") ? "straight" : "curve",
                "power",
                d instanceof Powerable x ? Boolean.toString(x.isPowered()) : "not_applicable",
                "waterlogged",
                d.isWaterlogged());
    }

    private static Object offset(Block b, BlockFace f) {
        return List.of(b.getX() + f.getModX(), b.getY() + f.getModY(), b.getZ() + f.getModZ());
    }

    private static Object mining(Player p, Block b, BlockData d) {
        var item = p.getInventory().getItemInMainHand();
        var speed = b.getBreakSpeed(p);
        return Map.of(
                "requires_correct_tool",
                d.requiresCorrectToolForDrops(),
                "preferred_tool",
                d.isPreferredTool(item),
                "nominal_ticks",
                speed > 0 && Float.isFinite(speed) ? (Object) (long) Math.ceil(1.0 / speed) : "unavailable",
                "protection_checked",
                false);
    }

    private static Object supports(BlockData d) {
        var sides = new EnumMap<BlockFace, List<String>>(BlockFace.class);
        for (var f : SIDES)
            sides.put(
                    f,
                    List.of(BlockSupport.FULL, BlockSupport.CENTER, BlockSupport.RIGID).stream()
                            .filter(s -> d.isFaceSturdy(f, s))
                            .map(Enum::name)
                            .toList());
        return sides;
    }

    private static Object collision(Block b) {
        var boxes = b.getCollisionShape().getBoundingBoxes();
        return Map.of(
                "passable",
                b.isPassable(),
                "box_count",
                boxes.size(),
                "max_y",
                boxes.stream().mapToDouble(BoundingBox::getMaxY).max().orElse(0),
                "local_boxes",
                boxes.stream()
                        .limit(8)
                        .map(box -> List.of(
                                box.getMinX(),
                                box.getMinY(),
                                box.getMinZ(),
                                box.getMaxX(),
                                box.getMaxY(),
                                box.getMaxZ()))
                        .toList());
    }

    private static Object fluid(Block b, BlockData d) {
        if (d instanceof Levelled level && (b.getType() == Material.WATER || b.getType() == Material.LAVA)) {
            int n = level.getLevel();
            return Map.of("level", n, "state", n == 0 ? "source" : n >= 8 ? "falling" : "flowing");
        }
        return Map.of(
                "waterloggable",
                d instanceof Waterlogged,
                "waterlogged",
                d instanceof Waterlogged wet && wet.isWaterlogged(),
                "fluid_level_available",
                false);
    }

    private static Object wall(Wall d) {
        var sides = new EnumMap<BlockFace, Wall.Height>(BlockFace.class);
        for (var f : HORIZONTAL) sides.put(f, d.getHeight(f));
        return Map.of("post", d.isUp(), "sides", sides);
    }

    private static Object vault(Player p, Vault d) {
        var expected = d.isOminous() ? Material.OMINOUS_TRIAL_KEY : Material.TRIAL_KEY;
        return Map.of(
                "expected",
                expected.name(),
                "phase",
                d.getVaultState(),
                "held_type_matches",
                expected == p.getInventory().getItemInMainHand().getType());
    }

    private static Object slots(int size, Set<Integer> used) {
        List<Integer> occupied = new ArrayList<>(), free = new ArrayList<>();
        for (int i = 0; i < size; i++) (used.contains(i) ? occupied : free).add(i + 1);
        return Map.of("occupied", occupied, "available", free, "remaining", free.size());
    }

    private static Object golem(IronGolem g) {
        var max = g.getAttribute(Attribute.MAX_HEALTH);
        if (max == null)
            return Map.of("player_created", g.isPlayerCreated(), "health", g.getHealth(), "max_known", false);
        return Map.of(
                "player_created",
                g.isPlayerCreated(),
                "max",
                max.getValue(),
                "missing",
                Math.max(0, max.getValue() - g.getHealth()));
    }

    private static Object bounds(Entity e) {
        var box = e.getBoundingBox();
        return Map.of(
                "xyz",
                List.of(box.getWidthX(), box.getHeight(), box.getWidthZ()),
                "whole_blocks_xyz",
                List.of(Math.ceil(box.getWidthX()), Math.ceil(box.getHeight()), Math.ceil(box.getWidthZ())));
    }
}
