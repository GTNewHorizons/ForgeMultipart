package codechicken.multipart.scalatraits;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.item.ItemStack;

import codechicken.multipart.TMultiPart;
import codechicken.multipart.TileMultipart;

/** Registered Java trait input that distributes inventory access among multipart inventories. */
public class JInventoryTile extends TileMultipart implements TIInventoryTile {

    private LinkedList<IInventory> invList = new LinkedList<>();

    private InventorySlot[] slotMap = new InventorySlot[0];

    @Override
    public LinkedList<IInventory> invList() {
        return invList;
    }

    @Override
    public void copyFrom(TileMultipart that) {
        super.copyFrom(that);
        if (that instanceof TIInventoryTile) {
            invList = ((TIInventoryTile) that).invList();
            rebuildSlotMap();
        }
    }

    @Override
    public void bindPart(TMultiPart part) {
        super.bindPart(part);
        if (part instanceof IInventory) {
            invList.add((IInventory) part);
            rebuildSlotMap();
        }
    }

    @Override
    public void partRemoved(TMultiPart part, int position) {
        super.partRemoved(part, position);
        if (part instanceof IInventory) {
            invList.remove(part);
            rebuildSlotMap();
        }
    }

    @Override
    public void clearParts() {
        super.clearParts();
        invList.clear();
        slotMap = new InventorySlot[0];
    }

    @Override
    public void refreshInventorySlots() {
        rebuildSlotMap();
    }

    @Override
    public void rebuildSlotMap() {
        int totalSlots = 0;
        for (IInventory inventory : invList) {
            totalSlots += inventory.getSizeInventory();
        }

        InventorySlot[] rebuilt = new InventorySlot[totalSlots];
        int index = 0;
        for (IInventory inventory : invList) {
            int size = inventory.getSizeInventory();
            for (int slot = 0; slot < size; slot++) {
                rebuilt[index++] = new InventorySlot(inventory, slot);
            }
        }
        slotMap = rebuilt;
    }

    @Override
    public int getSizeInventory() {
        return slotMap.length;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        InventorySlot entry = slotMap[slot];
        return entry.inventory().getStackInSlot(entry.slot());
    }

    @Override
    public ItemStack decrStackSize(int slot, int amount) {
        InventorySlot entry = slotMap[slot];
        return entry.inventory().decrStackSize(entry.slot(), amount);
    }

    @Override
    public ItemStack getStackInSlotOnClosing(int slot) {
        InventorySlot entry = slotMap[slot];
        return entry.inventory().getStackInSlotOnClosing(entry.slot());
    }

    @Override
    public void setInventorySlotContents(int slot, ItemStack stack) {
        InventorySlot entry = slotMap[slot];
        entry.inventory().setInventorySlotContents(entry.slot(), stack);
    }

    @Override
    public String getInventoryName() {
        return "Multipart Inventory";
    }

    @Override
    public boolean hasCustomInventoryName() {
        return false;
    }

    @Override
    public int getInventoryStackLimit() {
        return 64;
    }

    @Override
    public boolean isUseableByPlayer(EntityPlayer player) {
        return true;
    }

    @Override
    public void openInventory() {}

    @Override
    public void closeInventory() {}

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        InventorySlot entry = slotMap[slot];
        return entry.inventory().isItemValidForSlot(entry.slot(), stack);
    }

    @Override
    public int[] getAccessibleSlotsFromSide(int side) {
        List<Integer> accessibleSlots = new ArrayList<>();
        int base = 0;
        for (IInventory inventory : invList) {
            if (inventory instanceof ISidedInventory) {
                int[] localSlots = ((ISidedInventory) inventory).getAccessibleSlotsFromSide(side);
                for (int localSlot : localSlots) {
                    accessibleSlots.add(Integer.valueOf(localSlot + base));
                }
            } else {
                for (int localSlot = 0; localSlot < inventory.getSizeInventory(); localSlot++) {
                    accessibleSlots.add(Integer.valueOf(localSlot + base));
                }
            }
            base += inventory.getSizeInventory();
        }

        return JInventoryTileAccess.toIntArray(accessibleSlots);
    }

    @Override
    public boolean canInsertItem(int slot, ItemStack stack, int side) {
        InventorySlot entry = slotMap[slot];
        IInventory inventory = entry.inventory();
        return !(inventory instanceof ISidedInventory)
                || ((ISidedInventory) inventory).canInsertItem(entry.slot(), stack, side);
    }

    @Override
    public boolean canExtractItem(int slot, ItemStack stack, int side) {
        InventorySlot entry = slotMap[slot];
        IInventory inventory = entry.inventory();
        return !(inventory instanceof ISidedInventory)
                || ((ISidedInventory) inventory).canExtractItem(entry.slot(), stack, side);
    }
}

/** One flattened slot: the part inventory and its local slot index. */
final class InventorySlot {

    private final IInventory inventory;
    private final int slot;

    InventorySlot(IInventory inventory, int slot) {
        this.inventory = inventory;
        this.slot = slot;
    }

    IInventory inventory() {
        return inventory;
    }

    int slot() {
        return slot;
    }
}

/** Keeps primitive-array allocation outside the generated trait transformer. */
final class JInventoryTileAccess {

    private JInventoryTileAccess() {}

    static int[] toIntArray(List<Integer> values) {
        int[] result = new int[values.size()];
        for (int index = 0; index < result.length; index++) {
            result[index] = values.get(index).intValue();
        }
        return result;
    }
}
