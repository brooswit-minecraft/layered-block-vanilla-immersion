package io.github.brooswitminecraft.layeredslopegrading;

import io.github.brooswitminecraft.layeredslopedynamicpaths.DynamicPathsConfig;
import io.github.brooswitminecraft.layeredslopedynamicpaths.LayeredSlopeDynamicPathsMod;
import io.github.brooswitminecraft.layeredslopes.LayeredBlock;
import io.github.brooswitminecraft.layeredslopes.LayeredSlopesMod;

import java.util.List;
import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Layered Block Vanilla Immersion acceptance: Grading and Dynamic Paths ship as two mod entries
 * in one jar, each hook is registered exactly once, the two switches are independent and combine
 * with Dynamic Paths' existing {@code erosionEnabled} key, the legacy config keys are unchanged,
 * and the {@link Smoothing} service other mods depend on keeps working with grading switched off.
 *
 * <p>Each test that changes a config value restores it in {@code finally} within the same
 * synchronous test body, so no other GameTest ever observes a changed value (GameTest functions
 * run one at a time on the server thread).
 */
@GameTestHolder(LayeredSlopeGradingMod.MODID)
@PrefixGameTestTemplate(false)
public final class VanillaImmersionGameTests {
    private VanillaImmersionGameTests() {}

    @GameTest(template = "flat_platform")
    public static void bothModEntriesLoadFromThisOneJarWithOneVersion(GameTestHelper helper) {
        Optional<? extends ModContainer> grading = ModList.get().getModContainerById(LayeredSlopeGradingMod.MODID);
        Optional<? extends ModContainer> paths = ModList.get().getModContainerById(LayeredSlopeDynamicPathsMod.MODID);
        helper.assertTrue(grading.isPresent(), "the layeredslopegrading entry must be loaded");
        helper.assertTrue(paths.isPresent(), "the layeredslopedynamicpaths entry must be loaded");
        helper.assertTrue(grading.get().getModInfo().getOwningFile() == paths.get().getModInfo().getOwningFile(),
                "both mod entries must come from the same jar (Layered Block Vanilla Immersion), not two installs");
        helper.assertTrue(grading.get().getModInfo().getVersion().equals(paths.get().getModInfo().getVersion()),
                "both mod entries must carry the jar's one version");
        helper.succeed();
    }

    @GameTest(template = "flat_platform")
    public static void eachModEntryRegistersItsHooksExactlyOnce(GameTestHelper helper) {
        helper.assertTrue(LayeredSlopeGradingMod.HOOK_REGISTRATIONS.get() == 1,
                "grading hooks must be registered exactly once, got " + LayeredSlopeGradingMod.HOOK_REGISTRATIONS.get());
        helper.assertTrue(LayeredSlopeDynamicPathsMod.HOOK_REGISTRATIONS.get() == 1,
                "Dynamic Paths hooks must be registered exactly once, got " + LayeredSlopeDynamicPathsMod.HOOK_REGISTRATIONS.get());
        helper.succeed();
    }

    /** All four switch combinations, each with Dynamic Paths' legacy erosionEnabled both on and off. */
    @GameTest(template = "flat_platform")
    public static void switchCombinationsDriveTheEffectiveGatesIndependently(GameTestHelper helper) {
        boolean savedGrading = VanillaImmersionConfig.GRADING.get();
        boolean savedPaths = VanillaImmersionConfig.DYNAMIC_PATHS.get();
        boolean savedErosion = DynamicPathsConfig.EROSION_ENABLED.get();
        try {
            boolean[] values = {true, false};
            for (boolean grading : values) {
                for (boolean dynamicPaths : values) {
                    for (boolean erosionEnabled : values) {
                        VanillaImmersionConfig.GRADING.set(grading);
                        VanillaImmersionConfig.DYNAMIC_PATHS.set(dynamicPaths);
                        DynamicPathsConfig.EROSION_ENABLED.set(erosionEnabled);
                        String combo = "grading=" + grading + " dynamicPaths=" + dynamicPaths + " erosionEnabled=" + erosionEnabled;
                        helper.assertTrue(VanillaImmersionConfig.gradingActive() == grading, "gradingActive wrong for " + combo);
                        helper.assertTrue(VanillaImmersionConfig.dynamicPathsActive() == (dynamicPaths && erosionEnabled),
                                "dynamicPathsActive wrong for " + combo);
                    }
                }
            }
        } finally {
            VanillaImmersionConfig.GRADING.set(savedGrading);
            VanillaImmersionConfig.DYNAMIC_PATHS.set(savedPaths);
            DynamicPathsConfig.EROSION_ENABLED.set(savedErosion);
        }
        helper.succeed();
    }

    /** grading=false (dynamicPaths left on): pickaxe and shovel clicks fall through to vanilla. */
    @GameTest(template = "flat_platform")
    public static void gradingOffLeavesPickaxeAndShovelClicksToVanilla(GameTestHelper helper) {
        boolean savedGrading = VanillaImmersionConfig.GRADING.get();
        boolean savedPaths = VanillaImmersionConfig.DYNAMIC_PATHS.get();
        try {
            VanillaImmersionConfig.GRADING.set(false);
            VanillaImmersionConfig.DYNAMIC_PATHS.set(true);

            BlockPos pullSource = new BlockPos(1, 2, 1);
            BlockPos pullEast = pullSource.relative(Direction.EAST);
            helper.setBlock(pullSource, Blocks.DIRT.defaultBlockState());
            helper.setBlock(pullSource.above(), Blocks.AIR.defaultBlockState());
            helper.setBlock(pullEast, Blocks.AIR.defaultBlockState());
            helper.setBlock(pullEast.below(), Blocks.STONE.defaultBlockState());
            ServerPlayer player = GradingToolInteractionGameTests.spawnSurvivalPlayer(helper, pullSource, 2.0, 0.0);
            ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
            player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
            player.gameMode.useItemOn(player, helper.getLevel(), pickaxe, InteractionHand.MAIN_HAND,
                    GradingToolInteractionGameTests.hitResult(helper, pullSource));
            helper.assertTrue(helper.getBlockState(pullSource).is(Blocks.DIRT), "grading off: a pickaxe click must not pull a layer");
            helper.assertTrue(helper.getBlockState(pullEast).isAir(), "grading off: nothing may arrive next to the clicked block");
            helper.assertTrue(pickaxe.getDamageValue() == 0, "grading off: a pickaxe click must not cost durability");

            ItemStack shovel = new ItemStack(Items.DIAMOND_SHOVEL);
            player.setItemInHand(InteractionHand.MAIN_HAND, shovel);
            player.gameMode.useItemOn(player, helper.getLevel(), shovel, InteractionHand.MAIN_HAND,
                    GradingToolInteractionGameTests.hitResult(helper, pullSource));
            helper.assertTrue(helper.getBlockState(pullSource).is(Blocks.DIRT_PATH),
                    "grading off: a shovel click must run vanilla path conversion, got " + helper.getBlockState(pullSource));
        } finally {
            VanillaImmersionConfig.GRADING.set(savedGrading);
            VanillaImmersionConfig.DYNAMIC_PATHS.set(savedPaths);
        }
        helper.succeed();
    }

    /** grading=true, dynamicPaths=false: the grading tool still works with Dynamic Paths off. */
    @GameTest(template = "flat_platform")
    public static void gradingOnWithDynamicPathsOffStillGrades(GameTestHelper helper) {
        boolean savedGrading = VanillaImmersionConfig.GRADING.get();
        boolean savedPaths = VanillaImmersionConfig.DYNAMIC_PATHS.get();
        try {
            VanillaImmersionConfig.GRADING.set(true);
            VanillaImmersionConfig.DYNAMIC_PATHS.set(false);

            BlockPos source = new BlockPos(1, 2, 1);
            BlockPos east = source.relative(Direction.EAST);
            helper.setBlock(source, Blocks.DIRT.defaultBlockState());
            helper.setBlock(east, Blocks.AIR.defaultBlockState());
            helper.setBlock(east.below(), Blocks.STONE.defaultBlockState());
            ServerPlayer player = GradingToolInteractionGameTests.spawnSurvivalPlayer(helper, source, 2.0, 0.0);
            ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
            player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
            player.gameMode.useItemOn(player, helper.getLevel(), pickaxe, InteractionHand.MAIN_HAND,
                    GradingToolInteractionGameTests.hitResult(helper, source));

            BlockState sourceState = helper.getBlockState(source);
            BlockState eastState = helper.getBlockState(east);
            helper.assertTrue(sourceState.getBlock() == LayeredSlopesMod.LAYERED_DIRT.get()
                    && sourceState.getValue(LayeredBlock.LAYERS) == 15, "the pull must still move one layer out of the source");
            helper.assertTrue(eastState.getBlock() == LayeredSlopesMod.LAYERED_DIRT.get()
                    && eastState.getValue(LayeredBlock.LAYERS) == 1, "the pull must still land one layer next door");
        } finally {
            VanillaImmersionConfig.GRADING.set(savedGrading);
            VanillaImmersionConfig.DYNAMIC_PATHS.set(savedPaths);
        }
        helper.succeed();
    }

    /**
     * Dependents (Dynamic Terrain, Layered Slopes Dynamic Immersive Vehicles) call Smoothing
     * directly: it must keep working, and LayeredMaterials must stay populated, with grading off.
     */
    @GameTest(template = "flat_platform")
    public static void smoothingServiceStillWorksWithGradingOff(GameTestHelper helper) {
        boolean savedGrading = VanillaImmersionConfig.GRADING.get();
        try {
            VanillaImmersionConfig.GRADING.set(false);

            helper.assertTrue(LayeredMaterials.layeredFor(Blocks.DIRT) == LayeredSlopesMod.LAYERED_DIRT.get(),
                    "LayeredMaterials must stay populated with grading off");
            BlockPos source = new BlockPos(1, 2, 1);
            BlockPos east = source.relative(Direction.EAST);
            helper.setBlock(source, Blocks.DIRT.defaultBlockState());
            helper.setBlock(east, Blocks.AIR.defaultBlockState());
            helper.setBlock(east.below(), Blocks.STONE.defaultBlockState());
            BlockPos absolute = helper.absolutePos(source);

            helper.assertTrue(Smoothing.isGradingSource(helper.getLevel(), absolute), "isGradingSource must not depend on the grading switch");
            helper.assertTrue(Smoothing.canSmooth(helper.getLevel(), absolute, Direction.EAST), "canSmooth must not depend on the grading switch");
            helper.assertTrue(Smoothing.smooth(helper.getLevel(), absolute, Direction.EAST, true),
                    "smooth(..., disturb=true), the call erosion consumers make, must still move a layer with grading off");
            helper.assertTrue(helper.getBlockState(source).getValue(LayeredBlock.LAYERS) == 15, "source should have lost exactly one layer");
            helper.assertTrue(helper.getBlockState(east).getValue(LayeredBlock.LAYERS) == 1, "destination should have gained exactly one layer");
        } finally {
            VanillaImmersionConfig.GRADING.set(savedGrading);
        }
        helper.succeed();
    }

    /** Existing config files keep working: Dynamic Paths' keys are unchanged; the new switches default on. */
    @GameTest(template = "flat_platform")
    public static void legacyConfigKeysAreUnchangedAndNewSwitchesDefaultOn(GameTestHelper helper) {
        assertPath(helper, DynamicPathsConfig.EROSION_ENABLED, List.of("erosionEnabled"));
        assertPath(helper, DynamicPathsConfig.WALK_EROSION, List.of("walkErosion"));
        assertPath(helper, DynamicPathsConfig.LANDING_EROSION, List.of("landingErosion"));
        assertPath(helper, DynamicPathsConfig.WALK_BASE_CHANCE, List.of("walk", "walkBaseChance"));
        assertPath(helper, DynamicPathsConfig.WALK_MAX_CHANCE, List.of("walk", "walkMaxChance"));
        assertPath(helper, DynamicPathsConfig.LANDING_BASE_CHANCE, List.of("landing", "landingBaseChance"));
        assertPath(helper, DynamicPathsConfig.LANDING_MAX_CHANCE, List.of("landing", "landingMaxChance"));
        assertPath(helper, VanillaImmersionConfig.GRADING, List.of("grading"));
        assertPath(helper, VanillaImmersionConfig.DYNAMIC_PATHS, List.of("dynamicPaths"));

        helper.assertTrue(VanillaImmersionConfig.FILE_NAME.equals("layeredblockvanillaimmersion-server.toml"),
                "the switches file name is part of the documented upgrade steps");
        helper.assertTrue(VanillaImmersionConfig.GRADING.getDefault(), "grading must default on");
        helper.assertTrue(VanillaImmersionConfig.DYNAMIC_PATHS.getDefault(), "dynamicPaths must default on");
        helper.assertTrue(DynamicPathsConfig.EROSION_ENABLED.getDefault(), "erosionEnabled must default on for files this jar writes");
        helper.assertTrue(DynamicPathsConfig.WALK_EROSION.getDefault() && DynamicPathsConfig.LANDING_EROSION.getDefault(),
                "walkErosion/landingErosion defaults are unchanged (true)");
        helper.succeed();
    }

    private static void assertPath(GameTestHelper helper, ModConfigSpec.ConfigValue<?> value, List<String> expected) {
        helper.assertTrue(value.getPath().equals(expected), "config key moved: expected " + expected + ", got " + value.getPath());
    }
}
