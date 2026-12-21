package io.github.forgestove.create_schematic_fix.foundation.util;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
public final class SchematicPlacementContext implements AutoCloseable {
	private static final ThreadLocal<SchematicPlacementContext> CURRENT = new ThreadLocal<>();
	private final Level level;
	private final BlockPos pos;
	private final SchematicPlacementContext previous;
	private SchematicPlacementContext(Level level, BlockPos pos) {
		previous = CURRENT.get();
		this.level = level;
		this.pos = pos.immutable();
	}
	public static SchematicPlacementContext enter(Level level, BlockPos pos) {
		var context = new SchematicPlacementContext(level, pos);
		CURRENT.set(context);
		return context;
	}
	public static boolean isPlacing(Level level, BlockPos pos) {
		var context = CURRENT.get();
		return context != null && context.level == level && context.pos.equals(pos);
	}
	@Override
	public void close() {
		if (previous == null) CURRENT.remove();
		else CURRENT.set(previous);
	}
}
