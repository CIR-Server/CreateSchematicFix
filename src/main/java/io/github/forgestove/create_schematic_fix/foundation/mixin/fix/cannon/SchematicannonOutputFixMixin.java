package io.github.forgestove.create_schematic_fix.foundation.mixin.fix.cannon;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity;
import io.github.forgestove.create_schematic_fix.CSF;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities.ItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(SchematicannonBlockEntity.class)
public abstract class SchematicannonOutputFixMixin {
	@Unique
	private static void csf$outputItem(Level level, BlockPos pos, ItemStack stack) {
		for (var direction : Direction.values()) {
			var target = pos.relative(direction);
			if (!level.isLoaded(target)) continue;
			var handler = level.getCapability(ItemHandler.BLOCK, target, direction.getOpposite());
			if (handler == null) continue;
			stack = ItemHandlerHelper.insertItem(handler, stack, false);
			if (stack.isEmpty()) return;
		}
		Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
	}
	@Inject(method = "tick", at = @At("TAIL"))
	private void spillOutputOverflow(CallbackInfo ci) {
		if (!CSF.serverConfig.fix.schematicannonOutputFix) return;
		var self = (SchematicannonBlockEntity) (Object) this;
		var level = self.getLevel();
		if (level == null || level.isClientSide) return;
		var pos = self.getBlockPos();
		for (var slot = 0; slot < self.inventory.getSlots(); slot++) {
			var stack = self.inventory.getStackInSlot(slot);
			if (stack.getCount() <= Item.ABSOLUTE_MAX_STACK_SIZE) continue;
			var overflow = stack.getCount() - Item.ABSOLUTE_MAX_STACK_SIZE;
			self.inventory.setStackInSlot(slot, stack.copyWithCount(Item.ABSOLUTE_MAX_STACK_SIZE));
			for (var i = 0; i < overflow; i++) csf$outputItem(level, pos, stack.copyWithCount(1));
		}
	}
}
