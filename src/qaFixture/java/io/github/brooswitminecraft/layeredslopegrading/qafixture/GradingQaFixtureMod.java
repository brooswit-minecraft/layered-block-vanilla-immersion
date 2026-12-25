package io.github.brooswitminecraft.layeredslopegrading.qafixture;

import io.github.brooswitminecraft.layeredslopedynamicpaths.LayerErosion;
import io.github.brooswitminecraft.layeredslopegrading.Smoothing;
import io.github.brooswitminecraft.layeredslopegrading.VanillaImmersionConfig;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Test-only mod for QA and CI, never released. Adds two commands for operators.
 * {@code /dtsmooth <pos> <direction>} makes one {@link Smoothing#smooth} call with no tool, player or
 * {@code grading} switch involved. {@code /dtfootstep <pos>} makes the {@link LayerErosion#erode} call a
 * walking or landing entity ends in, certain to succeed, and only while Dynamic Paths is on.
 */
@Mod("layeredslopegrading_qa_fixture")
public final class GradingQaFixtureMod {
    public GradingQaFixtureMod() {
        NeoForge.EVENT_BUS.addListener(GradingQaFixtureMod::registerCommands);
    }

    private static void registerCommands(RegisterCommandsEvent event) {
        var root = Commands.literal("dtsmooth").requires(source -> source.hasPermission(2));
        var pos = Commands.argument("pos", BlockPosArgument.blockPos());
        for (Direction direction : Direction.values()) {
            pos.then(Commands.literal(direction.getName()).executes(context -> {
                BlockPos target = BlockPosArgument.getLoadedBlockPos(context, "pos");
                boolean moved = Smoothing.smooth(context.getSource().getLevel(), target, direction);
                context.getSource().sendSuccess(() -> Component.literal(
                        moved ? "Moved one layer " + direction.getName() : "Rejected: nothing moved"), true);
                return moved ? 1 : 0;
            }));
        }
        event.getDispatcher().register(root.then(pos));

        event.getDispatcher().register(Commands.literal("dtfootstep").requires(source -> source.hasPermission(2))
                .then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(context -> {
                    BlockPos target = BlockPosArgument.getLoadedBlockPos(context, "pos");
                    ServerLevel level = context.getSource().getLevel();
                    LayerErosion.Result result = LayerErosion.erode(level, target, 1.0, level.getRandom(),
                            VanillaImmersionConfig.dynamicPathsActive());
                    context.getSource().sendSuccess(() -> Component.literal("Footstep: " + result), true);
                    return 1;
                })));
    }
}
