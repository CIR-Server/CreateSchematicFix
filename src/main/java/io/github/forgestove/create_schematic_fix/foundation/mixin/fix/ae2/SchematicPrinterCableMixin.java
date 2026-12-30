package io.github.forgestove.create_schematic_fix.foundation.mixin.fix.ae2;
import appeng.block.networking.CableBusBlock;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.schematics.SchematicPrinter;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import io.github.forgestove.create_schematic_fix.CSF;
import io.github.forgestove.create_schematic_fix.foundation.util.ae2.CableCapture;
import io.github.forgestove.create_schematic_fix.foundation.util.ae2.CablePlan;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Keep this wrapper inside CSF's fluid checklist hook, so it can still append water.
@Mixin(value = SchematicPrinter.class, priority = 900)
public abstract class SchematicPrinterCableMixin implements CableCapture.Owner {
	@Unique private SchematicannonBlockEntity csf$cannon;
	@Unique private CableCapture csf$capture;
	@Override
	public void csf$setCannon(SchematicannonBlockEntity cannon) {
		csf$cannon = cannon;
	}
	@Override
	public CablePlan csf$cablePlan(BlockPos pos) {
		return csf$capture == null ? null : csf$capture.at(pos);
	}
	@WrapMethod(method = "loadSchematic")
	private void csf$restoreCableProgress(ItemStack schematic, Level level, boolean process, Operation<Void> original) {
		// Server reload restores missingItem but loading the schematic resets the cursor outside the build.
		// Create cannot advance while waiting for materials. Preserve the stage and deferred blocks too.
		if (csf$cannon == null || csf$cannon.missingItem == null || !CSF.serverConfig.fix.ae2CableBusFix) {
			original.call(schematic, level, process);
			return;
		}
		SchematicPrinter printer = (SchematicPrinter) (Object) this;
		CompoundTag saved = new CompoundTag();
		printer.write(saved);
		original.call(schematic, level, process);
		if (!printer.isLoaded() || printer.isErrored()) return;
		BlockPos cursor = NbtUtils.readBlockPos(saved, "CurrentPos").orElse(null);
		if (cursor != null && csf$cablePlan(printer.getAnchor().offset(cursor)) != null)
			printer.fromTag(saved, false);
	}
	@ModifyExpressionValue(
		method = "loadSchematic", at = @At(
		value = "INVOKE",
		target = "Lcom/simibubi/create/content/schematics/SchematicItem;getSettings(Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructurePlaceSettings;"
	)
	)
	private StructurePlaceSettings csf$captureCables(StructurePlaceSettings settings) {
		csf$capture = csf$cannon != null && CSF.serverConfig.fix.ae2CableBusFix ? new CableCapture() : null;
		if (csf$capture != null) settings.addProcessor(csf$capture);
		return settings;
	}
	@Inject(method = "resetSchematic", at = @At("HEAD"))
	private void csf$clearCables(CallbackInfo ci) {
		csf$capture = null;
	}
	@WrapOperation(
		method = {"getCurrentRequirement", "markAllBlockRequirements"}, at = @At(
		value = "INVOKE",
		target = "Lcom/simibubi/create/content/schematics/requirement/ItemRequirement;of(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/entity/BlockEntity;)Lcom/simibubi/create/content/schematics/requirement/ItemRequirement;"
	)
	)
	private ItemRequirement csf$cableCost(BlockState state, BlockEntity be, Operation<ItemRequirement> original) {
		if (csf$capture == null || !(state.getBlock() instanceof CableBusBlock)) return original.call(state, be);
		var plan = be == null ? null : csf$cablePlan(be.getBlockPos());
		return plan == null ? ItemRequirement.INVALID : plan.requirement();
	}
	@Inject(method = "shouldPlaceBlock", at = @At("HEAD"), cancellable = true)
	private void csf$protectCableTarget(
		Level world, SchematicPrinter.PlacementPredicate predicate, BlockPos pos, CallbackInfoReturnable<Boolean> cir
	) {
		var plan = csf$cablePlan(pos);
		if (plan != null && (plan == CablePlan.INVALID || !world.isLoaded(pos) || world.getBlockState(pos).hasBlockEntity()))
			cir.setReturnValue(false);
	}
}
