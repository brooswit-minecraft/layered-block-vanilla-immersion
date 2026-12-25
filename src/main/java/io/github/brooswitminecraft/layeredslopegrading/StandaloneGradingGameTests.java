package io.github.brooswitminecraft.layeredslopegrading;

import io.github.brooswitminecraft.layeredslopes.LayeredBlock;
import io.github.brooswitminecraft.layeredslopes.LayeredSlopesMod;

import java.util.HashMap;

import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * MINECRAFT-511 standalone acceptance evidence (Jira comments 52878/52881 on this ticket): this
 * mod must resolve ordinary vanilla-block grading with Layered Blocks alone -- {@code ci.yml}'s
 * "Run GameTests" step boots {@code ./gradlew runGameTestServer} with ONLY this mod and
 * layered-slopes installed, Dynamic Terrain never on the classpath at all. The run succeeding is
 * itself standalone-load evidence; the tests below additionally prove the real production seam
 * this ticket's correction was about -- that {@link LayeredMaterials}'s registration, now owned
 * by {@link LayeredSlopeGradingMod}'s own static init rather than Dynamic Terrain's, actually
 * resolves a plain vanilla block to its layered form and grades it through {@link Smoothing},
 * not just a coinstalled-with-DT scenario.
 */
@GameTestHolder(LayeredSlopeGradingMod.MODID)
@PrefixGameTestTemplate(false)
public final class StandaloneGradingGameTests {
    private StandaloneGradingGameTests() {}

    /**
     * Without Dynamic Terrain anywhere on the classpath, LayeredMaterials.layeredFor(DIRT) must
     * still resolve to Layered Blocks' real registered block: proof LayeredSlopeGradingMod's own
     * static init -- not a copy living in some other, absent mod -- populated the registry.
     */
    @GameTest(template = "flat_platform")
    public static void layeredMaterialsResolvesVanillaDirtStandalone(GameTestHelper helper) {
        helper.assertTrue(LayeredMaterials.layeredFor(Blocks.DIRT) == LayeredSlopesMod.LAYERED_DIRT.get(),
                "LayeredMaterials.layeredFor(DIRT) must resolve standalone, with no Dynamic Terrain installed");
        helper.assertTrue(LayeredMaterials.layeredForSlab(Blocks.STONE_SLAB) == LayeredSlopesMod.LAYERED_STONE.get(),
                "LayeredMaterials.layeredForSlab(STONE_SLAB) must resolve standalone, with no Dynamic Terrain installed");
        onlyListedBlocksGrade(helper);
        helper.succeed();
    }

    /** Every block the tool grades, by the name it shares with its layers. Two more don't share one: see the test. */
    private static final String GRADEABLE = "dirt_path mossy_cobblestone "
            + "dirt sand gravel stone cobblestone smooth_stone deepslate cobbled_deepslate terracotta "
            + "red_terracotta orange_terracotta yellow_terracotta brown_terracotta white_terracotta "
            + "light_gray_terracotta magenta_terracotta light_blue_terracotta lime_terracotta pink_terracotta "
            + "gray_terracotta cyan_terracotta purple_terracotta blue_terracotta green_terracotta "
            + "black_terracotta red_sand ice packed_ice snow_block coarse_dirt podzol mycelium mud clay "
            + "sandstone red_sandstone tuff andesite granite diorite netherrack blackstone";

    /**
     * Looks at every block in the game. The blocks the tool works on, and what each becomes, are data (this
     * mod's tag and Layered Blocks' shared list), so a stray entry in either would show up here.
     */
    private static void onlyListedBlocksGrade(GameTestHelper helper) {
        var expected = new HashMap<Block, Block>();
        for (String name : GRADEABLE.split(" ")) {
            expected.put(block("minecraft", name), block(LayeredSlopesMod.LEGACY_NAMESPACE, "layered_" + name));
        }
        expected.put(Blocks.GRASS_BLOCK, LayeredSlopesMod.LAYERED_GRASS.get());
        expected.put(Blocks.ROOTED_DIRT, LayeredSlopesMod.LAYERED_DIRT.get());
        for (Block block : BuiltInRegistries.BLOCK) {
            Block graded = LayeredMaterials.layeredFor(block);
            helper.assertTrue(graded == expected.get(block), block + " must grade into " + expected.get(block) + ", not " + graded);
            if (graded != null) {
                int layers = LayeredMaterials.layersIn(block.defaultBlockState());
                helper.assertTrue(layers == (block == Blocks.DIRT_PATH ? 15 : 16), block + " counts as " + layers + " layers");
            }
        }
    }

    private static Block block(String namespace, String name) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath(namespace, name))
                .orElseThrow(() -> new IllegalStateException("no block " + namespace + ":" + name));
    }

    /**
     * End-to-end real grade: a plain vanilla DIRT block (not a pre-placed LayeredBlock) actually
     * grades into its neighbour through Smoothing.smooth(), the same path GradingTool's
     * right-click interaction drives. This exercises registration, not just the pure SmoothRules
     * decision already covered by SmoothRulesTest.
     */
    @GameTest(template = "flat_platform")
    public static void realVanillaDirtBlockGradesIntoNeighbourStandalone(GameTestHelper helper) {
        BlockPos sourcePos = new BlockPos(1, 2, 1);
        BlockPos destPos = sourcePos.relative(Direction.EAST);
        BlockPos supportPos = destPos.below();

        helper.setBlock(sourcePos, Blocks.DIRT.defaultBlockState());
        helper.setBlock(destPos, Blocks.AIR.defaultBlockState());
        helper.setBlock(supportPos, Blocks.STONE.defaultBlockState());

        boolean moved = Smoothing.smooth(helper.getLevel(), helper.absolutePos(sourcePos), Direction.EAST);
        helper.assertTrue(moved, "a plain vanilla DIRT block must grade through Smoothing with no Dynamic Terrain installed");

        BlockState source = helper.getBlockState(sourcePos);
        BlockState dest = helper.getBlockState(destPos);
        helper.assertTrue(source.getBlock() == LayeredSlopesMod.LAYERED_DIRT.get(),
                "the source cell must become Layered Slopes' real LAYERED_DIRT after grading");
        helper.assertTrue(dest.getBlock() == LayeredSlopesMod.LAYERED_DIRT.get(),
                "the destination cell must become Layered Slopes' real LAYERED_DIRT after grading");
        helper.assertTrue(source.getValue(LayeredBlock.LAYERS) == 15, "source should have lost exactly one layer");
        helper.assertTrue(dest.getValue(LayeredBlock.LAYERS) == 1, "destination should have gained exactly one layer");
        helper.succeed();
    }

    /**
     * MINECRAFT-569: vanilla dirt path is not a full block -- it starts at 15/16, not 16/16 like
     * ordinary registered bases (MINECRAFT-511's realVanillaDirtBlockGradesIntoNeighbourStandalone
     * above). This proves Smoothing's sourceInfo() correctly classifies that baseline via
     * LayeredBlock.floorLayerCount() rather than treating it as another full block, and that the
     * graded source keeps the real collision height a 14-layer floor implies.
     */
    @GameTest(template = "flat_platform")
    public static void realVanillaDirtPathGradesWithFifteenLayerBaselineStandalone(GameTestHelper helper) {
        helper.assertTrue(LayeredMaterials.layeredFor(Blocks.DIRT_PATH) == LayeredSlopesMod.LAYERED_DIRT_PATH.get(),
                "LayeredMaterials.layeredFor(DIRT_PATH) must resolve standalone, with no Dynamic Terrain installed");

        BlockPos sourcePos = new BlockPos(1, 2, 1);
        BlockPos destPos = sourcePos.relative(Direction.EAST);
        BlockPos supportPos = destPos.below();

        helper.setBlock(sourcePos, Blocks.DIRT_PATH.defaultBlockState());
        helper.setBlock(destPos, Blocks.AIR.defaultBlockState());
        helper.setBlock(supportPos, Blocks.STONE.defaultBlockState());

        boolean moved = Smoothing.smooth(helper.getLevel(), helper.absolutePos(sourcePos), Direction.EAST);
        helper.assertTrue(moved, "a plain vanilla DIRT_PATH block must grade through Smoothing with no Dynamic Terrain installed");

        BlockState source = helper.getBlockState(sourcePos);
        BlockState dest = helper.getBlockState(destPos);
        helper.assertTrue(source.getBlock() == LayeredSlopesMod.LAYERED_DIRT_PATH.get(),
                "the source cell must become the real LAYERED_DIRT_PATH after grading");
        helper.assertTrue(dest.getBlock() == LayeredSlopesMod.LAYERED_DIRT_PATH.get(),
                "the destination cell must become the real LAYERED_DIRT_PATH after grading");
        helper.assertTrue(source.getValue(LayeredBlock.LAYERS) == 14,
                "a path that started at 15/16 must lose its one graded layer down to 14, not 15 as a full block would");
        helper.assertTrue(dest.getValue(LayeredBlock.LAYERS) == 1, "destination should have gained exactly one layer");

        double collisionTop = source.getCollisionShape(helper.getLevel(), helper.absolutePos(sourcePos)).max(Direction.Axis.Y);
        helper.assertTrue(Math.abs(collisionTop - 14 / 16.0) < 1e-8,
                "graded path collision height must match its real 14-layer height, not a full block's");
        helper.succeed();
    }

    /**
     * MINECRAFT-569 / Wroosbit review 56325: the raise half of the required behavior. A vanilla
     * dirt path destination has room for one more layer (15/16, not a full 16/16 block), so
     * pushing a layer onto it must convert it to LAYERED_DIRT_PATH at 16, not reject the move as
     * BLOCKED the way an already-full vanilla base correctly does.
     */
    @GameTest(template = "flat_platform")
    public static void realVanillaDirtPathAcceptsARaisedLayerToSixteenStandalone(GameTestHelper helper) {
        BlockPos sourcePos = new BlockPos(1, 2, 1);
        BlockPos destPos = sourcePos.relative(Direction.EAST);

        helper.setBlock(sourcePos, Blocks.DIRT_PATH.defaultBlockState());
        helper.setBlock(destPos, Blocks.DIRT_PATH.defaultBlockState());

        boolean moved = Smoothing.smooth(helper.getLevel(), helper.absolutePos(sourcePos), Direction.EAST);
        helper.assertTrue(moved, "pushing a layer onto a 15/16 vanilla dirt path must succeed, not be rejected as BLOCKED");

        BlockState source = helper.getBlockState(sourcePos);
        BlockState dest = helper.getBlockState(destPos);
        helper.assertTrue(source.getBlock() == LayeredSlopesMod.LAYERED_DIRT_PATH.get() && source.getValue(LayeredBlock.LAYERS) == 14,
                "source must drop from 15 to layered 14, same as the lowering case");
        helper.assertTrue(dest.getBlock() == LayeredSlopesMod.LAYERED_DIRT_PATH.get() && dest.getValue(LayeredBlock.LAYERS) == 16,
                "a vanilla dirt path receiving a layer must become layered 16, not stay at 15 or get rejected");

        double destCollisionTop = dest.getCollisionShape(helper.getLevel(), helper.absolutePos(destPos)).max(Direction.Axis.Y);
        helper.assertTrue(Math.abs(destCollisionTop - 1.0) < 1e-8,
                "a raised-to-16 path's collision height must be a full block, matching 16/16");
        helper.succeed();
    }

    /**
     * MINECRAFT-569 / Wroosbit review 56325: the rejected/no-op case. Pushing into an already-full
     * block (not air, not a layered/vanilla-path destination with room) must leave the vanilla
     * dirt path completely untouched -- smooth() never mutates either side of a rejected move.
     */
    @GameTest(template = "flat_platform")
    public static void realVanillaDirtPathRejectedPushLeavesItUntouchedStandalone(GameTestHelper helper) {
        BlockPos sourcePos = new BlockPos(1, 2, 1);
        BlockPos destPos = sourcePos.relative(Direction.EAST);

        BlockState vanillaPath = Blocks.DIRT_PATH.defaultBlockState();
        helper.setBlock(sourcePos, vanillaPath);
        helper.setBlock(destPos, Blocks.STONE.defaultBlockState());

        boolean moved = Smoothing.smooth(helper.getLevel(), helper.absolutePos(sourcePos), Direction.EAST);
        helper.assertTrue(!moved, "pushing into an already-full, non-layered block must be rejected, not a surprise flatten-to-path");

        BlockState source = helper.getBlockState(sourcePos);
        helper.assertTrue(source.getBlock() == Blocks.DIRT_PATH && source == vanillaPath,
                "a rejected move must leave the vanilla dirt path completely untouched");
        helper.assertTrue(helper.getBlockState(destPos).getBlock() == Blocks.STONE, "a rejected move must not touch the destination either");
        helper.succeed();
    }

    /**
     * Podzol and mossy cobblestone (block and slab) grade into layers of their own material.
     * CI's gametests-pack-core job also runs this on a newer Layered Blocks, and checks the log line below.
     */
    @GameTest(template = "flat_platform")
    public static void podzolAndMossyCobblestoneGradeIntoTheirOwnLayers(GameTestHelper helper) {
        gradesInto(helper, Blocks.PODZOL.defaultBlockState(), LayeredSlopesMod.LAYERED_PODZOL.get(), 15);

        Block mossyLayer = LayeredSlopesMod.LAYERED_MOSSY_COBBLESTONE.get();
        BlockState mossy = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        BlockState slab = Blocks.MOSSY_COBBLESTONE_SLAB.defaultBlockState();
        helper.assertTrue(LayeredMaterials.layeredFor(Blocks.MOSSY_COBBLESTONE) == mossyLayer
                && LayeredMaterials.layeredForSlab(Blocks.MOSSY_COBBLESTONE_SLAB) == mossyLayer,
                "mossy cobblestone must map to Layered Blocks' own registered layer");
        gradesInto(helper, mossy, mossyLayer, 15);
        gradesInto(helper, slab, mossyLayer, 7);
        LogUtils.getLogger().info("Mossy cobblestone graded into {}", mossyLayer);
        isIgnored(helper, slab.setValue(BlockStateProperties.WATERLOGGED, true));
        helper.succeed();
    }

    private static final BlockPos SOURCE = new BlockPos(1, 2, 1);
    private static final BlockPos DESTINATION = SOURCE.relative(Direction.EAST);

    private static boolean smoothEast(GameTestHelper helper, BlockState source) {
        helper.setBlock(DESTINATION.below(), Blocks.STONE.defaultBlockState());
        helper.setBlock(DESTINATION, Blocks.AIR.defaultBlockState());
        helper.setBlock(SOURCE, source);
        return Smoothing.smooth(helper.getLevel(), helper.absolutePos(SOURCE), Direction.EAST);
    }

    private static void gradesInto(GameTestHelper helper, BlockState source, Block layered, int layersLeft) {
        helper.assertTrue(smoothEast(helper, source), source + " must grade");
        BlockState left = helper.getBlockState(SOURCE);
        BlockState moved = helper.getBlockState(DESTINATION);
        helper.assertTrue(left.is(layered) && left.getValue(LayeredBlock.LAYERS) == layersLeft,
                source + " must keep " + layersLeft + " layers of " + layered + ", got " + left);
        helper.assertTrue(moved.is(layered) && moved.getValue(LayeredBlock.LAYERS) == 1,
                source + " must give one layer of " + layered + ", got " + moved);
    }

    private static void isIgnored(GameTestHelper helper, BlockState source) {
        helper.assertFalse(smoothEast(helper, source), source + " must not grade");
        helper.assertTrue(helper.getBlockState(SOURCE) == source && helper.getBlockState(DESTINATION).isAir(),
                source + " must stay as it was");
    }
}
