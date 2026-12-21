package io.github.forgestove.create_schematic_fix.foundation.mixin.fluid;
import com.simibubi.create.content.schematics.cannon.MaterialChecklist;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType;
import io.github.forgestove.create_schematic_fix.foundation.util.FluidRequirementHelper;
import io.github.forgestove.create_schematic_fix.foundation.util.FluidStackRequirement;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(MaterialChecklist.class)
public abstract class MaterialChecklistFluidFixMixin {
	@Shadow public Object2IntMap<Item> required;
	@Shadow public Object2IntMap<Item> damageRequired;
	@Shadow
	protected abstract void putOrIncrement(Object2IntMap<Item> map, ItemStack stack);
	@Inject(method = "require", at = @At("HEAD"), cancellable = true)
	private void requireFluidBuckets(ItemRequirement requirement, CallbackInfo ci) {
		if (requirement.isEmpty() || requirement.isInvalid()) return;
		var stacks = requirement.getRequiredItems();
		var hasFluid = false;
		for (var stack : stacks)
			if (stack instanceof FluidStackRequirement) {
				hasFluid = true;
				break;
			}
		if (!hasFluid) return;
		for (var stack : stacks) {
			var icon = stack instanceof FluidStackRequirement fluid
				? stack.stack.copyWithCount(FluidRequirementHelper.bucketsFor(fluid.fluid.getAmount()))
				: stack.stack;
			if (stack.usage == ItemUseType.DAMAGE) putOrIncrement(damageRequired, icon);
			else if (stack.usage == ItemUseType.CONSUME) putOrIncrement(required, icon);
		}
		ci.cancel();
	}
}
