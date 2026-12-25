package io.github.forgestove.create_schematic_fix.foundation.mixin.fix.factory;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import io.github.forgestove.create_schematic_fix.foundation.events.FactoryPanelCoordinateFix;
import io.github.forgestove.create_schematic_fix.foundation.util.FactoryPanelOriginExtension;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(FactoryPanelBlockEntity.class)
public abstract class FactoryPanelTransformMixin implements FactoryPanelOriginExtension {
	@Unique private BlockPos csf$exportOrigin;
	@Inject(method = "read", at = @At("HEAD"))
	private void readExportOrigin(CompoundTag tag, Provider registries, boolean clientPacket, CallbackInfo ci) {
		csf$exportOrigin = FactoryPanelCoordinateFix.readExportOrigin(tag);
	}
	@Override
	public BlockPos csf$getExportOrigin() {
		return csf$exportOrigin;
	}
}
