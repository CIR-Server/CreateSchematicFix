package io.github.forgestove.create_schematic_fix.foundation.util.ae2;
import appeng.api.parts.IFacadePart;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartHost;
import appeng.api.parts.PartHelper;
import appeng.facade.FacadePart;
import appeng.items.parts.FacadeItem;
import com.mojang.logging.LogUtils;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity;
import io.github.forgestove.create_schematic_fix.foundation.mixin.fix.ae2.ReportingPartAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.slf4j.Logger;

import java.util.function.Consumer;
public final class CableShot {
	private static final Logger LOGGER = LogUtils.getLogger();
	public static final String KEY = "CSFCableBus";
	private CableShot() {}

	/** Create persists this under FlyingBlocks[].Data even when the schematic is already removed. */
	public static CompoundTag payload(CablePlan plan, BlockState previous, BlockPos origin, boolean paid) {
		CompoundTag data = new CompoundTag();
		data.put(KEY, plan.encode());
		data.put("Previous", NbtUtils.writeBlockState(previous));
		data.putLong("Origin", origin.asLong());
		data.putBoolean("Paid", paid);
		return data;
	}

	public static void drop(Level level, BlockPos pos, ItemStack stack) {
		// Inventory refunds must also work with doTileDrops disabled.
		Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack.copy());
	}

	public static void land(Level level, BlockPos target, BlockState state, CompoundTag data) {
		if (level.isClientSide() || !data.contains("Previous", Tag.TAG_COMPOUND)) return;
		BlockPos origin = BlockPos.of(data.getLong("Origin"));
		// The cannon may be in a different chunk. Persist removal of the finished projectile, too.
		if (level.isLoaded(origin) && level.getBlockEntity(origin) instanceof SchematicannonBlockEntity cannon)
			cannon.setChanged();
		CablePlan plan;
		try {
			plan = CablePlan.decode(data.getCompound(KEY), Mirror.NONE, Rotation.NONE);
		} catch (RuntimeException e) {
			LOGGER.warn("Invalid AE2 projectile at {}", target, e);
			return;
		}
		if (plan == CablePlan.INVALID) return;
		boolean loaded = level.isLoaded(target);
		Consumer<ItemStack> refund = stack -> {
			if (data.getBoolean("Paid")) drop(level, origin, stack);
		};
		BlockState expected = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), data.getCompound("Previous"));
		if (!loaded || !level.getWorldBorder().isWithinBounds(target) || level.isOutsideBuildHeight(target)
			|| level.getBlockState(target) != expected || expected.hasBlockEntity()
			|| expected.getDestroySpeed(level, target) < 0 || level.getBlockEntity(target) != null) {
			plan.pieces().forEach(piece -> refund.accept(piece.cost()));
			return;
		}
		// CSF accounts for water in the schematic. Otherwise retain water already at the target.
		IPartHost host;
		if (state.getValue(BlockStateProperties.WATERLOGGED) && !level.dimensionType().ultraWarm()) {
			level.setBlockAndUpdate(target, state.getBlock().defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
			host = PartHelper.getPartHost(level, target);
		} else host = PartHelper.getOrPlacePartHost(level, target, true, null);
		if (host == null) {
			plan.pieces().forEach(piece -> refund.accept(piece.cost()));
			return;
		}
		install(plan, host, refund);
		if (host.isEmpty() && level.getBlockEntity(target) == host.getBlockEntity()) host.cleanup();
	}

	/** All parts are added in this tick, before AE2's onReady can destroy an empty host. */
	private static void install(CablePlan plan, IPartHost host, Consumer<ItemStack> refund) {
		boolean centerFailed = false;
		for (CablePlan.Piece piece : plan.pieces()) {
			if (centerFailed) {
				refund.accept(piece.cost());
				continue;
			}
			boolean added = false;
			try {
				if (piece.isFacade()) {
					IFacadePart facade = new FacadePart(piece.facade(), piece.side());
					added = FacadeItem.canPlaceFacade(host, facade) && host.getFacadeContainer().addFacade(facade);
				} else if (host.getPart(piece.side()) == null && host.canAddPart(new ItemStack(piece.part()), piece.side())) {
					IPart part = host.addPart(piece.part(), piece.side(), null);
					added = part != null && host.getPart(piece.side()) == part;
					if (added && part instanceof ReportingPartAccessor panel) panel.csf$setSpin(piece.spin());
				}
			} catch (RuntimeException e) {
				LOGGER.warn("AE2 rejected a schematic part on {}", piece.side(), e);
				// An add-on may throw from its update callback after inserting the part. Do not duplicate it.
				added = piece.isFacade() ? host.getFacadeContainer().getFacade(piece.side()) != null
					: host.getPart(piece.side()) != null;
			}
			if (!added) {
				refund.accept(piece.cost());
				if (piece.side() == null) centerFailed = true;
			}
		}
		host.markForSave();
		host.markForUpdate();
	}
}
