package com.pockettablet.client.app;

import com.november.mcphone.api.client.ui.IPhonePage;
import com.november.mcphone.api.client.ui.PhoneCanvas;
import com.november.mcphone.api.client.ui.PhoneStyle;
import com.pockettablet.client.ClientTabletState;
import com.pockettablet.data.TabletData;
import com.pockettablet.net.C2SAddByNamePacket;
import com.pockettablet.net.C2SEnterPacket;
import com.pockettablet.net.C2SMemberActionPacket;
import com.pockettablet.net.C2SRequestDataPacket;
import com.pockettablet.net.C2SSubmitSettingsPacket;
import com.pockettablet.net.C2SVisitPacket;
import com.pockettablet.net.TabletNetwork;
import com.pockettablet.world.PinnedLevelData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The in-phone page for the personal dimension.
 *
 * <p>Two shapes, like the ring mod this mirrors:
 * <ul>
 *   <li><b>Create</b> — no dimension yet: a single settings sheet plus one Create button,
 *       no tabs.</li>
 *   <li><b>Control</b> — once the server confirms creation the page switches to the
 *       World / Access layout with Enter, Apply and Delete.</li>
 * </ul>
 *
 * <p>Drawn entirely inside the phone's content rect with {@link PhoneCanvas}, so it
 * shares the phone's status bar, wallpaper, navigation bar and back button.
 */
public final class DimensionPage implements IPhonePage {

    private static final int ROW_H = 13;
    private static final int GAP = 3;

    private int ox, oy, cw, ch;
    private int tab;
    private int editing;
    private final StringBuilder input = new StringBuilder();
    private boolean deleteArmed;

    private TabletData.Terrain terrain = TabletData.Terrain.FLAT;
    private TabletData.TimeMode time = TabletData.TimeMode.FOLLOW;
    private TabletData.WeatherMode weather = TabletData.WeatherMode.FOLLOW;
    private TabletData.Access access = TabletData.Access.PRIVATE;
    private TabletData.SkySize skySize = TabletData.SkySize.DEFAULT;
    private TabletData lastData;

    public DimensionPage() {}

    // lifecycle

    @Override
    public void onOpen() {
        lastData = null;
        deleteArmed = false;
        editing = 0;
        input.setLength(0);
        if (ClientTabletState.getAppData() == null) {
            tab = 0;
        }
        TabletNetwork.toServer(new C2SRequestDataPacket());
    }

    @Override
    public void onClose() {
        editing = 0;
        input.setLength(0);
    }

    private TabletData data() {
        return ClientTabletState.getAppData();
    }

    private boolean creating() {
        return data() == null;
    }

    /** True while the player stands inside any pocket dimension, their own or someone else's. */
    private boolean insidePocket() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && PinnedLevelData.isPocket(mc.player.level());
    }

    /** Picks up a fresh server snapshot whenever one arrives. */
    private void syncIfChanged() {
        TabletData current = data();
        if (current == lastData) {
            return;
        }
        boolean wasCreating = lastData == null && current != null;
        lastData = current;
        if (current == null) {
            return;
        }
        terrain = current.terrain;
        time = current.timeMode;
        weather = current.weatherMode;
        access = current.access;
        skySize = current.skySize;
        if (wasCreating) {
            tab = 0;
        }
    }

    // rendering

    @Override
    public void render(PhoneCanvas c) {
        ox = c.x();
        oy = c.y();
        cw = c.width();
        ch = c.height();

        syncIfChanged();

        GuiGraphics g = c.graphics();
        PhoneStyle s = c.style();
        g.fill(ox, oy, ox + cw, oy + ch, s.screenBackground());

        if (creating()) {
            renderCreate(c);
            return;
        }
        drawTabs(c);
        if (tab == 0) {
            renderWorld(c);
        } else {
            renderAccess(c);
        }
    }

    private void drawTabs(PhoneCanvas c) {
        int half = (cw - GAP) / 2;
        drawTab(c, ox, oy, half, tab == 0, tr("tab.world"));
        drawTab(c, ox + half + GAP, oy, cw - half - GAP, tab == 1, tr("tab.access"));
    }

    private void drawTab(PhoneCanvas c, int x, int y, int w, boolean active, String text) {
        PhoneStyle s = c.style();
        GuiGraphics g = c.graphics();
        boolean hover = c.hovered(x, y, w, ROW_H);
        int bg = active ? s.buttonHoverColor() : (hover ? s.pressedOverlay() : s.buttonColor());
        g.fill(x, y, x + w, y + ROW_H, bg);
        String shown = fit(c, text, w - 4);
        int color = active ? s.titleColor() : s.bodyColor();
        g.drawString(c.font(), shown, x + (w - c.font().width(shown)) / 2, y + 2, color, false);
    }

    /** Create sheet: no tabs, one button. */
    private void renderCreate(PhoneCanvas c) {
        int y = oy + 2;
        y = drawRow(c, y, tr("world_type"), terrainLabel());
        if (terrain == TabletData.Terrain.SKY_ISLAND) {
            y = drawRow(c, y, tr("sky_size"), skyLabel());
        }
        y = drawRow(c, y, tr("time"), timeLabel());
        y = drawRow(c, y, tr("weather"), weatherLabel());
        y = drawRow(c, y, tr("access"), accessLabel());

        y += 4;
        drawButton(c, ox, y, cw, tr("create"), true);
    }

    private void renderWorld(PhoneCanvas c) {
        int y = oy + ROW_H + GAP + 2;

        y = drawRow(c, y, tr("time"), timeLabel());
        y = drawRow(c, y, tr("weather"), weatherLabel());
        y = drawRow(c, y, tr("access"), accessLabel());

        y += 3;
        int half = (cw - GAP) / 2;
        drawButton(c, ox, y, half, insidePocket() ? tr("leave") : tr("enter"), true);
        drawButton(c, ox + half + GAP, y, cw - half - GAP,
                deleteArmed ? tr("delete_confirm") : tr("delete"), false);
    }

    private void renderAccess(PhoneCanvas c) {
        TabletData d = data();
        int y = oy + ROW_H + GAP + 2;

        y = drawRow(c, y, tr("access"), accessLabel());

        y += 2;
        PhoneStyle s = c.style();
        String header = tr("friend_list");
        if (d != null) {
            header += " (" + d.members.size() + ")";
        }
        c.graphics().drawString(c.font(), fit(c, header, cw), ox, y, s.subtleColor(), false);
        y += ROW_H;

        List<Map.Entry<UUID, TabletData.Role>> entries = memberEntries(d);
        int rows = Math.min(entries.size(), 4);
        for (int i = 0; i < rows; i++) {
            Map.Entry<UUID, TabletData.Role> e = entries.get(i);
            String label = nameOf(e.getKey()) + "  " + roleLabel(e.getValue());
            boolean hover = c.hovered(ox, y, cw, ROW_H);
            c.graphics().fill(ox, y, ox + cw, y + ROW_H,
                    hover ? s.buttonHoverColor() : s.buttonColor());
            c.graphics().drawString(c.font(), fit(c, label, cw - 4), ox + 2, y + 2, s.bodyColor(), false);
            y += ROW_H;
        }
        if (d != null && entries.isEmpty()) {
            c.graphics().drawString(c.font(), tr("no_members"), ox + 2, y + 2, s.subtleColor(), false);
            y += ROW_H;
        }

        y += 3;
        int third = (cw - 2 * GAP) / 3;
        drawButton(c, ox, y, third, tr("add"), editing == 1);
        drawButton(c, ox + third + GAP, y, third, tr("ban"), editing == 2);
        drawButton(c, ox + 2 * (third + GAP), y, cw - 2 * (third + GAP), tr("unban"), editing == 4);
        y += ROW_H + GAP;

        drawButton(c, ox, y, cw, tr("visit_row"), editing == 3);
        y += ROW_H + GAP;

        if (editing != 0) {
            String shown = input.length() == 0 ? tr("type_name") : input.toString();
            int color = input.length() == 0 ? s.subtleColor() : s.accentColor();
            c.graphics().fill(ox, y, ox + cw, y + ROW_H, s.buttonColor());
            c.graphics().drawString(c.font(), fit(c, shown, cw - 4), ox + 2, y + 2, color, false);
        }
    }

    private List<Map.Entry<UUID, TabletData.Role>> memberEntries(TabletData d) {
        List<Map.Entry<UUID, TabletData.Role>> entries = new ArrayList<>();
        if (d != null) {
            entries.addAll(d.members.entrySet());
        }
        return entries;
    }

    private int drawRow(PhoneCanvas c, int y, String label, String value) {
        PhoneStyle s = c.style();
        GuiGraphics g = c.graphics();
        g.drawString(c.font(), fit(c, label, cw / 2 - 4), ox, y + 2, s.subtleColor(), false);

        int bx = ox + cw / 2;
        int bw = cw - cw / 2;
        boolean hover = c.hovered(bx, y, bw, ROW_H);
        g.fill(bx, y, bx + bw, y + ROW_H, hover ? s.buttonHoverColor() : s.buttonColor());
        g.drawString(c.font(), fit(c, value, bw - 4), bx + 2, y + 2, s.bodyColor(), false);
        return y + ROW_H;
    }

    private void drawButton(PhoneCanvas c, int x, int y, int w, String text, boolean primary) {
        PhoneStyle s = c.style();
        GuiGraphics g = c.graphics();
        boolean hover = c.hovered(x, y, w, ROW_H);
        int bg = primary ? s.accentColor() : (hover ? s.buttonHoverColor() : s.buttonColor());
        g.fill(x, y, x + w, y + ROW_H, bg);
        String shown = fit(c, text, w - 4);
        int color = primary ? s.screenBackground() : s.bodyColor();
        g.drawString(c.font(), shown, x + (w - c.font().width(shown)) / 2, y + 2, color, false);
    }

    private String fit(PhoneCanvas c, String text, int maxWidth) {
        if (c.font().width(text) <= maxWidth) {
            return text;
        }
        return c.font().plainSubstrByWidth(text, Math.max(0, maxWidth - 6)) + "…";
    }

    // input

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (creating()) {
            return clickCreate(mx, my);
        }
        int half = (cw - GAP) / 2;
        if (hit(mx, my, ox, oy, half, ROW_H)) {
            tab = 0;
            return true;
        }
        if (hit(mx, my, ox + half + GAP, oy, cw - half - GAP, ROW_H)) {
            tab = 1;
            return true;
        }
        return tab == 0 ? clickWorld(mx, my) : clickAccess(mx, my);
    }

    private boolean clickCreate(double mx, double my) {
        int y = oy + 2;
        if (clickRow(mx, my, y)) {
            terrain = next(TabletData.Terrain.values(), terrain);
            return true;
        }
        y += ROW_H;
        if (terrain == TabletData.Terrain.SKY_ISLAND) {
            if (clickRow(mx, my, y)) {
                skySize = next(TabletData.SkySize.values(), skySize);
                return true;
            }
            y += ROW_H;
        }
        if (clickRow(mx, my, y)) {
            time = next(TabletData.TimeMode.values(), time);
            return true;
        }
        y += ROW_H;
        if (clickRow(mx, my, y)) {
            weather = next(TabletData.WeatherMode.values(), weather);
            return true;
        }
        y += ROW_H;
        if (clickRow(mx, my, y)) {
            access = next(TabletData.Access.values(), access);
            return true;
        }

        y += ROW_H + 4;
        if (hit(mx, my, ox, y, cw, ROW_H)) {
            submitAll();
        }
        return true;
    }

    private boolean clickWorld(double mx, double my) {
        int y = oy + ROW_H + GAP + 2;

        if (clickRow(mx, my, y)) {
            time = next(TabletData.TimeMode.values(), time);
            submitAll();
            return true;
        }
        y += ROW_H;
        if (clickRow(mx, my, y)) {
            weather = next(TabletData.WeatherMode.values(), weather);
            submitAll();
            return true;
        }
        y += ROW_H;
        if (clickRow(mx, my, y)) {
            access = next(TabletData.Access.values(), access);
            submitAll();
            return true;
        }

        y += ROW_H + 3;
        int half = (cw - GAP) / 2;
        if (hit(mx, my, ox, y, half, ROW_H)) {
            TabletNetwork.toServer(new C2SEnterPacket());
            return true;
        }
        if (hit(mx, my, ox + half + GAP, y, cw - half - GAP, ROW_H)) {
            if (!deleteArmed) {
                deleteArmed = true;
            } else {
                deleteArmed = false;
                TabletNetwork.toServer(new C2SSubmitSettingsPacket(C2SSubmitSettingsPacket.DELETE,
                        terrain, time, weather, access, skySize));
            }
            return true;
        }
        return true;
    }

    private boolean clickAccess(double mx, double my) {
        TabletData d = data();
        int y = oy + ROW_H + GAP + 2;

        if (clickRow(mx, my, y)) {
            access = next(TabletData.Access.values(), access);
            submitAll();
            return true;
        }
        y += ROW_H + 2 + ROW_H;

        List<Map.Entry<UUID, TabletData.Role>> entries = memberEntries(d);
        int rows = Math.min(entries.size(), 4);
        for (int i = 0; i < rows; i++) {
            if (hit(mx, my, ox, y, cw, ROW_H)) {
                UUID id = entries.get(i).getKey();
                int nextAction = (entries.get(i).getValue().ordinal() + 1) % 4;
                TabletNetwork.toServer(new C2SMemberActionPacket(id, nextAction));
                return true;
            }
            y += ROW_H;
        }
        if (d != null && entries.isEmpty()) {
            y += ROW_H;
        }

        y += 3;
        int third = (cw - 2 * GAP) / 3;
        if (hit(mx, my, ox, y, third, ROW_H)) {
            beginEdit(1);
            return true;
        }
        if (hit(mx, my, ox + third + GAP, y, third, ROW_H)) {
            beginEdit(2);
            return true;
        }
        if (hit(mx, my, ox + 2 * (third + GAP), y, cw - 2 * (third + GAP), ROW_H)) {
            beginEdit(4);
            return true;
        }
        y += ROW_H + GAP;
        if (hit(mx, my, ox, y, cw, ROW_H)) {
            beginEdit(3);
            return true;
        }
        return true;
    }

    private void beginEdit(int mode) {
        if (editing == mode) {
            editing = 0;
            input.setLength(0);
        } else {
            editing = mode;
            input.setLength(0);
        }
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (editing == 0 || codePoint < 32) {
            return false;
        }
        if (input.length() < 32) {
            input.append(codePoint);
        }
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (editing == 0) {
            return false;
        }
        switch (keyCode) {
            case 259 -> {
                if (input.length() > 0) {
                    input.deleteCharAt(input.length() - 1);
                }
                return true;
            }
            case 257, 335 -> {
                commitInput();
                return true;
            }
            case 256 -> {
                editing = 0;
                input.setLength(0);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    private void commitInput() {
        String name = input.toString().trim();
        if (!name.isEmpty()) {
            switch (editing) {
                case 1 -> TabletNetwork.toServer(new C2SAddByNamePacket(name, 0));
                case 2 -> TabletNetwork.toServer(new C2SAddByNamePacket(name, 4));
                case 3 -> TabletNetwork.toServer(new C2SVisitPacket(name));
                case 4 -> TabletNetwork.toServer(new C2SAddByNamePacket(name, 5));
                default -> {
                }
            }
        }
        editing = 0;
        input.setLength(0);
    }

    @Override
    public boolean capturesKeyboard() {
        return editing != 0;
    }

    // helpers

    private void submitAll() {
        int action = creating() ? C2SSubmitSettingsPacket.CREATE : C2SSubmitSettingsPacket.UPDATE;
        TabletNetwork.toServer(new C2SSubmitSettingsPacket(action, terrain, time, weather, access, skySize));
    }

    private boolean clickRow(double mx, double my, int y) {
        int bx = ox + cw / 2;
        return hit(mx, my, bx, y, cw - cw / 2, ROW_H);
    }

    private static boolean hit(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static <E extends Enum<E>> E next(E[] values, E current) {
        return values[(current.ordinal() + 1) % values.length];
    }

    private static String tr(String key) {
        return Component.translatable("pockettablet.app." + key).getString();
    }

    private String terrainLabel() {
        return tr("terrain." + terrain.name().toLowerCase());
    }

    private String timeLabel() {
        return tr("time." + time.name().toLowerCase());
    }

    private String weatherLabel() {
        return tr("weather." + weather.name().toLowerCase());
    }

    private String accessLabel() {
        return tr("access." + access.name().toLowerCase());
    }

    private String skyLabel() {
        return tr("sky." + skySize.name().toLowerCase()) + " " + skySize.side + "x" + skySize.side;
    }

    private static String roleLabel(TabletData.Role role) {
        return tr("role." + role.name().toLowerCase());
    }

    private String nameOf(UUID id) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null) {
            var info = connection.getPlayerInfo(id);
            if (info != null) {
                return info.getProfile().getName();
            }
        }
        return id.toString().substring(0, 8);
    }
}
