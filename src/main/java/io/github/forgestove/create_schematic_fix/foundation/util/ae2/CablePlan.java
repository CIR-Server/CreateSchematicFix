package io.github.forgestove.create_schematic_fix.foundation.util.ae2;
import appeng.api.implementations.parts.ICablePart;
import appeng.api.orientation.BlockOrientation;
import appeng.api.orientation.RelativeSide;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartItem;
import appeng.core.definitions.AEItems;
import appeng.parts.reporting.AbstractReportingPart;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.StackRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
/** Recipe for one cable bus. Never retain an uploaded compound or an AE network node. */
public record CablePlan(List<Piece> pieces) {
	public static final CablePlan INVALID = new CablePlan(List.of());
	private static final Set<String> ATTUNED = Set.of("fluid_p2p_tunnel", "item_p2p_tunnel",
		"fe_p2p_tunnel", "light_p2p_tunnel", "redstone_p2p_tunnel");

	public CablePlan {
		pieces = List.copyOf(pieces);
	}

	public record Piece(Direction side, IPartItem<?> part, byte spin, BlockState facade, ItemStack cost) {
		public boolean isFacade() { return facade != null; }
	}

	private static String facadeKey(Direction side) {
		String name = side.getSerializedName();
		return "facade" + Character.toUpperCase(name.charAt(0)) + name.substring(1);
	}

	private static Direction map(Direction side, Mirror mirror, Rotation rotation) {
		return rotation.rotate(mirror.mirror(side));
	}

	/** Read only registered part IDs, panel orientations and facade block states. Reject a bad cell as a unit. */
	@SuppressWarnings("deprecation")
	public static CablePlan decode(CompoundTag data, Mirror mirror, Rotation rotation) {
		if (data == null) return INVALID;
		List<Piece> result = new ArrayList<>();
		ICablePart cable = null;
		if (data.contains("cable")) {
			IPartItem<?> item = part(data.getCompound("cable"));
			if (item == null || !ICablePart.class.isAssignableFrom(item.getPartClass())) return INVALID;
			if (!(item.createPart() instanceof ICablePart center)) return INVALID;
			cable = center;
			result.add(new Piece(null, item, (byte) 0, null, new ItemStack(item)));
		}
		for (Direction side : Direction.values()) {
			String key = side.getSerializedName();
			if (!data.contains(key)) continue;
			CompoundTag tag = data.getCompound(key);
			IPartItem<?> item = part(tag);
			if (item == null || ICablePart.class.isAssignableFrom(item.getPartClass())) return INVALID;
			IPart test = item.createPart();
			if (test == null || test instanceof ICablePart
				|| (cable != null && !test.canBePlacedOn(cable.supportsBuses()))) return INVALID;
			Direction target = map(side, mirror, rotation);
			byte spin = 0;
			if (test instanceof AbstractReportingPart) {
				Direction top = BlockOrientation.get(side, tag.getByte("spin") & 3).getSide(RelativeSide.TOP);
				spin = (byte) BlockOrientation.get(target, map(top, mirror, rotation)).getSpin();
			}
			ResourceLocation id = IPartItem.getId(item);
			// Only ME tunnels have a crafting recipe. AE2 attunement changes the type for free.
			IPartItem<?> payment = id.getNamespace().equals("ae2") && ATTUNED.contains(id.getPath())
				? IPartItem.byId(ResourceLocation.parse("ae2:me_p2p_tunnel")) : item;
			if (payment == null) return INVALID;
			result.add(new Piece(target, item, spin, null, new ItemStack(payment)));
		}
		for (Direction side : Direction.values()) {
			String key = facadeKey(side);
			if (!data.contains(key)) continue;
			if (cable == null || !data.contains(key, Tag.TAG_COMPOUND)) return INVALID;
			BlockState state = BlockState.CODEC.parse(NbtOps.INSTANCE, data.getCompound(key)).result().orElse(null);
			if (state == null || state.isAir()) return INVALID;
			ItemStack stack = AEItems.FACADE.get().createFacadeForItem(new ItemStack(state.getBlock()), false);
			if (stack.isEmpty() || AEItems.FACADE.get().getTextureBlockState(stack).getBlock() != state.getBlock())
				return INVALID;
			// Facades are visual states with no level or block position of their own.
			state = state.mirror(mirror).rotate(rotation);
			result.add(new Piece(map(side, mirror, rotation), null, (byte) 0, state, stack));
		}
		return result.isEmpty() ? INVALID : new CablePlan(result);
	}

	private static IPartItem<?> part(CompoundTag tag) {
		ResourceLocation id = ResourceLocation.tryParse(tag.getString("id"));
		if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return null;
		return IPartItem.byId(id);
	}

	public CompoundTag encode() {
		CompoundTag result = new CompoundTag();
		for (Piece piece : pieces) {
			if (piece.isFacade()) {
				result.put(facadeKey(piece.side()), BlockState.CODEC.encodeStart(NbtOps.INSTANCE, piece.facade()).getOrThrow());
			} else {
				CompoundTag tag = new CompoundTag();
				tag.putString("id", IPartItem.getId(piece.part()).toString());
				if (piece.spin() != 0) tag.putByte("spin", piece.spin());
				result.put(piece.side() == null ? "cable" : piece.side().getSerializedName(), tag);
			}
		}
		return result;
	}

	public ItemRequirement requirement() {
		if (pieces.isEmpty()) return ItemRequirement.INVALID;
		List<StackRequirement> grouped = new ArrayList<>();
		nextPiece: for (Piece piece : pieces) {
			for (StackRequirement req : grouped) {
				if (req.matches(piece.cost())) {
					req.stack.grow(1);
					continue nextPiece;
				}
			}
			grouped.add(new Cost(piece.cost().copy()));
		}
		return new ItemRequirement(grouped);
	}

	public static final class Cost extends ItemRequirement.StrictNbtStackRequirement {
		Cost(ItemStack stack) {
			super(stack, ItemRequirement.ItemUseType.CONSUME);
		}
	}
}
