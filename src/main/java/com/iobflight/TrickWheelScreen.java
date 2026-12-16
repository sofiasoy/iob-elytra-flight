package com.iobflight;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.TextComponent;

/** Radial trick picker: hold G, move the mouse towards a trick, release (or click) to perform it. */
public class TrickWheelScreen extends Screen {
    private static final String[] NAMES = {"Loop", "Barrel Roll R", "Tumble Turn", "Backflip", "Barrel Roll L"};
    private static final int[] KINDS = {2, 1, 3, 4, 1};
    private static final int[] DIRS = {1, 1, 1, 1, -1};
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
        return (int) Math.floor((ang + 36.0) / 72.0) % NAMES.length;
    }

    @Override
    public void render(PoseStack ps, int mx, int my, float pt) {
        this.hovered = slotAt(mx, my);
        int cx = this.width / 2, cy = this.height / 2;
        fill(ps, cx - 4, cy - 4, cx + 4, cy + 4, 0x90FFFFFF);
        for (int i = 0; i < NAMES.length; i++) {
            double a = Math.toRadians(i * 72.0);
            int x = cx + (int) Math.round(Math.sin(a) * 80), y = cy - (int) Math.round(Math.cos(a) * 80);
            boolean on = i == hovered;
            fill(ps, x - 44, y - 12, x + 44, y + 12, on ? 0xE0FFB020 : 0xA0101018);
            drawCenteredString(ps, this.font, NAMES[i], x, y - 4, on ? 0xFF000000 : 0xFFFFFFFF);
        }
        drawCenteredString(ps, this.font, "Release G or click to perform", cx, cy + 112, 0xFFCCCCCC);
    }

    private void perform(int slot) {
        if (slot < 0) return;
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null && p.getVehicle() instanceof ManeuverDuck d) d.iobflight$startManeuver(KINDS[slot], DIRS[slot]);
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
