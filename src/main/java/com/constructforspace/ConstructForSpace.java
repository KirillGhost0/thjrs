package com.constructforspace;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.TickEvent;
import java.util.Map;
import java.util.WeakHashMap;

@Mod(ConstructForSpace.ID)
public final class ConstructForSpace {
    public static final String ID = "constructforspace";
    public static final int MAX_COUNT = 2304;
    private static final String REGEN_KEY = ID + ":regeneration";
    private static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.BooleanValue GIVE, DUPLICATE, REGEN, PROTECT, OPS_ONLY;
    private static final ForgeConfigSpec.IntValue LIMIT;
    static {
        var b = new ForgeConfigSpec.Builder();
        GIVE = b.comment("Allow item catalog grants.").define("allowCatalog", true);
        DUPLICATE = b.comment("Allow copying inventory stacks with NBT and Forge capabilities.").define("allowDuplication", true);
        REGEN = b.comment("Allow persistent health restoration.").define("allowRegeneration", true);
        PROTECT = b.comment("Cancel incoming damage when regeneration is active.").define("protectFromDamage", true);
        OPS_ONLY = b.comment("False = all players may use features; true = permission level 2 required.").define("operatorsOnly", false);
        LIMIT = b.defineInRange("maxItemsPerRequest", MAX_COUNT, 1, MAX_COUNT);
        SPEC = b.build();
    }
    private final Map<ServerPlayer, Long> lastAction = new WeakHashMap<>();

    public ConstructForSpace() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, SPEC);
        Packets.register(this::process);
        MinecraftForge.EVENT_BUS.addListener(this::tick);
        MinecraftForge.EVENT_BUS.addListener(this::damage);
        MinecraftForge.EVENT_BUS.addListener(this::clonePlayer);
    }
    public static boolean hasStick(Player player) {
        return player.getMainHandItem().is(Items.STICK) || player.getOffhandItem().is(Items.STICK);
    }
    private static boolean allowed(ServerPlayer player) {
        return !OPS_ONLY.get() || player.hasPermissions(2);
    }
    private static boolean active(ServerPlayer p) {
        return REGEN.get() && allowed(p) && p.getPersistentData().getBoolean(REGEN_KEY);
    }
    private void reply(ServerPlayer p, String status, int inserted, String itemId) {
        Packets.sendToPlayer(p, new Packets.Reply(status, inserted, itemId, active(p)));
    }
    private void process(ServerPlayer p, Packets.Request req) {
        if (!p.isAlive() || p.isSpectator() || !hasStick(p) || !allowed(p)) {
            reply(p, "denied", 0, ""); return;
        }
        if (req.action() == Packets.STATUS) { reply(p, "ready", 0, ""); return; }
        long now = p.serverLevel().getGameTime();
        Long prev = lastAction.get(p);
        if (prev != null && now >= prev && now - prev < 3) { reply(p, "slow", 0, ""); return; }
        lastAction.put(p, now);
        if (req.action() == Packets.REGEN_ON || req.action() == Packets.REGEN_OFF) {
            if (req.action() == Packets.REGEN_ON && !REGEN.get()) { reply(p, "disabled", 0, ""); return; }
            p.getPersistentData().putBoolean(REGEN_KEY, req.action() == Packets.REGEN_ON);
            reply(p, "ready", 0, ""); return;
        }
        if (req.count() < 1 || req.count() > LIMIT.get()) { reply(p, "bad_count", 0, ""); return; }
        ItemStack template;
        if (req.action() == Packets.GIVE) {
            if (!GIVE.get()) { reply(p, "disabled", 0, ""); return; }
            var id = ResourceLocation.tryParse(req.itemId());
            if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) { reply(p, "invalid", 0, ""); return; }
            var item = BuiltInRegistries.ITEM.get(id);
            template = item.getDefaultInstance();
        } else if (req.action() == Packets.DUPLICATE) {
            if (!DUPLICATE.get()) { reply(p, "disabled", 0, ""); return; }
            if (req.slot() < 0 || req.slot() >= 36) { reply(p, "invalid", 0, ""); return; }
            template = p.getInventory().getItem(req.slot()).copy();
            if (!BuiltInRegistries.ITEM.getKey(template.getItem()).toString().equals(req.itemId())) {
                reply(p, "changed", 0, ""); return;
            }
        } else { reply(p, "invalid", 0, ""); return; }
        if (template.isEmpty() || !template.getItem().isEnabled(p.level().enabledFeatures())) {
            reply(p, "invalid", 0, ""); return;
        }
        int inserted = insert(p, template, req.count());
        p.getInventory().setChanged();
        p.containerMenu.broadcastChanges();
        reply(p, inserted == req.count() ? "success" : "full", inserted,
            req.action() == Packets.GIVE ? req.itemId() : "");
    }
    // Explicitly restrict to 36 main inventory slots; never drop items or overwrite existing stacks.
    private int insert(ServerPlayer p, ItemStack template, int count) {
        var inventory = p.getInventory();
        return InventoryFill.insert(new InventoryFill.Slots() {
            @Override public int mergeSpace(int slot) {
                var stack = inventory.getItem(slot);
                if (stack.isEmpty() || !ItemStack.isSameItemSameTags(stack, template) || !stack.areCapsCompatible(template)) return 0;
                return Math.max(0, Math.min(64, stack.getMaxStackSize()) - stack.getCount());
            }
            @Override public boolean empty(int slot) { return inventory.getItem(slot).isEmpty(); }
            @Override public void grow(int slot, int n) { inventory.getItem(slot).grow(n); }
            @Override public void place(int slot, int n) { inventory.setItem(slot, template.copyWithCount(n)); }
        }, count, template.getMaxStackSize());
    }

    private void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer p && p.isAlive() && !p.isSpectator() && active(p)
            && p.getHealth() < p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }
    private void damage(LivingAttackEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && !p.isSpectator() && active(p) && PROTECT.get())
            event.setCanceled(true);
    }
    private void clonePlayer(PlayerEvent.Clone event) {
        if (event.getOriginal().getPersistentData().getBoolean(REGEN_KEY))
            event.getEntity().getPersistentData().putBoolean(REGEN_KEY, true);
    }
}
