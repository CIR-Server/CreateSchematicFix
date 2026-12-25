package io.github.forgestove.create_schematic_fix.foundation.events;
import com.simibubi.create.AllBlockEntityTypes;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.api.contraption.transformable.MovedBlockTransformerRegistries;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelConnection;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelPosition;
import io.github.forgestove.create_schematic_fix.CSF;
import io.github.forgestove.create_schematic_fix.foundation.util.FactoryPanelOriginExtension;
import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.HashSet;
public class FactoryPanelCoordinateFix {
	public static final String EXPORT_ORIGIN_KEY = "ExportOrigin";
	private static final String[] CONNECTION_KEYS = {"Targeting", "TargetedBy", "TargetedByLinks"};
	public static void register() {
		MovedBlockTransformerRegistries.BLOCK_ENTITY_TRANSFORMERS.registerProvider(
			type -> type == AllBlockEntityTypes.FACTORY_PANEL.get() ? FactoryPanelCoordinateFix::transform : null
		);
	}
	public static void markExportOrigin(CompoundTag templateTag, BlockPos exportOrigin) {
		ListTag palette = templateTag.getList("palette", Tag.TAG_COMPOUND);
		ListTag blocks = templateTag.getList("blocks", Tag.TAG_COMPOUND);
		String gaugeId = AllBlocks.FACTORY_GAUGE.getId().toString();
		for (var i = 0; i < blocks.size(); i++) {
			CompoundTag blockTag = blocks.getCompound(i);
			int stateIndex = blockTag.getInt("state");
			if (stateIndex < 0 || stateIndex >= palette.size()) continue;
			if (!palette.getCompound(stateIndex).getString("Name").equals(gaugeId)) continue;
			if (!blockTag.contains("nbt", Tag.TAG_COMPOUND)) continue;
			CompoundTag beTag = blockTag.getCompound("nbt");
			if (!hasConnectionData(beTag)) continue;
			beTag.putIntArray(EXPORT_ORIGIN_KEY, new int[]{exportOrigin.getX(), exportOrigin.getY(), exportOrigin.getZ()});
		}
	}
	public static BlockPos readExportOrigin(CompoundTag tag) {
		int[] origin = tag.getIntArray(EXPORT_ORIGIN_KEY);
		return origin.length == 3 ? new BlockPos(origin[0], origin[1], origin[2]) : null;
	}
	private static boolean hasConnectionData(CompoundTag beTag) {
		for (var key : beTag.getAllKeys()) {
			if (!(beTag.get(key) instanceof CompoundTag panelTag)) continue;
			for (var connectionKey : CONNECTION_KEYS)
				if (!panelTag.getList(connectionKey, Tag.TAG_COMPOUND).isEmpty()) return true;
		}
		return false;
	}
	private static void transform(BlockEntity be, StructureTransform transform) {
		if (!CSF.serverConfig.fix.coordinateFix) return;
		if (!(be instanceof FactoryPanelBlockEntity panelBE)) return;
		if (!(be.getLevel() instanceof SchematicLevel schematicLevel)) return;
		BlockPos exportOrigin = ((FactoryPanelOriginExtension) be).csf$getExportOrigin();
		if (exportOrigin == null) return;
		BlockPos anchor = schematicLevel.anchor;
		for (FactoryPanelBehaviour behaviour : panelBE.panels.values()) {
			if (!behaviour.active) continue;
			var targeting = new HashSet<FactoryPanelPosition>();
			for (FactoryPanelPosition pos : behaviour.targeting)
				targeting.add(transformPosition(pos, transform, exportOrigin, anchor));
			behaviour.targeting = targeting;
			var targetedBy = new HashMap<FactoryPanelPosition, FactoryPanelConnection>();
			for (FactoryPanelConnection conn : behaviour.targetedBy.values()) {
				transformConnection(conn, transform, exportOrigin, anchor);
				targetedBy.put(conn.from, conn);
			}
			behaviour.targetedBy = targetedBy;
			var targetedByLinks = new HashMap<BlockPos, FactoryPanelConnection>();
			for (FactoryPanelConnection conn : behaviour.targetedByLinks.values()) {
				transformConnection(conn, transform, exportOrigin, anchor);
				targetedByLinks.put(conn.from.pos(), conn);
			}
			behaviour.targetedByLinks = targetedByLinks;
		}
	}
	private static FactoryPanelPosition transformPosition(FactoryPanelPosition pos, StructureTransform transform, BlockPos exportOrigin, BlockPos anchor) {
		var templatePos = pos.pos().subtract(exportOrigin);
		return new FactoryPanelPosition(anchor.offset(transform.applyWithoutOffset(templatePos)), pos.slot());
	}
	private static void transformConnection(FactoryPanelConnection conn, StructureTransform transform, BlockPos exportOrigin, BlockPos anchor) {
		conn.from = transformPosition(conn.from, transform, exportOrigin, anchor);
		conn.path.clear();
		conn.cachedSource = new WeakReference<>(null);
	}
}
