package com.fourthrunestudio.runemarket;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

@EventBusSubscriber(modid = RuneMarket.ID, value = Dist.CLIENT)
public final class MarketClient {
    @SubscribeEvent
    public static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(MarketPackets.Response.TYPE, (response, context) -> {
            var client = Minecraft.getInstance();
            if (client.player == null) return;
            var view = MarketPackets.JSON.fromJson(response.json(), MarketPackets.View.class);
            if (response.open()) client.gui.setScreen(new MarketScreen(view));
            else if (client.gui.screen() instanceof MarketScreen screen) screen.update(view, response.message());
        });
    }
}
