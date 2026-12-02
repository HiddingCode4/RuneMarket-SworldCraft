package com.fourthrunestudio.runemarket;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

final class MarketData extends SavedData {
    record Lot(String id, String owner, String seller, ItemStack stack, long unit) {
        static final Codec<Lot> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(Lot::id),
            Codec.STRING.fieldOf("owner").forGetter(Lot::owner),
            Codec.STRING.fieldOf("seller").forGetter(Lot::seller),
            ItemStack.CODEC.fieldOf("stack").forGetter(Lot::stack),
            Codec.LONG.fieldOf("unit").forGetter(Lot::unit)
        ).apply(i, Lot::new));

        long total() { return Math.multiplyExact(unit, stack.getCount()); }
    }

    record Delivery(String id, String owner, ItemStack stack) {
        static final Codec<Delivery> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(Delivery::id),
            Codec.STRING.fieldOf("owner").forGetter(Delivery::owner),
            ItemStack.CODEC.fieldOf("stack").forGetter(Delivery::stack)
        ).apply(i, Delivery::new));
    }

    record Trade(String buyer, String buyerName, String seller, String sellerName,
                 String item, String icon, int count, long unit, long date) {
        static final Codec<Trade> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("buyer").forGetter(Trade::buyer),
            Codec.STRING.fieldOf("buyerName").forGetter(Trade::buyerName),
            Codec.STRING.fieldOf("seller").forGetter(Trade::seller),
            Codec.STRING.fieldOf("sellerName").forGetter(Trade::sellerName),
            Codec.STRING.fieldOf("item").forGetter(Trade::item),
            Codec.STRING.optionalFieldOf("icon", "").forGetter(Trade::icon),
            Codec.INT.fieldOf("count").forGetter(Trade::count),
            Codec.LONG.fieldOf("unit").forGetter(Trade::unit),
            Codec.LONG.fieldOf("date").forGetter(Trade::date)
        ).apply(i, Trade::new));
    }

    private static final Codec<MarketData> CODEC = RecordCodecBuilder.create(i -> i.group(
        Lot.CODEC.listOf().fieldOf("lots").forGetter(d -> List.copyOf(d.lots.values())),
        Delivery.CODEC.listOf().fieldOf("deliveries").forGetter(d -> List.copyOf(d.deliveries.values())),
        Trade.CODEC.listOf().fieldOf("history").forGetter(d -> List.copyOf(d.history)),
        Codec.unboundedMap(Codec.STRING, Codec.LONG).fieldOf("earnings").forGetter(d -> d.earnings)
    ).apply(i, MarketData::new));

    private static final SavedDataType<MarketData> TYPE = new SavedDataType<>(
        Identifier.fromNamespaceAndPath(RuneMarket.ID, "market"),
        () -> new MarketData(List.of(), List.of(), List.of(), Map.of()), CODEC,
        DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    final Map<String, Lot> lots = new LinkedHashMap<>();
    final Map<String, Delivery> deliveries = new LinkedHashMap<>();
    final List<Trade> history;
    final Map<String, Long> earnings;

    private MarketData(List<Lot> lots, List<Delivery> deliveries, List<Trade> history, Map<String, Long> earnings) {
        lots.forEach(lot -> this.lots.put(lot.id(), lot));
        deliveries.forEach(delivery -> this.deliveries.put(delivery.id(), delivery));
        this.history = new ArrayList<>(history);
        this.earnings = new LinkedHashMap<>(earnings);
    }

    static MarketData get(ServerPlayer player) {
        return player.level().getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }
}
