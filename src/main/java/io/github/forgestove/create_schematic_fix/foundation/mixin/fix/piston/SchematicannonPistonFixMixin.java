package io.github.forgestove.create_schematic_fix.foundation.mixin.fix.piston;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity;
import io.github.forgestove.create_schematic_fix.CSF;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(SchematicannonBlockEntity.class)
public abstract class SchematicannonPistonFixMixin {
	@Inject(method = "shouldIgnoreBlockState", at = @At("HEAD"), cancellable = true)
	private void allowPistonHead(BlockState state, BlockEntity be, CallbackInfoReturnable<Boolean> cir) {
		if (CSF.serverConfig.fix.pistonFix && state.getBlock() instanceof PistonHeadBlock) cir.setReturnValue(false);
	}
}
