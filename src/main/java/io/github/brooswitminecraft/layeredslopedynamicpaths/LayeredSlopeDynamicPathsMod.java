package io.github.brooswitminecraft.layeredslopedynamicpaths;

import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Entry point for Layered Slope Dynamic Paths (MINECRAFT-512): mob/player footfall and landing
 * erosion of layered and layerable blocks, extracted from Dynamic Terrain's entity-movement
 * erosion. Requires Layered Blocks (blocks only); has no Dynamic Terrain, Dynamic Vehicles or DIV
 * dependency.
 *
 * <p>Layered Block Vanilla Immersion: this is now the second mod entry of the combined jar built
 * from brooswit-minecraft/layered-slope-grading (primary entry {@code layeredslopegrading}). The
 * mod id and its config file ({@code layeredslopedynamicpaths-server.toml}) are unchanged. Erosion
 * runs only while the {@code dynamicPaths} switch in {@code layeredblockvanillaimmersion-server.toml}
 * AND this mod's own {@code erosionEnabled} are both on.
 */
@Mod(LayeredSlopeDynamicPathsMod.MODID)
public class LayeredSlopeDynamicPathsMod {
    public static final String MODID = "layeredslopedynamicpaths";
    public static final Logger LOGGER = LogUtils.getLogger();

    /**
     * How many times the erosion tick hooks were registered; must end at exactly 1 (asserted by
     * {@code VanillaImmersionGameTests}). A second registration is refused rather than letting one
     * footfall erode twice.
     */
    public static final AtomicInteger HOOK_REGISTRATIONS = new AtomicInteger();

    public LayeredSlopeDynamicPathsMod(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.SERVER, DynamicPathsConfig.SPEC);
        if (HOOK_REGISTRATIONS.incrementAndGet() != 1) {
            LOGGER.error("Layered Block Vanilla Immersion: Dynamic Paths hooks were already registered; refusing to register them twice");
            return;
        }
        NeoForge.EVENT_BUS.addListener(LandingErosion::onPreTick);
        // Landing's Post listener is registered before walking's (MINECRAFT-512 self-review,
        // FootfallDedup): NeoForge's event bus dispatches same-event listeners in registration
        // order, so a real landing impact always claims an entity's contact before a merely-
        // coincidental walking-cadence sample on the same tick could.
        NeoForge.EVENT_BUS.addListener(LandingErosion::onPostTick);
        NeoForge.EVENT_BUS.addListener(WalkErosion::onServerTick);
        LOGGER.info("Layered Slope Dynamic Paths loaded");
    }
}
