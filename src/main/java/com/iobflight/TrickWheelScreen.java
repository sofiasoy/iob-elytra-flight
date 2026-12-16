package com.iobflight;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.TextComponent;

/** Radial trick picker: hold G, move the mouse towards a trick, release (or click) to perform it. */
public class TrickWheelScreen extends Screen {
    private static final int N = Tricks.ALL.length;
    private int hovered = -1;

    public TrickWheelScreen() {
        super(new TextComponent("Tricks"));
    }

    @Override public boolean isPauseScreen() { return false; }

    private int slotAt(double mx, double my) {
        double dx = mx - this.width / 2.0, dy = my - this.height / 2.0;
        if (dx * dx + dy * dy < 20 * 20) return -1;
        double ang = Math.toDegrees(Math.atan2(dx, -dy));      // 0 = up, clockwise
        if (ang < 0) ang += 360.0;
        double step = 360.0 / N;
        return (int) Math.floor((ang + step / 2.0) / step) % N;
    }

    @Override
    public void render(PoseStack ps, int mx, int my, float pt) {
        this.hovered = slotAt(mx, my);
        int cx = this.width / 2, cy = this.height / 2;
        fill(ps, cx - 4, cy - 4, cx + 4, cy + 4, 0x90FFFFFF);
        for (int i = 0; i < N; i++) {
            Object[] t = Tricks.ALL[i];
            boolean ok = Tricks.unlocked((String) t[1]);
            double a = Math.toRadians(i * 360.0 / N);
            int x = cx + (int) Math.round(Math.sin(a) * 105), y = cy - (int) Math.round(Math.cos(a) * 85);
            boolean on = i == hovered;
            fill(ps, x - 46, y - 12, x + 46, y + 12, !ok ? 0xA0402020 : on ? 0xE0FFB020 : 0xA0101018);
            String label = ok ? (String) t[0] : (String) t[0] + "  Lv" + FlightConfig.unlock((String) t[1]);
            drawCenteredString(ps, this.font, label, x, y - 4, !ok ? 0xFF999999 : on ? 0xFF000000 : 0xFFFFFFFF);
        }
        drawCenteredString(ps, this.font, "Dragon level " + ClientState.level, cx, cy + 112, 0xFFFFD060);
        drawCenteredString(ps, this.font, "Release G or click to perform", cx, cy + 124, 0xFFCCCCCC);
    }

    private void perform(int slot) {
        if (slot < 0) return;
        Object[] t = Tricks.ALL[slot];
        Tricks.perform((String) t[1], (Integer) t[2], (Integer) t[3]);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        perform(slotAt(mx, my));
        this.onClose();
        return true;
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        if (ClientManeuvers.WHEEL.matches(key, scan)) {
            perform(this.hovered);
            this.onClose();
            return true;
        }
        return super.keyReleased(key, scan, mods);
    }
}
