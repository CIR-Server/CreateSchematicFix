package io.github.forgestove.create_schematic_fix.foundation.util.ae2;
import appeng.block.networking.CableBusBlock;
import com.mojang.logging.LogUtils;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.Map;
/** Transient, scoped to a single cannon. Runs after Create's processors, before the virtual level loads BEs. */
public final class CableCapture extends StructureProcessor {
	private static final Logger LOGGER = LogUtils.getLogger();
	private final Map<BlockPos, CablePlan> plans = new HashMap<>();
	private boolean warned;

	public CablePlan at(BlockPos pos) { return plans.get(pos); }

	@Override
	public StructureBlockInfo process(
		LevelReader level, BlockPos origin, BlockPos pivot, StructureBlockInfo raw,
		StructureBlockInfo info, StructurePlaceSettings settings, StructureTemplate template
	) {
		if (!(info.state().getBlock() instanceof CableBusBlock)) {
			if (!plans.isEmpty()) plans.remove(info.pos());
			return info;
		}
		CablePlan plan = CablePlan.INVALID;
		try {
			plan = CablePlan.decode(info.nbt(), settings.getMirror(), settings.getRotation());
		} catch (RuntimeException exception) {
			if (!warned) LOGGER.warn("Failed to read AE2 cable parts at {}", info.pos(), exception);
			warned = true;
		}
		if (plan == CablePlan.INVALID && !warned) {
			warned = true;
			LOGGER.warn("Skipping incomplete or unsupported AE2 cable data at {}. Check the uploaded schematic.", info.pos());
		}
		plans.put(info.pos().immutable(), plan);
		// The original tag can contain storage, patterns, enchanted planes and live grid data.
		// Leaving it out also avoids activating a cable network in the simulated schematic world.
		return new StructureBlockInfo(info.pos(), info.state(), null);
	}

	@Override
	protected StructureProcessorType<?> getType() {
		throw new UnsupportedOperationException("In-memory cannon processor");
	}

	public interface Owner {
		void csf$setCannon(SchematicannonBlockEntity cannon);
		CablePlan csf$cablePlan(BlockPos pos);
	}
}
