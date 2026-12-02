package com.fourthrunestudio.runemarket;

import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

@Mod(RuneMarket.ID)
public final class RuneMarket {
    public static final String ID = "runemarket";
    private static final Identifier WALLET = Identifier.fromNamespaceAndPath("runepurse", "balance");

    public RuneMarket(IEventBus modBus) {
        modBus.addListener(MarketPackets::register);
        NeoForge.EVENT_BUS.addListener(RuneMarket::commands);
    }

    private static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("market").executes(context -> {
            MarketPackets.send(context.getSource().getPlayerOrException(), true, MarketPackets.Request.home(), "");
            return 1;
        }));
    }

    @SuppressWarnings("unchecked")
    private static AttachmentType<Long> wallet() {
        return (AttachmentType<Long>) NeoForgeRegistries.ATTACHMENT_TYPES.getValue(WALLET);
    }

    static long balance(ServerPlayer player) { return player.getData(wallet()); }

    static String act(ServerPlayer player, MarketPackets.Request request) {
        var data = MarketData.get(player);
        String owner = player.getUUID().toString();
        return switch (request.action()) {
            case MarketPackets.PUBLISH -> publish(player, data, owner, request);
            case MarketPackets.BUY -> buy(player, data, owner, request.key());
            case MarketPackets.CANCEL -> cancel(data, owner, request.key());
            case MarketPackets.COLLECT -> collect(player, data, owner, request.key());
            case MarketPackets.PAYOUT -> payout(player, data, owner);
            default -> "";
        };
    }

    private static String publish(ServerPlayer player, MarketData data, String owner, MarketPackets.Request request) {
        int slot = request.slot();
        int count = request.count();
        long unit = request.unit();
        if (slot < 0 || slot >= 36 || count <= 0 || unit <= 0 || unit > Long.MAX_VALUE / count)
            return "Quantité ou prix invalide.";
        var stack = player.getInventory().getItem(slot);
        if (stack.isEmpty() || count > stack.getCount()
                || !BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(request.key()))
            return "L’inventaire a changé. Sélectionne à nouveau l’objet.";
        if (data.lots.size() >= 5000 || data.lots.values().stream().filter(l -> l.owner().equals(owner)).count() >= 30)
            return "Limite d’annonces atteinte.";
        String id = UUID.randomUUID().toString();
        data.lots.put(id, new MarketData.Lot(id, owner, player.getName().getString(), player.getInventory().removeItem(slot, count), unit));
        player.getInventory().setChanged();
        data.setDirty();
        return "Annonce publiée.";
    }

    private static String buy(ServerPlayer player, MarketData data, String owner, String id) {
        var lot = data.lots.get(id);
        if (lot == null) return "Ce lot a déjà été retiré ou acheté.";
        if (lot.owner().equals(owner)) return "Ce lot t’appartient.";
        long total = lot.total();
        long balance = balance(player);
        if (total > balance) return "Solde RunePurse insuffisant.";
        long earnings = data.earnings.getOrDefault(lot.owner(), 0L);
        if (earnings > Long.MAX_VALUE - total) return "Le vendeur doit récupérer ses recettes.";
        player.setData(wallet(), balance - total);
        data.earnings.put(lot.owner(), earnings + total);
        data.deliveries.put(id, new MarketData.Delivery(id, owner, lot.stack()));
        data.history.add(new MarketData.Trade(owner, player.getName().getString(), lot.owner(), lot.seller(),
            lot.stack().getHoverName().getString(), MarketPackets.icon(lot.stack()), lot.stack().getCount(), lot.unit(), System.currentTimeMillis()));
        data.lots.remove(id);
        data.setDirty();
        return "Lot acheté. Disponible dans Retraits.";
    }

    private static String cancel(MarketData data, String owner, String id) {
        var lot = data.lots.get(id);
        if (lot == null || !lot.owner().equals(owner)) return "Annonce introuvable.";
        data.deliveries.put(id, new MarketData.Delivery(id, owner, lot.stack()));
        data.lots.remove(id);
        data.setDirty();
        return "Annonce retirée. Objet disponible dans Retraits.";
    }

    private static String collect(ServerPlayer player, MarketData data, String owner, String id) {
        var delivery = data.deliveries.get(id);
        if (delivery == null || !delivery.owner().equals(owner)) return "Retrait introuvable.";
        var remaining = delivery.stack().copy();
        var inventory = player.getInventory();
        for (int slot = 0; slot < 36 && !remaining.isEmpty(); slot++) {
            var existing = inventory.getItem(slot);
            if (!ItemStack.isSameItemSameComponents(existing, remaining)) continue;
            int count = Math.min(remaining.getCount(), existing.getMaxStackSize() - existing.getCount());
            if (count > 0) {
                existing.grow(count);
                remaining.shrink(count);
            }
        }
        for (int slot = 0; slot < 36 && !remaining.isEmpty(); slot++) {
            if (inventory.getItem(slot).isEmpty())
                inventory.setItem(slot, remaining.split(remaining.getMaxStackSize()));
        }
        if (remaining.getCount() == delivery.stack().getCount()) return "L’inventaire est plein.";
        inventory.setChanged();
        if (remaining.isEmpty()) data.deliveries.remove(id);
        else data.deliveries.put(id, new MarketData.Delivery(id, owner, remaining));
        data.setDirty();
        return remaining.isEmpty() ? "Objet récupéré." : "Retrait partiel. Le reste est conservé.";
    }

    private static String payout(ServerPlayer player, MarketData data, String owner) {
        long earnings = data.earnings.getOrDefault(owner, 0L);
        long balance = balance(player);
        if (earnings == 0) return "Aucune recette à récupérer.";
        if (balance > Long.MAX_VALUE - earnings) return "Portefeuille RunePurse plein.";
        player.setData(wallet(), balance + earnings);
        data.earnings.remove(owner);
        data.setDirty();
        return "Recettes transférées dans RunePurse.";
    }
}
