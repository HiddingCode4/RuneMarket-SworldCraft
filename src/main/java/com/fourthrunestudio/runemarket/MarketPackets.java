package com.fourthrunestudio.runemarket;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

final class MarketPackets {
    static final Gson JSON = new Gson();
    static final int HOME = 0, OFFERS = 1, SELL = 2, MINE = 3, HISTORY = 4, CLAIMS = 5;
    static final int PUBLISH = 1, BUY = 2, CANCEL = 3, COLLECT = 4, PAYOUT = 5;
    static final int PAGE_SIZE = 6;

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Response.TYPE, Response.CODEC);
        registrar.playToServer(Request.TYPE, Request.CODEC, (request, context) -> {
            if (context.player() instanceof ServerPlayer player)
                send(player, false, request, RuneMarket.act(player, request));
        });
    }

    static void send(ServerPlayer player, boolean open, Request request, String status) {
        var data = MarketData.get(player);
        String owner = player.getUUID().toString();
        String query = request.query().strip().toLowerCase(Locale.ROOT);
        var entries = new ArrayList<Row>();
        switch (request.tab()) {
            case OFFERS, MINE -> {
                for (var lot : data.lots.values()) {
                    boolean mine = lot.owner().equals(owner);
                    if (mine != (request.tab() == MINE)) continue;
                    if (request.tab() == OFFERS && request.category() != 0 && category(lot.stack()) != request.category())
                        continue;
                    String item = name(lot.stack());
                    String icon = icon(lot.stack());
                    if (request.tab() == OFFERS && !query.isEmpty()
                        && !(item + " " + icon + " " + lot.seller()).toLowerCase(Locale.ROOT).contains(query)) continue;
                    entries.add(new Row(lot.id(), item, icon, lot.seller(), lot.stack().getCount(),
                        lot.unit(), 0, 0, mine, List.of()));
                }
                if (request.order() == 1) entries.sort(Comparator.comparingLong(Row::unit));
                else if (request.order() == 2) entries.sort(Comparator.comparingLong(Row::unit).reversed());
                else java.util.Collections.reverse(entries);
            }
            case HISTORY -> {
                for (int i = data.history.size() - 1; i >= 0; i--) {
                    var trade = data.history.get(i);
                    boolean buy = trade.buyer().equals(owner);
                    if (!buy && !trade.seller().equals(owner)) continue;
                    if ((request.order() == 1 && !buy) || (request.order() == 2 && buy)) continue;
                    entries.add(new Row("", title(trade.item()), trade.icon(), buy ? trade.sellerName() : trade.buyerName(),
                        trade.count(), trade.unit(), trade.date(), buy ? -1 : 1, false, List.of()));
                }
            }
            case CLAIMS -> {
                for (var delivery : data.deliveries.values()) {
                    if (!delivery.owner().equals(owner)) continue;
                    entries.add(new Row(delivery.id(), name(delivery.stack()), icon(delivery.stack()), "",
                        delivery.stack().getCount(), 0, 0, 0, true, List.of()));
                }
            }
            default -> { }
        }
        int limit = Math.max(0, entries.size() - PAGE_SIZE);
        int start = Math.clamp(request.offset(), 0, limit);
        var visible = entries.subList(start, Math.min(start + PAGE_SIZE, entries.size())).stream().map(row -> {
            ItemStack stack = switch (request.tab()) {
                case OFFERS, MINE -> data.lots.get(row.id()).stack();
                case CLAIMS -> data.deliveries.get(row.id()).stack();
                default -> ItemStack.EMPTY;
            };
            if (stack.isEmpty()) return row;
            var details = stack.getTooltipLines(Item.TooltipContext.of(player.level()), player, TooltipFlag.NORMAL)
                .stream().limit(10).map(component -> title(component.getString())).toList();
            return new Row(row.id(), row.item(), row.icon(), row.player(), row.count(), row.unit(),
                row.date(), row.direction(), row.mine(), details);
        }).toList();
        long earnings = data.earnings.getOrDefault(owner, 0L);
        var view = new View(request.tab(), request.sequence(), start, limit, RuneMarket.balance(player), earnings, visible);
        PacketDistributor.sendToPlayer(player, new Response(open, status, JSON.toJson(view)));
    }

    private static int category(ItemStack stack) {
        if (stack.getItem() instanceof BlockItem) return 1;
        if (stack.has(DataComponents.EQUIPPABLE) || stack.has(DataComponents.TOOL)
                || stack.has(DataComponents.WEAPON)) return 2;
        if (stack.has(DataComponents.FOOD)) return 3;
        return 4;
    }

    static String icon(ItemStack stack) { return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(); }
    private static String name(ItemStack stack) { return title(stack.getHoverName().getString()); }
    private static String title(String text) {
        return text.length() <= 150 ? text : text.substring(0, 150);
    }

    record Row(String id, String item, String icon, String player, int count,
               long unit, long date, int direction, boolean mine, List<String> details) {
        long total() { return unit * count; }
    }

    record View(int tab, int sequence, int offset, int limit, long balance, long earnings, List<Row> rows) {}

    record Request(int action, int tab, int sequence, int offset, int order, int category, String query,
                   String key, int slot, int count, long unit) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RuneMarket.ID, "request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.of((buf, r) -> {
            buf.writeByte(r.action);
            buf.writeByte(r.tab);
            buf.writeVarInt(r.sequence);
            buf.writeVarInt(r.offset);
            buf.writeByte(r.order);
            buf.writeByte(r.category);
            buf.writeUtf(r.query, 64);
            buf.writeUtf(r.key, 256);
            buf.writeVarInt(r.slot);
            buf.writeVarInt(r.count);
            buf.writeVarLong(r.unit);
        }, buf -> new Request(buf.readUnsignedByte(), buf.readUnsignedByte(), buf.readVarInt(), buf.readVarInt(),
            buf.readUnsignedByte(), buf.readUnsignedByte(), buf.readUtf(64), buf.readUtf(256), buf.readVarInt(), buf.readVarInt(), buf.readVarLong()));
        static Request home() { return new Request(0, HOME, 0, 0, 0, 0, "", "", 0, 0, 0); }
        @Override public Type<Request> type() { return TYPE; }
    }

    record Response(boolean open, String message, String json) implements CustomPacketPayload {
        static final Type<Response> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RuneMarket.ID, "response"));
        static final StreamCodec<FriendlyByteBuf, Response> CODEC = StreamCodec.of((buf, r) -> {
            buf.writeBoolean(r.open);
            buf.writeUtf(r.message, 256);
            buf.writeUtf(r.json, 16384);
        }, buf -> new Response(buf.readBoolean(), buf.readUtf(256), buf.readUtf(16384)));
        @Override public Type<Response> type() { return TYPE; }
    }
}
