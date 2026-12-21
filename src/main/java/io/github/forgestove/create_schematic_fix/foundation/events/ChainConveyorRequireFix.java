package io.github.forgestove.create_schematic_fix.foundation.events;
import com.simibubi.create.AllBlockEntityTypes;
import com.simibubi.create.api.schematic.requirement.SchematicRequirementRegistries;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType;
import io.github.forgestove.create_schematic_fix.CSF;
import io.github.forgestove.create_schematic_fix.foundation.util.ChainConveyorUtil;
import io.github.forgestove.create_schematic_fix.foundation.util.Mods;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
public class ChainConveyorRequireFix {
	public static void register() {
		SchematicRequirementRegistries.BLOCK_ENTITIES.registerProvider(type -> type == AllBlockEntityTypes.CHAIN_CONVEYOR.get()
			? ChainConveyorRequireFix::getRequiredItems
			: null);
	}
	private static ItemRequirement getRequiredItems(BlockEntity be, BlockState state) {
		if (!CSF.serverConfig.fix.chainConveyorFix || !(be instanceof ChainConveyorBlockEntity conveyor)) return ItemRequirement.NONE;
		var phantom = ChainConveyorUtil.phantomConnections(conveyor);
		var base = be.getBlockPos();
		var normalCost = 0;
		var phantomCost = 0;
		for (var offset : ChainConveyorUtil.validConnections(conveyor.connections)) {
			if (ChainConveyorUtil.isSchematicPending(base.offset(offset))) continue;
			var cost = ChainConveyorBlockEntity.getChainCost(offset);
			if (phantom.contains(offset)) phantomCost += cost;
			else normalCost += cost;
		}
		if (normalCost <= 0 && phantomCost <= 0) return ItemRequirement.NONE;
		var phantomItem = phantomCost > 0 && Mods.fluidlogistics.isLoaded() ? Mods.fluidlogistics.getItem("phantom_chain") : Items.AIR;
		if (phantomItem == Items.AIR) {
			normalCost += phantomCost;
			phantomCost = 0;
		}
		var requirement = normalCost > 0 ? chains(Items.CHAIN, normalCost) : ItemRequirement.NONE;
		if (phantomCost > 0) return requirement.union(chains(phantomItem, phantomCost));
		return requirement;
	}
	private static ItemRequirement chains(Item item, int cost) {
		return new ItemRequirement(ItemUseType.CONSUME, new ItemStack(item, cost));
	}
}
