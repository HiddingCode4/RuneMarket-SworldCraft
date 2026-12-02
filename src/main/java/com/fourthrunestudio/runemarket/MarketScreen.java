package com.fourthrunestudio.runemarket;

import static com.fourthrunestudio.runemarket.MarketPackets.*;

import java.text.NumberFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

final class MarketScreen extends Screen {
    private static final String[] TABS = {"Accueil", "Acheter", "Vendre", "Mes annonces", "Historique", "Retraits"};
    private static final int[] TAB_WIDTHS = {43, 45, 44, 75, 62, 52};
    private static final String[] SORT = {"Récents", "Prix croissant", "Prix décroissant"};
    private static final String[] CATEGORIES = {"Catégories", "Blocs", "Équipement", "Nourriture", "Autres"};
    private static final String[] FILTER = {"Tout", "Achats", "Ventes"};
    private static final int CREAM = 0xffeee6d4;
    private static final int CYAN = 0xff92f3f0;
    private static final int PANEL_WIDTH = 350;
    private static final int PANEL_HEIGHT = 234;
    private static final int ROW_Y = 88;
    private static final int ROW_HEIGHT = 16;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM HH:mm").withZone(ZoneId.systemDefault());
    private static final NumberFormat AMOUNT = NumberFormat.getIntegerInstance(Locale.FRANCE);

    private View view;
    private int tab, order, category, sequence, offset;
    private int left, top;
    private boolean pending;
    private int pendingTicks;
    private String status = "", query = "", selected = "";
    private int saleSlot = -1;
    private String saleCount = "1", salePrice = "";
    private EditBox search, quantity, price;

    MarketScreen(View initial) {
        super(Component.literal("Marché runique"));
        view = initial;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override protected void init() {
        left = (width - PANEL_WIDTH) / 2;
        top = (height - PANEL_HEIGHT) / 2;
        rebuild();
    }

    void update(View incoming, String message) {
        if (incoming.sequence() != sequence || incoming.tab() != tab) return;
        pending = false;
        view = incoming;
        offset = view.offset();
        if (!message.isEmpty()) status = message;
        boolean keepSearch = tab == OFFERS && search != null && getFocused() == search;
        int cursor = keepSearch ? search.getCursorPosition() : 0;
        rebuild();
        if (keepSearch) {
            setFocused(search);
            search.setCursorPosition(cursor);
        }
    }

    @Override public void tick() {
        if (pending && ++pendingTicks >= 100) {
            pending = false;
            status = "Réponse tardive. Actualise avant de réessayer.";
            rebuild();
        }
    }

    private void send(int action, String key, int slot, int count, long unit) {
        if (pending) return;
        if (action != 0) {
            pending = true;
            pendingTicks = 0;
            status = "Transaction en cours…";
            rebuild();
        }
        ClientPacketDistributor.sendToServer(new Request(action, tab, ++sequence, offset, order, category, query, key, slot, count, unit));
    }

    private void refresh() { send(0, "", 0, 0, 0); }

    private void open(int target) {
        if (pending || tab == target) return;
        tab = target;
        order = 0;
        category = 0;
        offset = 0;
        selected = "";
        status = "";
        rebuild();
        refresh();
    }

    private Button button(int x, int y, int w, String label, Runnable action, boolean enabled) {
        Button widget = MarketWidgets.button(font, left + x, top + y, w, Component.literal(label), action);
        widget.active = enabled && !pending;
        return addRenderableWidget(widget);
    }

    private EditBox field(int x, int y, int w, String label, String value, int max) {
        var box = new EditBox(font, left + x, top + y, w, 18, Component.literal(label));
        box.setMaxLength(max);
        box.setHint(Component.literal(label));
        box.setValue(value);
        box.setEditable(!pending);
        return addRenderableWidget(box);
    }

    private void rebuild() {
        clearWidgets();
        int tabX = 12;
        for (int i = 0; i < TABS.length; i++) {
            int target = i;
            int tabWidth = TAB_WIDTHS[i];
            button(tabX, 28, tabWidth, TABS[i], () -> open(target), tab != i);
            tabX += tabWidth + 1;
        }
        switch (tab) {
            case HOME -> {
                button(38, 89, 130, "Parcourir les offres", () -> open(OFFERS), true);
                button(182, 89, 130, "Mettre en vente", () -> open(SELL), true);
                button(38, 119, 130, "Historique", () -> open(HISTORY), true);
                button(182, 119, 130, "Objets et gains", () -> open(CLAIMS), true);
            }
            case SELL -> {
                for (int slot = 0; slot < 36; slot++) {
                    int index = slot;
                    button(15 + slot % 9 * 20, 91 + slot / 9 * 20, 19, "",
                        () -> choose(index), !stack(slot).isEmpty());
                }
                quantity = field(242, 98, 88, "Quantité", saleCount, 9);
                price = field(242, 125, 88, "Prix unitaire", salePrice, 19);
                quantity.setResponder(value -> saleCount = value);
                price.setResponder(value -> salePrice = value);
                button(196, 179, 134, "Publier l’annonce", this::publish, saleSlot >= 0);
            }
            case OFFERS, MINE, HISTORY, CLAIMS -> listControls();
            default -> { }
        }
        button(265, 205, 67, "Actualiser", this::refresh, true);
    }

    private void listControls() {
        if (tab == OFFERS) {
            search = field(14, 53, 110, "Objet ou vendeur…", query, 64);
            search.setResponder(value -> {
                query = value;
                offset = 0;
                selected = "";
                refresh();
            });
            button(127, 53, 68, CATEGORIES[category], () -> {
                category = (category + 1) % CATEGORIES.length;
                offset = 0;
                selected = "";
                rebuild();
                refresh();
            }, true);
            button(198, 53, 91, SORT[order], this::nextOrder, true);
        }
        if (tab == HISTORY) {
            for (int i = 0; i < FILTER.length; i++) {
                int filter = i;
                button(14 + i * 60, 53, 58, FILTER[i], () -> applyOrder(filter), order != i);
            }
        }
        if (tab == CLAIMS)
            button(202, 53, 130, "Encaisser les recettes", () -> send(PAYOUT, "", 0, 0, 0), view.earnings() > 0);
        if (tab != HISTORY) {
            var row = selectedRow();
            String label = switch (tab) {
                case OFFERS -> row == null ? "Acheter le lot" : "Acheter · " + amount(row.total());
                case MINE -> "Retirer l’annonce";
                default -> "Récupérer l’objet";
            };
            int action = switch (tab) {
                case OFFERS -> BUY;
                case MINE -> CANCEL;
                default -> COLLECT;
            };
            button(211, 184, 121, label, () -> send(action, row.id(), 0, 0, 0),
                row != null && (tab != OFFERS || !row.mine()));
        }
        button(313, 53, 19, "↑", () -> scroll(-PAGE_SIZE), tab != CLAIMS && view.tab() == tab && offset > 0);
        button(292, 53, 19, "↓", () -> scroll(PAGE_SIZE), tab != CLAIMS && view.tab() == tab && offset < view.limit());
    }

    private void nextOrder() { applyOrder((order + 1) % SORT.length); }

    private void applyOrder(int newOrder) {
        order = newOrder;
        offset = 0;
        selected = "";
        rebuild();
        refresh();
    }

    private void choose(int slot) {
        saleSlot = slot;
        saleCount = Integer.toString(stack(slot).getCount());
        rebuild();
    }

    private ItemStack stack(int slot) {
        if (slot < 0 || minecraft.player == null) return ItemStack.EMPTY;
        return minecraft.player.getInventory().getItem(slot);
    }

    private long positive(String raw) {
        try { return Math.max(0, Long.parseLong(raw)); }
        catch (NumberFormatException ignored) { return 0; }
    }

    private long saleTotal() {
        long count = positive(saleCount);
        long unit = positive(salePrice);
        if (count < 1 || count > stack(saleSlot).getCount() || unit > Long.MAX_VALUE / count) return 0;
        return count * unit;
    }

    private void publish() {
        var stack = stack(saleSlot);
        if (saleTotal() <= 0 || stack.isEmpty()) {
            status = "Renseigne une quantité disponible et un prix positif.";
            return;
        }
        send(PUBLISH, icon(stack), saleSlot, (int) positive(saleCount), positive(salePrice));
    }

    private Row selectedRow() {
        if (view.tab() != tab || selected.isEmpty()) return null;
        return view.rows().stream().filter(row -> row.id().equals(selected)).findFirst().orElse(null);
    }

    private boolean isList() { return tab == OFFERS || tab == MINE || tab == HISTORY || tab == CLAIMS; }

    private void scroll(int movement) {
        if (view.tab() != tab || pending) return;
        int target = Math.clamp(offset + movement, 0, view.limit());
        if (target == offset) return;
        offset = target;
        selected = "";
        refresh();
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (isList() && vertical != 0 && x >= left && x <= left + PANEL_WIDTH
                && y >= top + ROW_Y && y < top + ROW_Y + PAGE_SIZE * ROW_HEIGHT) {
            scroll(vertical < 0 ? 1 : -1);
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        double x = event.x() - left;
        double y = event.y() - top - ROW_Y;
        if (event.button() != 0 || !isList() || view.tab() != tab || pending || x < 14 || x > 332 || y < 0)
            return false;
        if (x >= 325 && y < PAGE_SIZE * ROW_HEIGHT && view.limit() > 0) {
            scroll((int) Math.round(view.limit() * y / (PAGE_SIZE * ROW_HEIGHT - 1)) - offset);
            return true;
        }
        int index = (int) y / ROW_HEIGHT;
        if (index >= view.rows().size() || tab == HISTORY) return false;
        selected = view.rows().get(index).id();
        rebuild();
        return true;
    }

    private static String amount(long value) { return AMOUNT.format(value); }

    private void text(GuiGraphicsExtractor graphics, String value, int x, int y, int max, int color) {
        graphics.text(font, font.plainSubstrByWidth(value, max), left + x, top + y, color);
    }

    private void rightAligned(GuiGraphicsExtractor graphics, String value, int right, int y, int max, int color) {
        String clipped = font.plainSubstrByWidth(value, max);
        graphics.text(font, clipped, left + right - font.width(clipped), top + y, color);
    }

    private void drawItem(GuiGraphicsExtractor graphics, String id, int x, int y) {
        if (id.isEmpty()) return;
        var item = BuiltInRegistries.ITEM.getValue(Identifier.parse(id));
        if (item != null) graphics.item(new ItemStack(item), left + x, top + y);
    }

    private void drawCoin(GuiGraphicsExtractor graphics, int x, int y) {
        drawItem(graphics, "runepurse:rune_coin", x, y);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        extractTransparentBackground(graphics);
        MarketWidgets.frame(graphics, left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, left + 175);
        if (tab != OFFERS && tab != HISTORY) {
            drawCoin(graphics, 15, 54);
            text(graphics, amount(view.balance()) + " runes", 34, 58, 158, CYAN);
        }
        if (tab == CLAIMS) text(graphics, "Recettes : " + amount(view.earnings()), 18, 74, 175, CYAN);
        if (tab == SELL) {
            text(graphics, "Inventaire", 16, 77, 165, CREAM);
            text(graphics, "Quantité", 197, 103, 44, CREAM);
            text(graphics, "Prix/u", 197, 130, 44, CREAM);
            text(graphics, stack(saleSlot).getHoverName().getString(), 197, 78, 136, CREAM);
            long total = saleTotal();
            drawCoin(graphics, 196, 152);
            text(graphics, total <= 0 ? "Total : —" : "Total : " + amount(total), 216, 156, 115, CYAN);
        }
        if (isList()) drawRows(graphics, mouseX, mouseY);
        text(graphics, status, 16, 211, 240, CYAN);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        if (tab == SELL) {
            for (int slot = 0; slot < 36; slot++) {
                int x = left + 16 + slot % 9 * 20;
                int y = top + 92 + slot / 9 * 20;
                if (slot == saleSlot) graphics.outline(x - 1, y - 1, 19, 18, CYAN);
                var stack = stack(slot);
                if (stack.isEmpty()) continue;
                graphics.item(stack, x, y);
                graphics.itemDecorations(font, stack, x, y);
                if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16)
                    graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
            }
        }
    }

    private void drawRows(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (tab == HISTORY) {
            text(graphics, "Date / type", 17, 77, 95, CYAN);
            text(graphics, "Objet", 124, 77, 126, CYAN);
            text(graphics, "Joueur", 218, 77, 65, CYAN);
            rightAligned(graphics, "Montant", 321, 77, 52, CYAN);
        } else if (tab != CLAIMS) {
            text(graphics, "Objet", 34, 77, 109, CYAN);
            text(graphics, "Vendeur", 143, 77, 59, CYAN);
            rightAligned(graphics, "Qté", 222, 77, 22, CYAN);
            rightAligned(graphics, "Prix/u", 269, 77, 42, CYAN);
            rightAligned(graphics, "Total", 321, 77, 47, CYAN);
        }
        if (view.tab() != tab || view.rows().isEmpty()) {
            text(graphics, view.tab() != tab ? "Chargement…" : tab == OFFERS ? "Aucune offre d’un autre joueur." : "Aucune entrée.", 20, 97, 280, CREAM);
            return;
        }
        for (int i = 0; i < view.rows().size(); i++) {
            var row = view.rows().get(i);
            int y = ROW_Y + i * ROW_HEIGHT;
            boolean highlight = !selected.isEmpty() && row.id().equals(selected);
            boolean hovered = mouseX >= left + 14 && mouseX < left + 324 && mouseY >= top + y && mouseY < top + y + ROW_HEIGHT;
            graphics.fill(left + 14, top + y, left + 324, top + y + 15,
                highlight ? 0xff164849 : hovered ? 0xff26363e : (i % 2 == 0 ? 0xff171f28 : 0xff121920));
            if (hovered) {
                var details = new java.util.ArrayList<Component>();
                if (row.details().isEmpty()) details.add(Component.literal(row.item()));
                else row.details().forEach(line -> details.add(Component.literal(line)));
                if (!row.player().isEmpty()) details.add(Component.literal(row.player()));
                if (tab != CLAIMS)
                    details.add(Component.literal(row.count() + " × " + amount(row.unit()) + " = " + amount(row.total()) + " runes"));
                graphics.setComponentTooltipForNextFrame(font, details, mouseX, mouseY);
            }
            if (tab == HISTORY) {
                text(graphics, DATE.format(Instant.ofEpochMilli(row.date())) + (row.direction() < 0 ? " Achat" : " Vente"),
                    17, y + 4, 97, CREAM);
                drawItem(graphics, row.icon(), 109, y);
                text(graphics, row.count() + " × " + row.item(), 126, y + 4, 89, CREAM);
                text(graphics, row.player(), 218, y + 4, 52, CREAM);
                drawCoin(graphics, 267, y);
                rightAligned(graphics, (row.direction() < 0 ? "−" : "+") + amount(row.total()), 321, y + 4, 36, CYAN);
            } else {
                drawItem(graphics, row.icon(), 17, y);
                text(graphics, row.item(), 35, y + 4, 105, CREAM);
                text(graphics, row.player(), 143, y + 4, 52, CREAM);
                rightAligned(graphics, Integer.toString(row.count()), 222, y + 4, 22, CREAM);
                if (tab != CLAIMS) {
                    rightAligned(graphics, amount(row.unit()), 269, y + 4, 42, CREAM);
                    rightAligned(graphics, amount(row.total()), 321, y + 4, 47, CYAN);
                }
            }
        }
        if (view.limit() > 0) {
            graphics.fill(left + 326, top + ROW_Y, left + 332, top + ROW_Y + 96, 0xff13191e);
            int thumb = Math.max(10, 96 * PAGE_SIZE / (view.limit() + PAGE_SIZE));
            int from = top + ROW_Y + (int) ((96L - thumb) * view.offset() / view.limit());
            graphics.fill(left + 327, from, left + 331, from + thumb, CYAN);
        }
        if (tab == OFFERS) {
            drawCoin(graphics, 15, 184);
            var row = selectedRow();
            String detail = row == null ? amount(view.balance()) + " runes disponibles"
                : row.count() + " × " + row.item() + " · " + amount(row.total()) + " runes";
            text(graphics, detail, 34, 189, 176, CYAN);
        }
    }
}
