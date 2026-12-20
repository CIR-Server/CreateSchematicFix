package io.github.forgestove.create_schematic_fix.foundation.mixin.fix.copycat;
import com.simibubi.create.content.decoration.copycat.CopycatPanelBlock;
import com.simibubi.create.content.decoration.palettes.LayeredBlock;
import com.simibubi.create.foundation.block.connected.RotatedPillarCTBehaviour;
import io.github.forgestove.create_schematic_fix.CSF;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(RotatedPillarCTBehaviour.class)
public abstract class RotatedPillarConnectionFixMixin {
	@Shadow
	protected abstract boolean isBeingBlocked(BlockState state, BlockAndTintGetter reader, BlockPos pos, BlockPos otherPos, Direction face);
	@Inject(method = "connectsTo", at = @At("HEAD"), cancellable = true)
	private void connectByBlockAndAxis(
		BlockState state,
		BlockState other,
		BlockAndTintGetter reader,
		BlockPos pos,
		BlockPos otherPos,
		Direction face,
		Direction primaryOffset,
		Direction secondaryOffset,
		CallbackInfoReturnable<Boolean> cir
	) {
		if (!CSF.clientConfig.fix.copycatPanelFix) return;
		if (other.getBlock() != state.getBlock()) {
			cir.setReturnValue(false);
			return;
		}
		if (other.getValue(LayeredBlock.AXIS) != state.getValue(LayeredBlock.AXIS)) {
			cir.setReturnValue(false);
			return;
		}
		var posState = reader.getBlockState(pos);
		var otherState = reader.getBlockState(otherPos);
		var posRecessed = posState.getBlock() instanceof CopycatPanelBlock && posState.getValue(CopycatPanelBlock.FACING) == face;
		var otherRecessed = otherState.getBlock() instanceof CopycatPanelBlock && otherState.getValue(CopycatPanelBlock.FACING) == face;
		if (posRecessed != otherRecessed) {
			cir.setReturnValue(false);
			return;
		}
		cir.setReturnValue(!isBeingBlocked(state, reader, pos, otherPos, face));
	}
}
