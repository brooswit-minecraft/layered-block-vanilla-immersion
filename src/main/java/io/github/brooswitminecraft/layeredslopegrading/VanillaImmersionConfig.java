package io.github.brooswitminecraft.layeredslopegrading;

import io.github.brooswitminecraft.layeredslopedynamicpaths.DynamicPathsConfig;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Layered Block Vanilla Immersion's own switches, in their own SERVER config file
 * {@value #FILE_NAME}, registered by the primary mod entry ({@link LayeredSlopeGradingMod}). Both
 * default on. The two former standalone mods' config files are untouched: Dynamic Paths keeps
 * {@code layeredslopedynamicpaths-server.toml} with all its keys and values, and nothing here
 * rewrites them. See {@link VanillaImmersionSwitches} for how the switches combine with them.
 *
 * <p>The {@link Smoothing} service (and {@link LayeredMaterials}, {@link
 * SmoothingAuthorizationEvent} and the {@code /dtsmooth} debug command) is deliberately NOT gated
 * by {@code grading}: other mods (Dynamic Terrain, Layered Slopes Dynamic Immersive Vehicles) call
 * it directly and must keep working when the player-facing grading tool is switched off.
 */
public final class VanillaImmersionConfig {
    public static final String FILE_NAME = "layeredblockvanillaimmersion-server.toml";

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue GRADING;
    public static final ModConfigSpec.BooleanValue DYNAMIC_PATHS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        GRADING = builder
                .comment("Grading: right-click terrain with a pickaxe to pull one layer toward you, or with a shovel to push",
                        "one layer away. When false, pickaxes and shovels behave as in vanilla. Other mods that use",
                        "this mod's Smoothing service keep working either way.")
                .define("grading", true);
        DYNAMIC_PATHS = builder
                .comment("Dynamic Paths: walking and landing players and mobs slowly wear the ground into paths.",
                        "Only runs if erosionEnabled in layeredslopedynamicpaths-server.toml is also true; that file",
                        "and its walkErosion/landingErosion/tuning keys work exactly as before.")
                .define("dynamicPaths", true);
        SPEC = builder.build();
    }

    private VanillaImmersionConfig() {}

    /**
     * Effective grading switch. Safe on both sides of the connection: GradingTool runs on the
     * client too (to cancel the click locally). SERVER configs are synced to clients on join, so a
     * connected client sees the server's value; if the spec is not loaded (no world), the default
     * is used instead of throwing.
     */
    public static boolean gradingActive() {
        return VanillaImmersionSwitches.gradingEffective(valueOrDefault(SPEC, GRADING));
    }

    /** Effective Dynamic Paths switch: {@code dynamicPaths} AND Dynamic Paths' existing {@code erosionEnabled}. */
    public static boolean dynamicPathsActive() {
        return VanillaImmersionSwitches.dynamicPathsEffective(valueOrDefault(SPEC, DYNAMIC_PATHS),
                valueOrDefault(DynamicPathsConfig.SPEC, DynamicPathsConfig.EROSION_ENABLED));
    }

    private static boolean valueOrDefault(ModConfigSpec spec, ModConfigSpec.BooleanValue value) {
        return spec.isLoaded() ? value.get() : value.getDefault();
    }
}
