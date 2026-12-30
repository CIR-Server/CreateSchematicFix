package io.github.forgestove.create_schematic_fix.foundation.mixin.fix.ae2;
import appeng.parts.reporting.AbstractReportingPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(AbstractReportingPart.class)
public interface ReportingPartAccessor {
	@Accessor("spin") void csf$setSpin(byte spin);
}
