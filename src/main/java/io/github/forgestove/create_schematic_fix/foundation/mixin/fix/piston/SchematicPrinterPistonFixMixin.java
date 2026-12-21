package io.github.forgestove.create_schematic_fix.foundation.mixin.fix.piston;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.schematics.SchematicPrinter;
import com.simibubi.create.content.schematics.SchematicPrinter.PlacementPredicate;
import io.github.forgestove.create_schematic_fix.CSF;
import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.PistonType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(SchematicPrinter.class)
public abstract class SchematicPrinterPistonFixMixin {
	@Shadow private SchematicLevel blockReader;
	@WrapOperation(
		method = {"handleCurrentTarget", "shouldPlaceBlock"}, at = @At(
		value = "INVOKE",
		target = "Lcom/simibubi/create/foundation/utility/BlockHelper;setZeroAge(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/level/block/state/BlockState;"
	)
	)
	private static BlockState keepExtendedPiston(BlockState state, Operation<BlockState> original) {
		if (CSF.serverConfig.fix.pistonFix && state.getBlock() instanceof PistonBaseBlock && state.getValue(PistonBaseBlock.EXTENDED))
			return state;
		return original.call(state);
	}
	@WrapOperation(
		method = {"handleCurrentTarget", "shouldPlaceBlock"}, at = @At(
		value = "INVOKE",
		target = "Lnet/createmod/catnip/levelWrappers/SchematicLevel;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"
	)
	)
	private static BlockState downgradeHeadlessPiston(SchematicLevel reader, BlockPos pos, Operation<BlockState> original) {
		var state = original.call(reader, pos);
		if (!CSF.serverConfig.fix.pistonFix
			|| CSF.serverConfig.fix.headlessPistonFix
			|| !(state.getBlock() instanceof PistonBaseBlock)
			|| !state.getValue(PistonBaseBlock.EXTENDED)) return state;
		var facing = state.getValue(PistonBaseBlock.FACING);
		var head = reader.getBlockState(pos.relative(facing));
		var type = state.is(Blocks.STICKY_PISTON) ? PistonType.STICKY : PistonType.DEFAULT;
		if (head.getBlock() instanceof PistonHeadBlock
			&& head.getValue(PistonHeadBlock.FACING) == facing
			&& head.getValue(PistonHeadBlock.TYPE) == type) return state;
		return state.setValue(PistonBaseBlock.EXTENDED, false);
	}
	@Inject(method = "shouldPlaceBlock", at = @At("RETURN"), cancellable = true)
	private void checkPistonPlacement(Level world, PlacementPredicate predicate, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValueZ() || !CSF.serverConfig.fix.pistonFix || blockReader == null) return;
		var state = blockReader.getBlockState(pos);
		if (state.getBlock() instanceof PistonBaseBlock) {
			if (!state.getValue(PistonBaseBlock.EXTENDED)) return;
			var facing = state.getValue(PistonBaseBlock.FACING);
			var head = blockReader.getBlockState(pos.relative(facing));
			var type = state.is(Blocks.STICKY_PISTON) ? PistonType.STICKY : PistonType.DEFAULT;
			if (head.getBlock() instanceof PistonHeadBlock
				&& head.getValue(PistonHeadBlock.FACING) == facing
				&& head.getValue(PistonHeadBlock.TYPE) == type) cir.setReturnValue(false);
			return;
		}
		if (!(state.getBlock() instanceof PistonHeadBlock)) return;
		var facing = state.getValue(PistonHeadBlock.FACING);
		var basePos = pos.relative(facing.getOpposite());
		var base = blockReader.getBlockState(basePos);
		var type = state.getValue(PistonHeadBlock.TYPE);
		var expectedBase = type == PistonType.STICKY ? Blocks.STICKY_PISTON : Blocks.PISTON;
		if (!base.is(expectedBase) || !base.getValue(PistonBaseBlock.EXTENDED) || base.getValue(PistonBaseBlock.FACING) != facing) {
			cir.setReturnValue(false);
			return;
		}
		var toReplace = world.getBlockState(basePos);
		if (!predicate.shouldPlace(basePos, base, null, toReplace, null, base.isRedstoneConductor(blockReader, basePos)))
			cir.setReturnValue(false);
	}
}
