package com.fourthrunestudio.runemarket;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

final class MarketWidgets {
    private static Identifier asset(String name) {
        return Identifier.fromNamespaceAndPath(RuneMarket.ID, "textures/gui/" + name + ".png");
    }
    private static final Identifier TL = MarketWidgets.asset("frame_tl");
    private static final Identifier TR = MarketWidgets.asset("frame_tr");
    private static final Identifier BL = MarketWidgets.asset("frame_bl");
    private static final Identifier BR = MarketWidgets.asset("frame_br");
    private static final Identifier TOP_LEFT = MarketWidgets.asset("raven_top_left");
    private static final Identifier TOP_RIGHT = MarketWidgets.asset("raven_top_right");
    private static final Identifier BOTTOM_LEFT = MarketWidgets.asset("raven_bottom_left");
    private static final Identifier BOTTOM_RIGHT = MarketWidgets.asset("raven_bottom");
    private static final Identifier LEFT = MarketWidgets.asset("frame_l");
    private static final Identifier RIGHT = MarketWidgets.asset("frame_r");
    private static final Identifier BADGE = MarketWidgets.asset("frame_badge");
    private static final Identifier STONE = MarketWidgets.asset("raven_stone");
    private static final Identifier DIVIDER = MarketWidgets.asset("raven_divider");

    static void frame(GuiGraphicsExtractor graphics, int x, int y, int right, int bottom, int badgeCenter) {
        int width = right - x;
        int height = bottom - y;
        int middle = x + width / 2;
        int titleWidth = Math.min(196, width - 58);
        int titleX = middle - titleWidth / 2;
        int topHeight = 24;
        int bottomHeight = 19;
        stone(graphics, x, y, width, height);
        tile(graphics, LEFT, x, y + topHeight, 17, height - topHeight - bottomHeight);
        tile(graphics, RIGHT, right - 17, y + topHeight, 17, height - topHeight - bottomHeight);
        tile(graphics, TL, x, y, 22, topHeight);
        tile(graphics, TR, right - 22, y, 22, topHeight);
        tile(graphics, BL, x, bottom - bottomHeight, 22, bottomHeight);
        tile(graphics, BR, right - 22, bottom - bottomHeight, 22, bottomHeight);
        tile(graphics, TOP_LEFT, x + 22, y, titleX - x - 22, topHeight);
        tile(graphics, asset("market_title"), titleX, y, titleWidth, topHeight);
        tile(graphics, TOP_RIGHT, titleX + titleWidth, y, right - 22 - titleX - titleWidth, topHeight);
        tile(graphics, BOTTOM_LEFT, x + 22, bottom - bottomHeight, badgeCenter - x - 22, bottomHeight);
        tile(graphics, BOTTOM_RIGHT, badgeCenter, bottom - bottomHeight, right - 22 - badgeCenter, bottomHeight);
        tile(graphics, BADGE, badgeCenter - 19, bottom - 27, 38, 27);
    }

    static void stone(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
        tile(graphics, STONE, x, y, width, height);
    }

    static void divider(GuiGraphicsExtractor graphics, int x, int y, int height) {
        tile(graphics, DIVIDER, x, y, 6, height);
    }

    private static void tile(GuiGraphicsExtractor graphics, Identifier id, int x, int y, int width, int height) {
        graphics.blit(id, x, y, x + width, y + height, 0, 1, 0, 1);
    }

    static void inset(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
        graphics.outline(x, y, width, height, 0xff080c13);
        graphics.outline(x + 1, y + 1, width - 2, height - 2, 0xff616a70);
        graphics.fill(x + 2, y + 2, x + width - 2, y + 3, 0xff8a7554);
    }

    static Button button(Font font, int x, int y, int width, Component label, Runnable press) {
        return new Button(x, y, width, 18, label, button -> press.run(), narration -> narration.get()) {
            @Override
            protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
                int x = getX();
                int y = getY();
                int right = x + getWidth();
                boolean highlight = active && isHoveredOrFocused();
                graphics.fill(x, y, right, y + 18, 0xff080d13);
                graphics.outline(x + 1, y + 1, getWidth() - 2, 16, highlight ? 0xff5eb9bd : 0xff73634d);
                graphics.fill(x + 2, y + 2, right - 2, y + 16, highlight ? 0xff16313b : 0xff1a252f);
                graphics.fill(x + 2, y + 2, right - 2, y + 3, highlight ? 0xff9ad5d4 : 0xff68777e);
                graphics.fill(x + 3, y + 14, right - 3, y + 15, 0xff10171e);
                var color = active ? (highlight ? 0xff92f3f0 : 0xffeee6d4) : 0xff8e969c;
                graphics.centeredText(font, font.plainSubstrByWidth(getMessage().getString(), getWidth() - 6),
                    x + getWidth() / 2, y + 5, color);
            }
        };
    }
}
