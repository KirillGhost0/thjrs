package com.constructforspace;

/** Pure insertion algorithm. The adapter owns the actual server inventory and stack metadata. */
final class InventoryFill {
    private InventoryFill() {}
    interface Slots {
        int mergeSpace(int slot);
        boolean empty(int slot);
        void grow(int slot, int n);
        void place(int slot, int n);
    }
    static int insert(Slots slots, int count, int maxStack) {
        if (count < 1 || maxStack < 1) return 0;
        int remaining = count;
        int max = Math.min(64, maxStack);
        for (int i=0; i<36 && remaining>0; i++) {
            int n = Math.min(remaining, Math.min(max, Math.max(0, slots.mergeSpace(i))));
            if (n > 0) { slots.grow(i, n); remaining -= n; }
        }
        for (int i=0; i<36 && remaining>0; i++) {
            if (!slots.empty(i)) continue;
            int n = Math.min(remaining, max);
            slots.place(i, n); remaining -= n;
        }
        return count - remaining;
    }
}
