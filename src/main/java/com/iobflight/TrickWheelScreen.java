package com.iobflight;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.TextComponent;

/**
 * Hexagon wheel (centre hex + six around it): hold G, move the mouse onto a hex, release G (or click) to perform it.
 * Click the centre hex (or press Tab) to switch between the Tricks page and the Emotes page.
 */
public class TrickWheelScreen extends Screen {
    private static final double R = 40.0;                 // hex circumradius (drawn slightly smaller for the gaps)
    private static final double DIST = R * Math.sqrt(3.0);  // distance between neighbouring hex centres

    // label, unlock key, kind, dir   (null = empty hex). Slot order: upper-left, upper-right, right, lower-right, lower-left, left
    private static final Object[][][] PAGES = {
            {   // tricks
                    {"Loop", "loop", 2, 1}, {"Barrel Roll R", "roll", 1, 1}, {"Boost", "boost", 10, 1},
                    {"Tumble Turn", "tumble", 3, 1}, {"Backflip", "backflip", 4, 1}, {"Barrel Roll L", "roll", 1, -1}
            },
            {   // emotes
                    {"Cheer", "cheer", 20, 1}, {"Roar", "roar", 21, 1}, {"Wing Flare", "flare", 22, 1},
                    {"Species Ability", "ability", 23, 1}, null, null
            }
    };
    private static final String[] PAGE_NAMES = {"TRICKS", "EMOTES"};

    private int page = 0;
    private int hovered = -1;     // 0..5 = ring slot, 6 = centre, -1 = none

    public TrickWheelScreen() {
        super(new TextComponent("Tricks"));
    }

    @Override public boolean isPauseScreen() { return false; }

    private int slotAt(double mx, double my) {
        double dx = mx - this.width / 2.0, dy = my - this.height / 2.0;
        double d = Math.sqrt(dx * dx + dy * dy);
        if (d < DIST * 0.5) return 6;
        if (d > DIST * 1.9) return -1;
        double ang = Math.toDegrees(Math.atan2(dy, dx));     // 0 = east, clockwise on screen
        if (ang < 0) ang += 360.0;
        // slot i sits at angle 240 + 60*i
        int i = (int) Math.round(((ang - 240.0 + 720.0) % 360.0) / 60.0) % 6;
        return i;
    }

    private static void hex(PoseStack ps, int cx, int cy, double r, int color) {
        int h = (int) Math.floor(r);
        for (int y = -h; y <= h; y++) {
            double ay = Math.abs(y);
            double w = ay <= r / 2.0 ? r * Math.sqrt(3.0) / 2.0 : (r - ay) * Math.sqrt(3.0);
            if (w < 0.5) continue;
            fill(ps, cx - (int) Math.round(w), cy + y, cx + (int) Math.round(w), cy + y + 1, color);
        }
    }

    private static String describe(Object[] t) {
        return switch ((String) t[1]) {
            case "loop" -> "Full vertical loop. Keeps your speed.";
            case "roll" -> ((Integer) t[3] < 0 ? "Barrel roll to the left." : "Barrel roll to the right.");
            case "boost" -> "Speed burst. Lasts longer and recharges faster as your dragon levels.";
            case "tumble" -> "Half loop, then you fly back the way you came (Immelmann).";
            case "backflip" -> "Loop the other way: nose down first.";
            case "cheer" -> "Hearts and music. Everyone nearby sees it.";
            case "roar" -> "Roar with a shockwave. Everyone nearby hears it.";
            case "flare" -> "Spread your wings in a burst of light.";
            case "ability" -> "Your dragon's special attack. Different for each species and hybrid line.";
            default -> "";
        };
    }

    private static int tint(Object[] t) {
        int kind = (Integer) t[2];
        if (kind == 10) return 0xFFE8963C;          // boost: orange
        if (kind == 23) return 0xFFE8C83C;          // ability: gold
        if (kind >= 20) return 0xFFB07CE8;          // emotes: purple
        return 0xFF5C9CE8;                          // tricks: blue
    }

    private static int brighten(int c, double f) {
        int r = Math.min(255, (int) (((c >> 16) & 255) * f)), g = Math.min(255, (int) (((c >> 8) & 255) * f)), b = Math.min(255, (int) ((c & 255) * f));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    @Override
    public void render(PoseStack ps, int mx, int my, float pt) {
        this.renderBackground(ps);
        this.hovered = slotAt(mx, my);
        int cx = this.width / 2, cy = this.height / 2;
        double rd = R - 3.0;

        // page tabs
        for (int i = 0; i < PAGE_NAMES.length; i++) {
            int tx = cx + (i == 0 ? -62 : 2);
            boolean cur = i == page;
            fill(ps, tx, cy - (int) (DIST * 1.9) - 22, tx + 60, cy - (int) (DIST * 1.9) - 6, cur ? 0xE0FFFFFF : 0x90000000);
            drawCenteredString(ps, this.font, PAGE_NAMES[i], tx + 30, cy - (int) (DIST * 1.9) - 18, cur ? 0xFF000000 : 0xFFAAAAAA);
        }

        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(240.0 + 60.0 * i);
            int x = cx + (int) Math.round(Math.cos(a) * DIST), y = cy + (int) Math.round(Math.sin(a) * DIST);
            Object[] t = PAGES[page][i];
            if (t == null) { hex(ps, x, y, rd, 0x50303030); continue; }
            boolean ok = Tricks.unlocked((String) t[1]);
            boolean on = i == hovered;
            if (on) hex(ps, x, y, rd + 3.0, 0xFFFFFFFF);          // white outline on the hovered hex
            int col = !ok ? 0xFF3A3A3A : on ? brighten(tint(t), 1.25) : brighten(tint(t), 0.75);
            hex(ps, x, y, rd, col);
            String[] lines = ((String) t[0]).split(" ");
            if (lines.length > 2) lines = new String[]{lines[0] + " " + lines[1], lines[2]};
            int ty = y - (lines.length * 10) / 2 - (ok ? 0 : 5);
            for (String ln : lines) { drawCenteredString(ps, this.font, ln, x, ty, ok ? 0xFFFFFFFF : 0xFF888888); ty += 10; }
            if (!ok) drawCenteredString(ps, this.font, "LOCKED  Lv " + FlightConfig.unlock((String) t[1]), x, ty + 1, 0xFFFF6060);
        }
        hex(ps, cx, cy, rd, hovered == 6 ? 0xFF707070 : 0xFF404040);
        drawCenteredString(ps, this.font, "SWITCH", cx, cy - 10, 0xFFFFFFFF);
        drawCenteredString(ps, this.font, "Lv " + ClientState.level, cx, cy + 1, 0xFFFFD060);

        // info panel for the hovered hex
        int py = cy + (int) (DIST * 1.9) + 6;
        fill(ps, cx - 160, py, cx + 160, py + 44, 0xC0000000);
        Object[] h = hovered >= 0 && hovered < 6 ? PAGES[page][hovered] : null;
        if (h != null) {
            boolean ok = Tricks.unlocked((String) h[1]);
            drawCenteredString(ps, this.font, (String) h[0], cx, py + 5, 0xFFFFFFFF);
            drawCenteredString(ps, this.font, describe(h), cx, py + 17, 0xFFCCCCCC);
            drawCenteredString(ps, this.font, ok ? "Ready - release G or click" : "Locked until dragon level " + FlightConfig.unlock((String) h[1]),
                    cx, py + 30, ok ? 0xFF80FF80 : 0xFFFF6060);
        } else if (hovered == 6) {
            drawCenteredString(ps, this.font, "Click (or press Tab) to switch page", cx, py + 17, 0xFFCCCCCC);
        } else {
            drawCenteredString(ps, this.font, "Move the mouse over a hex", cx, py + 10, 0xFFCCCCCC);
            drawCenteredString(ps, this.font, "Release G to perform it. Tab switches page.", cx, py + 24, 0xFF999999);
        }
    }

    private void perform(int slot) {
        if (slot < 0 || slot > 5) return;
        Object[] t = PAGES[page][slot];
        if (t != null) Tricks.perform((String) t[1], (Integer) t[2], (Integer) t[3]);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int s = slotAt(mx, my);
        if (s == 6) { page = (page + 1) % PAGES.length; return true; }
        perform(s);
        this.onClose();
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 258) { page = (page + 1) % PAGES.length; return true; }   // Tab
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        if (ClientManeuvers.WHEEL.matches(key, scan)) {
            if (hovered >= 0 && hovered < 6) perform(hovered);
            this.onClose();
            return true;
        }
        return super.keyReleased(key, scan, mods);
    }
}
