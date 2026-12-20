package io.github.brooswitminecraft.layeredslopegrading;

/**
 * The pure on/off decision for Layered Block Vanilla Immersion's two features, kept free of any
 * Minecraft/NeoForge type so it is unit-testable on its own ({@code VanillaImmersionSwitchesTest}).
 * {@link VanillaImmersionConfig} feeds it the live config values.
 *
 * <p>Each feature is effective only when its new switch in {@code
 * layeredblockvanillaimmersion-server.toml} is on AND every master toggle its former standalone
 * mod already had is on, so a value an operator already wrote into an old config file is never
 * overridden by the new switches:
 * <ul>
 *   <li>Grading: Layered Slope Grading never had a config file or master toggle, so only the new
 *       {@code grading} switch decides.</li>
 *   <li>Dynamic Paths: the new {@code dynamicPaths} switch AND the existing {@code erosionEnabled}
 *       key in {@code layeredslopedynamicpaths-server.toml}. Its per-source {@code walkErosion} /
 *       {@code landingErosion} keys keep gating each source exactly as before.</li>
 * </ul>
 */
public final class VanillaImmersionSwitches {
    private VanillaImmersionSwitches() {}

    /** Whether the manual grading tool (pickaxe pull / shovel push) handles right-clicks. */
    public static boolean gradingEffective(boolean gradingSwitch) {
        return gradingSwitch;
    }

    /** Whether Dynamic Paths' walking/landing erosion runs at all (before its per-source keys). */
    public static boolean dynamicPathsEffective(boolean dynamicPathsSwitch, boolean legacyErosionEnabled) {
        return dynamicPathsSwitch && legacyErosionEnabled;
    }
}
