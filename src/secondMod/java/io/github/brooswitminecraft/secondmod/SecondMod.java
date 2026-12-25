package io.github.brooswitminecraft.secondmod;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.logging.LogUtils;

import io.github.brooswitminecraft.layeredslopegrading.LayeredMaterials;
import io.github.brooswitminecraft.layeredslopes.GravityLayeredBlock;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Another mod with its own ground, for scripts/check_second_mod.py. What footsteps and the grading
 * tools may do with each block is said by the JSON files beside it, and for cinder also from code.
 */
@Mod(SecondMod.MODID)
public final class SecondMod {
    static final String MODID = "secondmod";

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    private static final Map<String, DeferredBlock<Block>> FULL = new HashMap<>();
    private static final Map<String, DeferredBlock<GravityLayeredBlock>> LAYERED = new HashMap<>();

    static {
        for (String material : List.of("ash", "slag", "dust", "clinker", "cinder")) {
            FULL.put(material, BLOCKS.registerSimpleBlock(material + "_block",
                    BlockBehaviour.Properties.ofFullCopy(Blocks.STONE)));
            LAYERED.put(material, BLOCKS.registerBlock("layered_" + material, GravityLayeredBlock::new,
                    BlockBehaviour.Properties.ofFullCopy(Blocks.STONE).noOcclusion()));
        }
    }

    public SecondMod(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        modEventBus.addListener(SecondMod::commonSetup);
    }

    private static void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            // The data pairs cinder with its own layers. Code says ash layers, and code wins.
            LayeredMaterials.register(FULL.get("cinder").get(), LAYERED.get("ash"));
            LogUtils.getLogger().info("Second mod before a world: ash={}, cinder={}",
                    LayeredMaterials.layeredFor(FULL.get("ash").get()),
                    LayeredMaterials.layeredFor(FULL.get("cinder").get()));
        });
    }
}
