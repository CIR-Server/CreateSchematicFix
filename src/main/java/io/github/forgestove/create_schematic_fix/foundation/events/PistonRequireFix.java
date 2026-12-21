package io.github.forgestove.create_schematic_fix.foundation.events;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.api.schematic.requirement.SchematicRequirementRegistries;
import com.simibubi.create.api.schematic.requirement.SchematicRequirementRegistries.BlockRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType;
import io.github.forgestove.create_schematic_fix.CSF;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.properties.PistonType;
public class PistonRequireFix {
	public static void register() {
		SchematicRequirementRegistries.BLOCKS.registerProvider(PistonRequireFix::getRequirement);
	}
	private static BlockRequirement getRequirement(Block block) {
		if (block == Blocks.PISTON_HEAD) return (state, be) -> {
			if (!CSF.serverConfig.fix.pistonFix) return ItemRequirement.INVALID;
			var sticky = state.getValue(PistonHeadBlock.TYPE) == PistonType.STICKY;
			return new ItemRequirement(ItemUseType.CONSUME, new ItemStack(sticky ? Items.STICKY_PISTON : Items.PISTON));
		};
		if (block == AllBlocks.MECHANICAL_PISTON_HEAD.get()) return (state, be) -> CSF.serverConfig.fix.mechanicalPistonFix ? new ItemRequirement(
			ItemUseType.CONSUME,
			new ItemStack(AllBlocks.PISTON_EXTENSION_POLE.get().asItem())
		) : ItemRequirement.INVALID;
		return null;
	}
}
