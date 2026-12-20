package io.github.forgestove.create_schematic_fix;
import io.github.forgestove.flexconfig.api.ConfigType;
import io.github.forgestove.flexconfig.api.annotation.Category;
import io.github.forgestove.flexconfig.api.annotation.Config;
@Config(value = CSF.ID, type = ConfigType.CLIENT)
public class CSFClientConfig {
	@Category public Fix fix = new Fix();
	@Category public Extra extra = new Extra();
	public static class Fix {
		public boolean copycatPanelFix = true;
	}
	public static class Extra {
		public boolean fluidRender = true;
	}
}
