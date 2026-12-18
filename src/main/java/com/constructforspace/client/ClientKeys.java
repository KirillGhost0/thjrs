package com.constructforspace.client;

import com.constructforspace.ConstructForSpace;
import com.constructforspace.Packets;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid=ConstructForSpace.ID, value=Dist.CLIENT, bus=EventBusSubscriber.Bus.MOD)
public final class ClientKeys {
    private static KeyMapping open;
    @SubscribeEvent public static void register(RegisterKeyMappingsEvent event) {
        open = new KeyMapping("key.constructforspace.open", KeyConflictContext.IN_GAME, KeyModifier.ALT,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F, "key.categories.constructforspace");
        event.register(open);
        Packets.clientReply = reply -> {
            if (Minecraft.getInstance().screen instanceof CatalogScreen s) s.acceptReply(reply);
        };
    }
    @EventBusSubscriber(modid=ConstructForSpace.ID, value=Dist.CLIENT, bus=EventBusSubscriber.Bus.FORGE)
    public static final class Ticks {
        @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END || open == null) return;
            while (open.consumeClick()) {
                var mc = Minecraft.getInstance();
                if (mc.screen == null && mc.player != null && ConstructForSpace.hasStick(mc.player) && !mc.player.isSpectator())
                    mc.setScreen(new CatalogScreen());
            }
        }
    }
}
