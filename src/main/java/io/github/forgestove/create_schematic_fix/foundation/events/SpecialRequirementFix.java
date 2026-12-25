package io.github.forgestove.create_schematic_fix.foundation.events;
import com.simibubi.create.api.registry.SimpleRegistry.Provider;
import com.simibubi.create.api.schematic.requirement.SchematicRequirementRegistries;
import com.simibubi.create.api.schematic.requirement.SchematicRequirementRegistries.BlockRequirement;
import com.simibubi.create.api.schematic.requirement.SpecialBlockEntityItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType;
import io.github.forgestove.create_schematic_fix.CSF;
import io.github.forgestove.create_schematic_fix.foundation.util.CommonUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
public class SpecialRequirementFix {
	public static final TagKey<Block> SPECIAL_REQUIREMENT_ONLY = TagKey.create(
		Registries.BLOCK,
		CommonUtil.getRes(CSF.ID, "special_requirement_only")
	);
	public static void register() {
		Provider<Block, BlockRequirement> provider = Provider.forTag(
			SPECIAL_REQUIREMENT_ONLY,
			BuiltInRegistries.BLOCK::wrapAsHolder,
			SpecialRequirementFix::getRequiredItems
		);
		SchematicRequirementRegistries.BLOCKS.registerProvider(provider);
	}
	private static ItemRequirement getRequiredItems(BlockState state, BlockEntity be) {
		var fallback = fallbackRequirement(state);
		if (!CSF.serverConfig.fix.specialRequirementFix) return fallback;
		if (!(be instanceof SpecialBlockEntityItemRequirement)) return fallback;
		return ItemRequirement.NONE;
	}
	private static ItemRequirement fallbackRequirement(BlockState state) {
		Item item = state.getBlock().asItem();
		return item == Items.AIR ? ItemRequirement.INVALID : new ItemRequirement(ItemUseType.CONSUME, new ItemStack(item));
	}
}
