package io.github.forgestove.create_schematic_fix.foundation.mixin.fix.chainconveyor;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity;
import io.github.forgestove.create_schematic_fix.CSF;
import io.github.forgestove.create_schematic_fix.foundation.util.ChainConveyorUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(SchematicannonBlockEntity.class)
public abstract class SchematicannonChainConveyorFixMixin {
	@Inject(method = "launchBlockOrBelt", at = @At("HEAD"))
	private void unmarkOnLaunch(BlockPos target, ItemStack icon, BlockState blockState, BlockEntity blockEntity, CallbackInfo ci) {
		if (!CSF.serverConfig.fix.chainConveyorFix) return;
		var self = (SchematicannonBlockEntity) (Object) this;
		var level = self.getLevel();
		if (level != null && !level.isClientSide) ChainConveyorUtil.unmarkSchematicPending(level, target);
	}
}
