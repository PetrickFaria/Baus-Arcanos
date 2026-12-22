package br.com.petrickfaria.stackpack.sort;

import java.util.List;
import net.minecraft.world.inventory.Slot;

/** Compile-only declarations of Stackpack's public storage sorting interface. */
public interface StorageSortAccess {
    List<Slot> stackpack$storageSlots();
    List<Slot> stackpack$storageGrid();
    int stackpack$storageSelection();
}
