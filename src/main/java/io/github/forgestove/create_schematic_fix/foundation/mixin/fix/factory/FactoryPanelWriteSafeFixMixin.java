package io.github.forgestove.create_schematic_fix.foundation.mixin.fix.factory;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.foundation.utility.CreateLang;
import io.github.forgestove.create_schematic_fix.CSF;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(FactoryPanelBehaviour.class)
public abstract class FactoryPanelWriteSafeFixMixin {
	@Unique private static final String[] CONFIG_KEYS = {
		"RecipeOutput", "PromiseClearingInterval", "Craft", "Targeting", "TargetedBy", "TargetedByLinks"
	};
	@Inject(method = "writeSafe", at = @At("TAIL"))
	private void restoreConfig(CompoundTag nbt, Provider registries, CallbackInfo ci) {
		if (!CSF.serverConfig.fix.factoryPanelFix) return;
		var self = (FactoryPanelBehaviour) (Object) this;
		var slotKey = CreateLang.asId(self.slot.name());
		if (!(nbt.get(slotKey) instanceof CompoundTag panelTag)) return;
		panelTag.remove("Promises");
		var full = new CompoundTag();
		self.write(full, registries, false);
		if (full.get(slotKey) instanceof CompoundTag fullPanel) for (var key : CONFIG_KEYS)
			if (fullPanel.get(key) instanceof Tag value) panelTag.put(key, value.copy());
		nbt.put(slotKey, panelTag);
		nbt.putBoolean("Restocker", self.panelBE().restocker);
	}
}
