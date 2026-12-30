package io.github.forgestove.create_schematic_fix.foundation.util.ae2;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.StackRequirement;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
/** Unlike vanilla Create's multi-container extraction, always request just the remaining amount. */
public final class CableMaterials {
	private CableMaterials() {}

	public static boolean available(Iterable<IItemHandler> inventories, StackRequirement need) {
		return collect(inventories, need, null);
	}

	/** Return the missing stack, or EMPTY on success. Roll back if a handler changed after simulation. */
	public static ItemStack pay(
		Iterable<IItemHandler> inventories, CablePlan plan, Supplier<ItemStack> takeWater, Consumer<ItemStack> overflow
	) {
		List<Withdrawal> taken = new ArrayList<>();
		boolean complete = false;
		try {
			for (StackRequirement need : plan.requirement().getRequiredItems()) {
				if (!collect(inventories, need, taken)) return need.stack;
			}
			ItemStack missing = takeWater.get();
			if (!missing.isEmpty()) return missing;
			complete = true;
			return ItemStack.EMPTY;
		} finally {
			if (!complete) {
				for (Withdrawal w : taken.reversed()) {
					ItemStack left = w.inventory.insertItem(w.slot, w.stack, false);
					if (!left.isEmpty()) left = ItemHandlerHelper.insertItem(w.inventory, left, false);
					if (!left.isEmpty()) overflow.accept(left);
				}
			}
		}
	}

	private static boolean collect(Iterable<IItemHandler> inventories, StackRequirement need, List<Withdrawal> taken) {
		int left = need.stack.getCount();
		for (IItemHandler inventory : inventories) {
			if (inventory == null) continue;
			for (int slot = 0; slot < inventory.getSlots(); slot++) {
				ItemStack found = inventory.extractItem(slot, left, true);
				if (found.isEmpty() || !need.matches(found)) continue;
				if (taken != null) {
					found = inventory.extractItem(slot, Math.min(left, found.getCount()), false);
					if (found.isEmpty()) continue;
					taken.add(new Withdrawal(inventory, slot, found));
					if (!need.matches(found) || found.getCount() > left) return false;
				}
				left -= found.getCount();
				if (left <= 0) return true;
			}
		}
		return false;
	}

	private record Withdrawal(IItemHandler inventory, int slot, ItemStack stack) {}
}
