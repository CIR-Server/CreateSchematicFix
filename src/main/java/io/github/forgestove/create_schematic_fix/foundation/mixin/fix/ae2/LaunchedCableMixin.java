package io.github.forgestove.create_schematic_fix.foundation.mixin.fix.ae2;
import appeng.block.networking.CableBusBlock;
import com.simibubi.create.content.schematics.cannon.LaunchedItem;
import io.github.forgestove.create_schematic_fix.foundation.util.ae2.CableShot;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(LaunchedItem.ForBlockState.class)
public abstract class LaunchedCableMixin {
	@Inject(method = "place", at = @At("HEAD"), cancellable = true)
	private void csf$land(Level level, CallbackInfo ci) {
		LaunchedItem.ForBlockState shot = (LaunchedItem.ForBlockState) (Object) this;
		CompoundTag data = shot.data;
		if (data != null && data.contains(CableShot.KEY, Tag.TAG_COMPOUND) && shot.state.getBlock() instanceof CableBusBlock) {
			ci.cancel();
			CableShot.land(level, shot.target, shot.state, data);
		}
	}
}
