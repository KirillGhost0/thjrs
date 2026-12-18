package com.constructforspace;
import java.util.Arrays;

public final class InventoryFillTest {
    static final class Slots implements InventoryFill.Slots {
        final int[] counts = new int[41];
        final boolean[] incompatible = new boolean[41];
        final int max;
        Slots(int max) { this.max=max; }
        public int mergeSpace(int i) { return counts[i] == 0 || incompatible[i] ? 0 : max-counts[i]; }
        public boolean empty(int i) { return counts[i]==0; }
        public void grow(int i, int n) { check(i<36 && !incompatible[i] && counts[i]+n<=max); counts[i]+=n; }
        public void place(int i, int n) { check(i<36 && counts[i]==0 && n<=max); counts[i]=n; }
    }
    static void check(boolean b) { if (!b) throw new AssertionError(); }
    public static void main(String[] args) {
        var a=new Slots(64);
        check(InventoryFill.insert(a,2304,64)==2304 && a.counts[35]==64 && a.counts[36]==0);
        check(InventoryFill.insert(a,1,64)==0);
        var b=new Slots(64); b.counts[0]=63; b.counts[1]=5; b.incompatible[1]=true;
        check(InventoryFill.insert(b,65,64)==65 && b.counts[0]==64 && b.counts[1]==5 && b.counts[2]==64);
        var c=new Slots(16); check(InventoryFill.insert(c,33,16)==33 && c.counts[0]==16 && c.counts[1]==16 && c.counts[2]==1);
        var d=new Slots(1); check(InventoryFill.insert(d,2304,1)==36 && d.counts[35]==1 && d.counts[36]==0);
        var e=new Slots(64); Arrays.fill(e.counts,64); e.counts[15]=62; e.counts[36]=1;
        check(InventoryFill.insert(e,100,64)==2 && e.counts[15]==64 && e.counts[36]==1);
        var f=new Slots(64); check(InventoryFill.insert(f,0,64)==0 && InventoryFill.insert(f,-1,64)==0 && InventoryFill.insert(f,1,0)==0);
        System.out.println("PASS: 6 inventory scenarios; full/partial, metadata mismatch adapter, stack sizes 1/16/64, protected slots, invalid input.");
    }
}
