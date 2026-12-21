package io.github.forgestove.create_schematic_fix.foundation.mixin.common;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity;
import com.simibubi.create.foundation.utility.BlockHelper;
import io.github.forgestove.create_schematic_fix.CSF;
import io.github.forgestove.create_schematic_fix.foundation.util.ChainConveyorUtil;
import io.github.forgestove.create_schematic_fix.foundation.util.SchematicPlacementContext;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashSet;
@Mixin(BlockHelper.class)
public abstract class BlockHelperSchematicContextMixin {
	@WrapOperation(
		method = "placeSchematicBlock", at = @At(
		value = "INVOKE",
		target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"
	)
	)
	private static boolean trackSchematicPlacement(Level world, BlockPos pos, BlockState state, int flags, Operation<Boolean> original) {
		var oldConnections = world.isClientSide || !CSF.serverConfig.fix.chainConveyorFix
			? null
			: world.getBlockEntity(pos) instanceof ChainConveyorBlockEntity old ? new HashSet<>(old.connections) : null;
		boolean placed;
		try (var ignored = SchematicPlacementContext.enter(world, pos)) {
			placed = original.call(world, pos, state, flags);
		}
		if (oldConnections != null && !oldConnections.isEmpty()) for (var offset : oldConnections)
			if (world.getBlockEntity(pos.offset(offset)) instanceof ChainConveyorBlockEntity other) other.removeConnectionTo(pos);
		return placed;
	}
	@Inject(method = "placeSchematicBlock", at = @At("RETURN"))
	private static void finishChainConveyorPlacement(
		Level world,
		BlockState state,
		BlockPos target,
		ItemStack stack,
		CompoundTag data,
		CallbackInfo ci
	) {
		if (world.isClientSide || !CSF.serverConfig.fix.chainConveyorFix) return;
		if (!(world.getBlockEntity(target) instanceof ChainConveyorBlockEntity conveyor)) return;
		ChainConveyorUtil.unmarkSchematicPending(world, target);
		ChainConveyorUtil.restoreReciprocalConnections(conveyor, world, data);
		ChainConveyorUtil.removeInvalidConnections(conveyor, world);
		conveyor.checkInvalid = false;
		conveyor.notifyUpdate();
	}
}
