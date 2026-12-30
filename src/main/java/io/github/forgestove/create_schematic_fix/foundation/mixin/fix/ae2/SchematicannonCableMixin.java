package io.github.forgestove.create_schematic_fix.foundation.mixin.fix.ae2;
import appeng.block.networking.CableBusBlock;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.schematics.SchematicPrinter;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.StackRequirement;
import io.github.forgestove.create_schematic_fix.CSF;
import io.github.forgestove.create_schematic_fix.foundation.util.FluidStackRequirement;
import io.github.forgestove.create_schematic_fix.foundation.util.ae2.CableCapture;
import io.github.forgestove.create_schematic_fix.foundation.util.ae2.CableMaterials;
import io.github.forgestove.create_schematic_fix.foundation.util.ae2.CablePlan;
import io.github.forgestove.create_schematic_fix.foundation.util.ae2.CableShot;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(SchematicannonBlockEntity.class)
public abstract class SchematicannonCableMixin {
	@Shadow public SchematicPrinter printer;
	@Shadow private boolean blockSkipped;
	@Shadow protected abstract void launchBlock(BlockPos pos, ItemStack icon, BlockState state, CompoundTag data);
	@Shadow protected abstract boolean grabItemsFromAttachedInventories(StackRequirement need, boolean simulate);
	@Unique private ItemStack csf$retry;
	@Unique private FluidStackRequirement csf$water;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void csf$init(CallbackInfo ci) {
		((CableCapture.Owner) printer).csf$setCannon((SchematicannonBlockEntity) (Object) this);
	}

	@WrapOperation(
		method = "tickPrinter", at = @At(
		value = "INVOKE",
		target = "Lcom/simibubi/create/content/schematics/cannon/SchematicannonBlockEntity;grabItemsFromAttachedInventories(Lcom/simibubi/create/content/schematics/requirement/ItemRequirement$StackRequirement;Z)Z"
	)
	)
	private boolean csf$checkMaterials(
		SchematicannonBlockEntity cannon, StackRequirement need, boolean simulate, Operation<Boolean> original
	) {
		// Keep Create's missing-item UI and skip setting. Only charge once the block handler actually fires.
		if (need instanceof CablePlan.Cost)
			return !simulate || cannon.hasCreativeCrate || CableMaterials.available(cannon.attachedInventories, need);
		if (!simulate && need instanceof FluidStackRequirement fluid && csf$atCable()) {
			csf$water = fluid;
			return true;
		}
		return original.call(cannon, need, simulate);
	}

	@Unique
	private boolean csf$atCable() {
		return printer.isLoaded() && printer.getPrintStage() != SchematicPrinter.PrintStage.ENTITIES
			&& ((CableCapture.Owner) printer).csf$cablePlan(printer.getCurrentTarget()) != null;
	}

	@Unique
	private ItemStack csf$takeWater() {
		return csf$water == null || grabItemsFromAttachedInventories(csf$water, false) ? ItemStack.EMPTY : csf$water.stack;
	}

	@Inject(method = "launchBlockOrBelt", at = @At("HEAD"), cancellable = true)
	private void csf$launch(BlockPos pos, ItemStack icon, BlockState state, BlockEntity be, CallbackInfo ci) {
		if (!(state.getBlock() instanceof CableBusBlock)) return;
		CablePlan plan = ((CableCapture.Owner) printer).csf$cablePlan(pos);
		if (plan == null) return;
		ci.cancel();
		if (plan == CablePlan.INVALID) return;
		SchematicannonBlockEntity cannon = (SchematicannonBlockEntity) (Object) this;
		Level world = cannon.getLevel();
		if (world == null || !world.isLoaded(pos) || world.getBlockState(pos).hasBlockEntity()) return;
		CompoundTag shot = CableShot.payload(plan, world.getBlockState(pos), cannon.getBlockPos(), !cannon.hasCreativeCrate);
		if (!cannon.hasCreativeCrate) {
			ItemStack missing = CableMaterials.pay(cannon.attachedInventories, plan, this::csf$takeWater,
				stack -> CableShot.drop(world, cannon.getBlockPos(), stack));
			if (!missing.isEmpty()) {
				csf$retry = missing;
				return;
			}
		}
		if (csf$water == null && !(cannon.hasCreativeCrate && CSF.serverConfig.extra.fluidBlockPrint))
			state = state.setValue(BlockStateProperties.WATERLOGGED, false);
		launchBlock(pos, icon.copyWithCount(1), state, shot);
		cannon.setChanged();
	}

	@Inject(method = "tickPrinter", at = @At("HEAD"))
	private void csf$resumeCreative(CallbackInfo ci) {
		csf$water = null;
		SchematicannonBlockEntity cannon = (SchematicannonBlockEntity) (Object) this;
		if (cannon.missingItem != null && cannon.hasCreativeCrate && csf$atCable()) {
			// Create clears missingItem when a creative crate appears. Request its normal recheck
			// of this target so it cannot advance past the unpaid cell in that same tick.
			cannon.positionNotLoaded = true;
		}
	}

	@Inject(method = "tickPrinter", at = @At("RETURN"))
	private void csf$finishStep(CallbackInfo ci) {
		SchematicannonBlockEntity cannon = (SchematicannonBlockEntity) (Object) this;
		// Someone may occupy the pending cell while the cannon is waiting for supplies.
		// A stale missingItem prevents Create from ever advancing to the next block.
		if (blockSkipped && cannon.missingItem != null && csf$atCable()) {
			cannon.missingItem = null;
			cannon.state = SchematicannonBlockEntity.State.RUNNING;
			cannon.sendUpdate = true;
		}
		// Two handlers may simulate successfully but refer to a single inventory.
		if (csf$retry == null) return;
		cannon.remainingFuel++;
		if (cannon.skipMissing) {
			cannon.statusMsg = "skipping";
			blockSkipped = true;
		} else {
			cannon.missingItem = csf$retry;
			cannon.state = SchematicannonBlockEntity.State.PAUSED;
			cannon.statusMsg = "missingBlock";
		}
		csf$retry = null;
	}
}
