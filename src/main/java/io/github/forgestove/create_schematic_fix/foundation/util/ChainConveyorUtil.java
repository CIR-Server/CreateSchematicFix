package io.github.forgestove.create_schematic_fix.foundation.util;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity;
import com.simibubi.create.infrastructure.config.AllConfigs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
public class ChainConveyorUtil {
	private static final String PHANTOM_CONNECTIONS_KEY = "FluidLogisticsPhantomConnections";
	private static final Map<ChainConveyorBlockEntity, Set<BlockPos>> PHANTOM_CONNECTIONS = Collections.synchronizedMap(new WeakHashMap<>());
	private static final Map<Level, Set<BlockPos>> PENDING_SCHEMATIC_POSITIONS = Collections.synchronizedMap(new WeakHashMap<>());
	public static List<BlockPos> validConnections(Set<BlockPos> raw) {
		var result = new ArrayList<BlockPos>(raw.size());
		for (var offset : raw) {
			if (offset.equals(BlockPos.ZERO)) continue;
			if (offset.closerThan(BlockPos.ZERO, AllConfigs.server().kinetics.maxChainConveyorLength.get() + 1)) result.add(offset);
		}
		return result;
	}
	public static void markSchematicPending(Level level, BlockPos pos) {
		PENDING_SCHEMATIC_POSITIONS.computeIfAbsent(level, ignored -> ConcurrentHashMap.newKeySet()).add(pos.immutable());
	}
	public static void unmarkSchematicPending(Level level, BlockPos pos) {
		var positions = PENDING_SCHEMATIC_POSITIONS.get(level);
		if (positions != null) positions.remove(pos);
	}
	public static boolean isSchematicPending(Level level, BlockPos pos) {
		var positions = PENDING_SCHEMATIC_POSITIONS.get(level);
		return positions != null && positions.contains(pos);
	}
	public static boolean isSchematicPending(BlockPos pos) {
		synchronized (PENDING_SCHEMATIC_POSITIONS) {
			for (var positions : PENDING_SCHEMATIC_POSITIONS.values())
				if (positions.contains(pos)) return true;
		}
		return false;
	}
	public static void restoreReciprocalConnections(ChainConveyorBlockEntity conveyor, Level level, CompoundTag sourceTag) {
		var pos = conveyor.getBlockPos();
		for (var connection : new ArrayList<>(conveyor.connections)) {
			var target = pos.offset(connection);
			if (isSchematicPending(level, target)) continue;
			if (!(level.getBlockEntity(target) instanceof ChainConveyorBlockEntity other) || other == conveyor) continue;
			if (other.connections.contains(connection.multiply(-1))) continue;
			other.addConnectionTo(pos);
			mirrorConnectionData(sourceTag, connection, other);
			other.notifyUpdate();
		}
	}
	public static void removeInvalidConnections(ChainConveyorBlockEntity conveyor, Level level) {
		var pos = conveyor.getBlockPos();
		for (var iterator = conveyor.connections.iterator(); iterator.hasNext(); ) {
			var next = iterator.next();
			var target = pos.offset(next);
			if (!level.isLoaded(target)) continue;
			if (level.getBlockEntity(target) instanceof ChainConveyorBlockEntity other && other.connections.contains(next.multiply(-1)))
				continue;
			iterator.remove();
		}
	}
	public static void recordPhantomConnections(ChainConveyorBlockEntity conveyor, CompoundTag compound) {
		var list = compound.getList(PHANTOM_CONNECTIONS_KEY, Tag.TAG_INT_ARRAY);
		if (list.isEmpty()) {
			PHANTOM_CONNECTIONS.remove(conveyor);
			return;
		}
		var positions = new HashSet<BlockPos>(list.size());
		for (var i = 0; i < list.size(); i++) {
			var coordinates = list.getIntArray(i);
			if (coordinates.length == 3) positions.add(new BlockPos(coordinates[0], coordinates[1], coordinates[2]));
		}
		PHANTOM_CONNECTIONS.put(conveyor, positions);
	}
	public static Set<BlockPos> phantomConnections(ChainConveyorBlockEntity conveyor) {
		return PHANTOM_CONNECTIONS.getOrDefault(conveyor, Set.of());
	}
	public static void mirrorConnectionData(CompoundTag sourceTag, BlockPos sourceOffset, ChainConveyorBlockEntity target) {
		var level = target.getLevel();
		if (level == null) return;
		var registries = level.registryAccess();
		var targetTag = target.saveWithoutMetadata(registries);
		var targetOffset = sourceOffset.multiply(-1);
		var changed = false;
		for (var key : sourceTag.getAllKeys()) {
			var sourceList = sourceTag.getList(key, Tag.TAG_INT_ARRAY);
			if (sourceList.isEmpty() || !containsPos(sourceList, sourceOffset)) continue;
			var targetList = targetTag.getList(key, Tag.TAG_INT_ARRAY);
			if (containsPos(targetList, targetOffset)) continue;
			targetList.add(new IntArrayTag(new int[]{targetOffset.getX(), targetOffset.getY(), targetOffset.getZ()}));
			targetTag.put(key, targetList);
			changed = true;
		}
		if (changed) target.loadWithComponents(targetTag, registries);
	}
	public static boolean connectionDataEquals(ChainConveyorBlockEntity first, ChainConveyorBlockEntity second, Provider registries) {
		var firstTag = new CompoundTag();
		var secondTag = new CompoundTag();
		first.writeSafe(firstTag, registries);
		second.writeSafe(secondTag, registries);
		return connectionData(firstTag).equals(connectionData(secondTag));
	}
	private static Map<String, Set<BlockPos>> connectionData(CompoundTag tag) {
		var result = new HashMap<String, Set<BlockPos>>();
		for (var key : tag.getAllKeys()) {
			var list = tag.getList(key, Tag.TAG_INT_ARRAY);
			if (list.isEmpty()) continue;
			var positions = new HashSet<BlockPos>();
			for (var i = 0; i < list.size(); i++) {
				var coordinates = list.getIntArray(i);
				if (coordinates.length == 3) positions.add(new BlockPos(coordinates[0], coordinates[1], coordinates[2]));
			}
			result.put(key, positions);
		}
		return result;
	}
	private static boolean containsPos(ListTag list, BlockPos pos) {
		for (var i = 0; i < list.size(); i++) {
			var coordinates = list.getIntArray(i);
			if (coordinates.length == 3 && coordinates[0] == pos.getX() && coordinates[1] == pos.getY() && coordinates[2] == pos.getZ())
				return true;
		}
		return false;
	}
}
