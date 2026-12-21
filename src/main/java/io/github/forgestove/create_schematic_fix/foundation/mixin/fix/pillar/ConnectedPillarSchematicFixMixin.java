package io.github.forgestove.create_schematic_fix.foundation.mixin.fix.pillar;
import com.simibubi.create.content.decoration.palettes.ConnectedPillarBlock;
import com.simibubi.create.content.decoration.palettes.LayeredBlock;
import io.github.forgestove.create_schematic_fix.CSF;
import io.github.forgestove.create_schematic_fix.foundation.util.SchematicPlacementContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.UnaryOperator;
@Mixin(ConnectedPillarBlock.class)
public abstract class ConnectedPillarSchematicFixMixin extends LayeredBlock {
	protected ConnectedPillarSchematicFixMixin(Properties properties) {
		super(properties);
	}
	@Unique
	private static BlockState csf$transformConnections(BlockState from, BlockState to, UnaryOperator<Direction> directionMap) {
		var axis = from.getValue(AXIS);
		for (var direction : Direction.values()) {
			if (direction.getAxis() == axis) continue;
			var property = ConnectedPillarBlock.connection(axis, direction);
			if (property == null) continue;
			to = ConnectedPillarBlock.setConnection(to, directionMap.apply(direction), from.getValue(property));
		}
		return to;
	}
	@Inject(method = "onPlace", at = @At("HEAD"), cancellable = true)
	private void skipTickWhenPlacing(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving, CallbackInfo ci) {
		if (CSF.serverConfig.fix.pillarFix && SchematicPlacementContext.isPlacing(level, pos)) ci.cancel();
	}
	@Override
	protected @NotNull BlockState rotate(@NotNull BlockState state, @NotNull Rotation rotation) {
		var rotated = super.rotate(state, rotation);
		if (rotation == Rotation.NONE || !CSF.serverConfig.fix.pillarFix) return rotated;
		return csf$transformConnections(state, rotated, rotation::rotate);
	}
	@Override
	protected @NotNull BlockState mirror(@NotNull BlockState state, @NotNull Mirror mirror) {
		var mirrored = super.mirror(state, mirror);
		if (mirror == Mirror.NONE || !CSF.serverConfig.fix.pillarFix) return mirrored;
		return csf$transformConnections(state, mirrored, mirror::mirror);
	}
}
