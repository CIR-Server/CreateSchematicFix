package io.github.forgestove.create_schematic_fix.foundation.mixin.fix.piston;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.foundation.utility.BlockHelper;
import io.github.forgestove.create_schematic_fix.CSF;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.PistonType;
import net.minecraft.world.level.block.state.properties.Property;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(BlockHelper.class)
public abstract class PistonPlacementFixMixin {
	@WrapOperation(
		method = "placeSchematicBlock", at = @At(
		value = "INVOKE",
		target = "Lnet/minecraft/world/level/block/state/BlockState;setValue(Lnet/minecraft/world/level/block/state/properties/Property;Ljava/lang/Comparable;)Ljava/lang/Object;"
	)
	)
	private static <T extends Comparable<T>> Object keepExtendedPiston(
		BlockState state,
		Property<T> property,
		T value,
		Operation<Object> original
	) {
		if (CSF.serverConfig.fix.pistonFix
			&& property == BlockStateProperties.EXTENDED
			&& state.getBlock() instanceof PistonBaseBlock
			&& state.getValue(BlockStateProperties.EXTENDED)) return state;
		return original.call(state, property, value);
	}
	@WrapOperation(
		method = "placeSchematicBlock", at = @At(
		value = "INVOKE",
		target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"
	)
	)
	private static boolean placePiston(Level world, BlockPos target, BlockState state, int flags, Operation<Boolean> original) {
		if (!CSF.serverConfig.fix.pistonFix || world.isClientSide) return original.call(world, target, state, flags);
		if (state.getBlock() instanceof PistonHeadBlock) return csf$placeWholePiston(world, target, state, flags, original);
		if (!(state.getBlock() instanceof PistonBaseBlock) || !state.getValue(PistonBaseBlock.EXTENDED))
			return original.call(world, target, state, flags);
		var retracted = state.setValue(PistonBaseBlock.EXTENDED, false);
		var facing = state.getValue(PistonBaseBlock.FACING);
		if (csf$isPowered(world, target, facing)) return original.call(world, target, retracted, flags);
		original.call(world, target, retracted, flags);
		return original.call(world, target, state, flags);
	}
	@Unique
	private static boolean csf$placeWholePiston(
		Level world,
		BlockPos headPos,
		BlockState headState,
		int flags,
		Operation<Boolean> original
	) {
		var facing = headState.getValue(PistonHeadBlock.FACING);
		var basePos = headPos.relative(facing.getOpposite());
		var baseBlock = headState.getValue(PistonHeadBlock.TYPE) == PistonType.STICKY ? Blocks.STICKY_PISTON : Blocks.PISTON;
		var extended = baseBlock.defaultBlockState().setValue(PistonBaseBlock.FACING, facing).setValue(PistonBaseBlock.EXTENDED, true);
		var retracted = extended.setValue(PistonBaseBlock.EXTENDED, false);
		if (csf$isPowered(world, basePos, facing)) return original.call(world, basePos, retracted, flags);
		original.call(world, basePos, retracted, flags);
		original.call(world, basePos, extended, flags);
		return original.call(world, headPos, headState, flags);
	}
	@WrapOperation(
		method = "placeSchematicBlock", at = @At(
		value = "INVOKE",
		target = "Lnet/minecraft/world/level/block/Block;setPlacedBy(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)V"
	)
	)
	private static void skipPistonPlacedBy(
		Block block,
		Level world,
		BlockPos target,
		BlockState state,
		LivingEntity placer,
		ItemStack stack,
		Operation<Void> original
	) {
		if (CSF.serverConfig.fix.pistonFix && state.getBlock() instanceof PistonBaseBlock && state.getValue(PistonBaseBlock.EXTENDED))
			return;
		original.call(block, world, target, state, placer, stack);
	}
	@Unique
	private static boolean csf$isPowered(Level level, BlockPos pos, Direction facing) {
		for (var direction : Direction.values())
			if (direction != facing && level.hasSignal(pos.relative(direction), direction)) return true;
		if (level.hasSignal(pos, Direction.DOWN)) return true;
		var above = pos.above();
		for (var direction : Direction.values())
			if (direction != Direction.DOWN && level.hasSignal(above.relative(direction), direction)) return true;
		return false;
	}
}
