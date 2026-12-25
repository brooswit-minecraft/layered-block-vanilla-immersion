package io.github.brooswitminecraft.layeredslopegrading;

import io.github.brooswitminecraft.layeredslopedynamicpaths.DynamicPathsConfig;
import io.github.brooswitminecraft.layeredslopes.LayeredSlopesMod;
import static io.github.brooswitminecraft.layeredslopes.LayeredSlopesMod.LAYERED_DIRT;
import static io.github.brooswitminecraft.layeredslopes.LayeredSlopesMod.LAYERED_GRASS;
import static io.github.brooswitminecraft.layeredslopes.LayeredSlopesMod.LAYERED_STONE;
import static io.github.brooswitminecraft.layeredslopes.LayeredSlopesMod.LAYERED_COBBLESTONE;
import static io.github.brooswitminecraft.layeredslopes.LayeredSlopesMod.LAYERED_SMOOTH_STONE;
import static io.github.brooswitminecraft.layeredslopes.LayeredSlopesMod.LAYERED_COBBLED_DEEPSLATE;
import static io.github.brooswitminecraft.layeredslopes.LayeredSlopesMod.LAYERED_COARSE_DIRT;
import static io.github.brooswitminecraft.layeredslopes.LayeredSlopesMod.LAYERED_PODZOL;
import static io.github.brooswitminecraft.layeredslopes.LayeredSlopesMod.LAYERED_MYCELIUM;

import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Entry point for the manual grading tool, extracted from Dynamic Terrain (MINECRAFT-511).
 * Registers the right-click-with-pickaxe grading interaction. Requires Layered Blocks (MINECRAFT-499) for the layered block family this mod's
 * {@link Smoothing}/{@link SmoothRules}/{@link Settling}/{@link LayeredMaterials} code
 * operates on; never depends on Dynamic Terrain, which instead depends on this mod so its
 * erosion system ({@code Erosion.java}) can call the exact same {@link Smoothing#smooth}
 * mechanics with {@code disturb=true}.
 *
 * <p>MINECRAFT-511 correction (Jira comments 52878/52881 on this ticket): the vanilla-block to
 * layered-block {@link LayeredMaterials} registration below moved here from Dynamic Terrain's
 * {@code DynamicTerrainMod} -- this mod must resolve ordinary block/slab grading with Layered
 * Slopes alone, with no Dynamic Terrain on the classpath at all. Dynamic Terrain's own copy of
 * this static block was deleted (not kept as a duplicate) so the two can coexist without
 * double-registering.
 *
 * <p>Layered Block Vanilla Immersion: this is the primary mod entry of the combined jar (the
 * second entry is {@code LayeredSlopeDynamicPathsMod}, mod id {@code layeredslopedynamicpaths}).
 * It owns the {@link VanillaImmersionConfig} switches file. The grading tool's right-click
 * listener is always registered but does nothing while {@code grading} is off; {@link Smoothing}
 * and the {@link LayeredMaterials} registration above stay available regardless.
 */
@Mod(LayeredSlopeGradingMod.MODID)
public class LayeredSlopeGradingMod {
    public static final String MODID = "layeredslopegrading";
    public static final Logger LOGGER = LogUtils.getLogger();

    /**
     * How many times this mod's game-event hooks were registered; must end at exactly 1 (asserted
     * by {@code VanillaImmersionGameTests}). A second registration is refused rather than doubling
     * every grading click.
     */
    static final AtomicInteger HOOK_REGISTRATIONS = new AtomicInteger();

    static {
        // Which full blocks the tool works on is data: see LayeredMaterials.GRADEABLE. Rooted dirt is the
        // one pair that can't be, because it has no layers of its own and grades into plain dirt.
        LayeredMaterials.register(Blocks.ROOTED_DIRT, LAYERED_DIRT);
        LayeredMaterials.registerSlab(Blocks.STONE_SLAB, LAYERED_STONE);
        LayeredMaterials.registerSlab(Blocks.COBBLESTONE_SLAB, LAYERED_COBBLESTONE);
        LayeredMaterials.registerSlab(Blocks.SMOOTH_STONE_SLAB, LAYERED_SMOOTH_STONE);
        LayeredMaterials.registerSlab(Blocks.COBBLED_DEEPSLATE_SLAB, LAYERED_COBBLED_DEEPSLATE);
        LayeredMaterials.registerSlab(Blocks.MOSSY_COBBLESTONE_SLAB, LayeredSlopesMod.LAYERED_MOSSY_COBBLESTONE);
        LayeredMaterials.joinGroup("soil", LAYERED_DIRT);
        LayeredMaterials.joinGroup("soil", LAYERED_GRASS);
        LayeredMaterials.joinGroup("soil", LAYERED_COARSE_DIRT);
        LayeredMaterials.joinGroup("soil", LAYERED_PODZOL);
        LayeredMaterials.joinGroup("soil", LAYERED_MYCELIUM);
        // Erosion disturbance settles grass as dirt instead of keeping a grass top
        // (see Smoothing's disturb flag); manual grading above is unaffected.
        LayeredMaterials.disturbsTo(LAYERED_GRASS, LAYERED_DIRT);
    }

    public LayeredSlopeGradingMod(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.SERVER, VanillaImmersionConfig.SPEC, VanillaImmersionConfig.FILE_NAME);
        modEventBus.addListener(this::commonSetup);
        if (HOOK_REGISTRATIONS.incrementAndGet() != 1) {
            LOGGER.error("Layered Block Vanilla Immersion: grading hooks were already registered; refusing to register them twice");
            return;
        }
        NeoForge.EVENT_BUS.addListener(GradingTool::onRightClickBlock);
        String version = modContainer.getModInfo().getVersion().toString();
        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, event -> logSwitches(version));
    }

    /**
     * One line per server start with the effective state of both features and the values it came
     * from, once the world's SERVER configs are loaded. Read-only: it changes no setting. CI's
     * existing-world upgrade check reads it to prove what an upgraded world actually does.
     */
    private static void logSwitches(String version) {
        LOGGER.info("Layered Block Vanilla Immersion {}: grading={} (grading={}), dynamicPaths={} (dynamicPaths={}, erosionEnabled={})",
                version,
                VanillaImmersionConfig.gradingActive() ? "on" : "off",
                VanillaImmersionConfig.GRADING.get(),
                VanillaImmersionConfig.dynamicPathsActive() ? "on" : "off",
                VanillaImmersionConfig.DYNAMIC_PATHS.get(),
                DynamicPathsConfig.EROSION_ENABLED.get());
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        LOGGER.info("Layered Slope Grading scaffold loaded");
    }
}
