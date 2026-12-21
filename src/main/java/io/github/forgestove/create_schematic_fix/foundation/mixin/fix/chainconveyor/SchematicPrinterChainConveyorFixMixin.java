package io.github.forgestove.create_schematic_fix.foundation.mixin.fix.chainconveyor;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity;
import com.simibubi.create.content.schematics.SchematicPrinter;
import com.simibubi.create.content.schematics.SchematicPrinter.PlacementPredicate;
import com.simibubi.create.foundation.utility.BlockHelper;
import io.github.forgestove.create_schematic_fix.CSF;
import io.github.forgestove.create_schematic_fix.foundation.util.ChainConveyorUtil;
import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
@Mixin(SchematicPrinter.class)
public abstract class SchematicPrinterChainConveyorFixMixin {
	@Unique private final Map<Level, Set<BlockPos>> csf$pendingMarks = new IdentityHashMap<>();
	@Shadow private SchematicLevel blockReader;
	@Inject(method = "loadSchematic", at = @At("HEAD"))
	private void clearPendingOnLoad(ItemStack blueprint, Level originalWorld, boolean processNBT, CallbackInfo ci) {
		csf$clearPending();
	}
	@Inject(method = "resetSchematic", at = @At("TAIL"))
	private void clearPendingOnReset(CallbackInfo ci) {
		csf$clearPending();
	}
	@Unique
	private void csf$clearPending() {
		csf$pendingMarks.forEach((level, positions) -> positions.forEach(pos -> ChainConveyorUtil.unmarkSchematicPending(level, pos)));
		csf$pendingMarks.clear();
	}
	@Inject(method = "shouldPlaceBlock", at = @At("RETURN"), cancellable = true)
	private void trackChainConveyorPlacement(Level world, PlacementPredicate predicate, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		if (!CSF.serverConfig.fix.chainConveyorFix) return;
		var allowed = cir.getReturnValueZ();
		if (!allowed) {
			allowed = csf$canReplaceChainConveyor(world, predicate, pos);
			if (allowed) cir.setReturnValue(true);
		}
		if (!allowed || world.isClientSide) return;
		if (!(blockReader.getBlockEntity(pos) instanceof ChainConveyorBlockEntity)) return;
		ChainConveyorUtil.markSchematicPending(world, pos);
		csf$pendingMarks.computeIfAbsent(world, ignored -> new HashSet<>()).add(pos.immutable());
	}
	@Unique
	private boolean csf$canReplaceChainConveyor(Level world, PlacementPredicate predicate, BlockPos pos) {
		var state = BlockHelper.setZeroAge(blockReader.getBlockState(pos));
		var blockEntity = blockReader.getBlockEntity(pos);
		if (!(blockEntity instanceof ChainConveyorBlockEntity schematicBE)) return false;
		var toReplace = world.getBlockState(pos);
		if (toReplace != state) return false;
		if (!(world.getBlockEntity(pos) instanceof ChainConveyorBlockEntity existing)) return false;
		if (!world.isLoaded(pos) || !world.getWorldBorder().isWithinBounds(pos)) return false;
		if (toReplace.getDestroySpeed(world, pos) == -1) return false;
		if (ChainConveyorUtil.connectionDataEquals(schematicBE, existing, world.registryAccess())) return false;
		var isNormalCube = state.isRedstoneConductor(blockReader, pos);
		return predicate.shouldPlace(pos, state, blockEntity, toReplace, null, isNormalCube);
	}
}
