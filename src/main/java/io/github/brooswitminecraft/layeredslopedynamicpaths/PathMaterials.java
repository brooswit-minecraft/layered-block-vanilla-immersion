package io.github.brooswitminecraft.layeredslopedynamicpaths;

import io.github.brooswitminecraft.layeredslopes.LayerMath;
import io.github.brooswitminecraft.layeredslopes.LayeredBlock;
import io.github.brooswitminecraft.layeredslopes.LayeredMaterials;
import io.github.brooswitminecraft.layeredslopes.LayeredSlopesMod;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Which full blocks footsteps may wear down, and into what. Both are data, so another mod's ground
 * can join: the block tag {@link #ERODIBLE} says footsteps may touch a block, and Layered Blocks'
 * shared list ({@link LayeredMaterials#formOf}) says which layers it has. The list alone isn't enough:
 * mossy cobblestone, bricks and slime have layers too, and footsteps must not eat into what players
 * built with full blocks of them.
 *
 * <p>This is only about full blocks. Layers that are already there are ground whatever they are made of,
 * and {@link LayerErosion} wears any {@link LayeredBlock} down without asking here.
 */
final class PathMaterials {
    static final TagKey<Block> ERODIBLE = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(LayeredSlopeDynamicPathsMod.MODID, "erodible"));

    private PathMaterials() {}

    /**
     * The layered variant a full block converts into on first erosion, or null if footsteps leave it
     * alone. Footsteps disturb the ground, so grass wears into plain dirt layers.
     */
    static LayeredBlock layeredFor(Block base) {
        if (!base.defaultBlockState().is(ERODIBLE)) {
            return null;
        }
        // Rooted dirt has no layers of its own. The shared list can't say that it wears into dirt's,
        // because there every pair is one material.
        Block material = base == Blocks.ROOTED_DIRT ? Blocks.DIRT : base;
        LayeredBlock layered = LayeredMaterials.formOf(material.defaultBlockState())
                // Erosion takes one layer off a full block, so a lower block such as dirt path would grow.
                .filter(form -> form.layers() == LayerMath.MAX_LAYERS)
                .map(form -> form.block()).orElse(null);
        LayeredBlock disturbed = disturbedFrom(layered);
        return disturbed != null ? disturbed : layered;
    }

    /** What an already-layered block settles into once disturbed, or null if it is unaffected. */
    static LayeredBlock disturbedFrom(LayeredBlock block) {
        return block == LayeredSlopesMod.LAYERED_GRASS.get() ? LayeredSlopesMod.LAYERED_DIRT.get() : null;
    }
}
