package com.iobflight;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Matrix4f;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.TextComponent;

/** Dragon Ledger: list of your dragons on the left, radar chart of the selected one on the right. */
public class LedgerScreen extends Screen {
    private static final String[] AXES = {"Speed", "Fire Power", "Vitality", "Resilience", "Level"};
    private final ListTag list;
    private final int alphaLevel;
    private int selected = 0, scroll = 0;

    public LedgerScreen(CompoundTag data) {
        super(new TextComponent("Dragon Ledger"));
        this.list = data.getList("list", Tag.TAG_COMPOUND);
        this.alphaLevel = Math.max(2, data.getInt("alpha"));
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        super.init();
        this.addRenderableWidget(new Button(left() + 232, top() + 198, 100, 16, new TextComponent("Call dragon"), b -> {
            if (!list.isEmpty() && selected < list.size()) {
                CompoundTag e = list.getCompound(selected);
                if (e.hasUUID("id")) Net.CH.sendToServer(new Net.CallDragon(e.getUUID("id")));
            }
        }));
    }

    private int score(CompoundTag e) {
        int s = 0;
        for (String g : DragonGenes.NAMES) s += e.getInt(g);
        return s;
    }

    private int left() { return this.width / 2 - 170; }
    private int top() { return this.height / 2 - 110; }

    @Override
    public void render(PoseStack ps, int mx, int my, float pt) {
        this.renderBackground(ps);
        int l = left(), t = top();
        fill(ps, l, t, l + 340, t + 220, 0xD0141A12);
        fill(ps, l, t, l + 340, t + 1, 0xFF4A6A3A);
        drawCenteredString(ps, this.font, "Dragon Ledger", this.width / 2, t + 6, 0xFFE8F0D8);
        fill(ps, l + 110, t + 22, l + 111, t + 214, 0x60FFFFFF);

        if (list.isEmpty()) {
            drawCenteredString(ps, this.font, "No dragons recorded yet.", this.width / 2, t + 100, 0xFFAAAAAA);
            drawCenteredString(ps, this.font, "Tame one and ride it!", this.width / 2, t + 114, 0xFF888888);
            return;
        }
        int rows = 10;
        for (int i = 0; i < rows; i++) {
            int idx = i + scroll;
            if (idx >= list.size()) break;
            CompoundTag e = list.getCompound(idx);
            int y = t + 26 + i * 18;
            boolean sel = idx == selected;
            boolean hov = mx >= l + 4 && mx < l + 108 && my >= y && my < y + 17;
            fill(ps, l + 4, y, l + 108, y + 17, sel ? 0xC06FAF6F : hov ? 0x80506050 : 0x60202820);
            String n = e.getString("name");
            if (n.length() > 12) n = n.substring(0, 11) + "…";
            this.font.draw(ps, n, l + 7, y + 2, sel ? 0xFF101810 : 0xFFFFFFFF);
            this.font.draw(ps, (e.getBoolean("alpha") ? "ALPHA" : "Lv " + e.getInt("level")), l + 7, y + 9, sel ? 0xFF203020 : 0xFFB0B0B0);
        }
        if (selected >= list.size()) selected = 0;
        CompoundTag e = list.getCompound(selected);
        int cx = l + 235, cy = t + 118;
        float R = 62.0F;
        float[] v = new float[5];
        String[] keys = DragonGenes.NAMES;
        for (int i = 0; i < 4; i++) v[i] = e.getInt(keys[i]) / (float) DragonGenes.MAX;
        v[4] = Math.min(1.0F, e.getInt("level") / (float) alphaLevel);

        Matrix4f m = ps.last().pose();
        for (int ring = 1; ring <= 4; ring++) outline(m, cx, cy, R * ring / 4.0F, 0x50B0C0B0);
        for (int i = 0; i < 5; i++) {
            float[] p = pt(cx, cy, R, i, 1.0F);
            line(m, cx, cy, p[0], p[1], 1.0F, 0x50B0C0B0);
        }
        float[] xs = new float[5], ys = new float[5];
        for (int i = 0; i < 5; i++) {
            float[] p = pt(cx, cy, R, i, Math.max(0.04F, v[i]));
            xs[i] = p[0]; ys[i] = p[1];
        }
        fan(m, cx, cy, xs, ys, 0xA0E6D2F0);
        for (int i = 0; i < 5; i++) line(m, xs[i], ys[i], xs[(i + 1) % 5], ys[(i + 1) % 5], 1.5F, 0xFFFFFFFF);

        for (int i = 0; i < 5; i++) {
            float[] p = pt(cx, cy, R + 14, i, 1.0F);
            String lab = AXES[i] + " " + (i < 4 ? e.getInt(keys[i]) : e.getInt("level"));
            int w = this.font.width(lab);
            this.font.draw(ps, lab, p[0] - w / 2.0F, p[1] - 4, 0xFFFFFFFF);
        }
        int best = 0;
        for (int i = 0; i < list.size(); i++) {
            CompoundTag o = list.getCompound(i);
            if (o.getString("species").equals(e.getString("species"))) best = Math.max(best, score(o));
        }
        String species = e.getString("species").replace('_', ' ');
        this.font.draw(ps, e.getString("name") + "  (" + species + ")", l + 118, t + 26, 0xFFFFD060);
        String xp = e.getBoolean("alpha") ? "ALPHA - max level" : "XP " + e.getInt("xp") + "/" + e.getInt("need");
        this.font.draw(ps, xp, l + 118, t + 37, 0xFFB8E0B8);
        int sc = score(e);
        this.font.draw(ps, "Gene score " + sc + "/" + (DragonGenes.MAX * 4) + (sc >= best ? "   * best " + species : ""), l + 118, t + 48, 0xFFE0E0A0);
        int ty = t + 59;
        if (!e.getString("traits").isEmpty()) {
            String tr = "";
            for (String x : e.getString("traits").split(",")) tr += (tr.isEmpty() ? "" : ", ") + DragonGenes.traitShort(x);
            this.font.draw(ps, "Traits: " + tr, l + 118, ty, 0xFFA0D0FF); ty += 11;
        }
        if (!e.getString("personality").isEmpty()) { this.font.draw(ps, "Personality: " + DragonPersonality.label(e.getString("personality")) + "  |  " + DragonBond.tierName(e.getInt("bond")) + " bond " + e.getInt("bond") + "%", l + 118, ty, 0xFFFFD0A0); ty += 11; }
        if (!e.getString("line").isEmpty()) { this.font.draw(ps, "Line: " + DragonVariants.groupLabel(e.getString("line")) + " - " + DragonVariants.abilityName(e.getString("line")), l + 118, ty, 0xFFFFA0D0); ty += 11; }
        if (!e.getString("gear").isEmpty()) { this.font.draw(ps, "Gear: " + DragonGear.describe(e.getString("gear")).split(":")[0], l + 118, ty, 0xFFD0B0FF); ty += 11; }
        this.font.draw(ps, "Task: " + e.getString("task"), l + 118, ty, 0xFFB0E0B0); ty += 11;
        if (!e.getString("parents").isEmpty()) this.font.draw(ps, "Parents: " + e.getString("parents"), l + 118, ty, 0xFFB0B0B0);
        this.font.draw(ps, "Last seen " + e.getInt("x") + ", " + e.getInt("y") + ", " + e.getInt("z"), l + 118, t + 188, 0xFF909090);
    }

    private static float[] pt(float cx, float cy, float r, int i, float f) {
        double a = -Math.PI / 2.0 + i * 2.0 * Math.PI / 5.0;
        return new float[]{(float) (cx + Math.cos(a) * r * f), (float) (cy + Math.sin(a) * r * f)};
    }

    private static void begin(VertexFormat.Mode mode) {
        RenderSystem.disableTexture();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Tesselator.getInstance().getBuilder().begin(mode, DefaultVertexFormat.POSITION_COLOR);
    }

    private static void end() {
        Tesselator.getInstance().end();
        RenderSystem.enableCull();
        RenderSystem.enableTexture();
        RenderSystem.disableBlend();
    }

    private static void vtx(BufferBuilder b, Matrix4f m, float x, float y, int c) {
        b.vertex(m, x, y, 0.0F).color((c >> 16) & 255, (c >> 8) & 255, c & 255, (c >>> 24) & 255).endVertex();
    }

    private static void fan(Matrix4f m, float cx, float cy, float[] xs, float[] ys, int c) {
        begin(VertexFormat.Mode.TRIANGLE_FAN);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        vtx(b, m, cx, cy, c);
        for (int i = 0; i <= xs.length; i++) vtx(b, m, xs[i % xs.length], ys[i % xs.length], c);
        end();
    }

    private static void line(Matrix4f m, float x1, float y1, float x2, float y2, float w, int c) {
        float dx = x2 - x1, dy = y2 - y1, len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 0.001F) return;
        float nx = -dy / len * w * 0.5F, ny = dx / len * w * 0.5F;
        begin(VertexFormat.Mode.QUADS);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        vtx(b, m, x1 + nx, y1 + ny, c);
        vtx(b, m, x2 + nx, y2 + ny, c);
        vtx(b, m, x2 - nx, y2 - ny, c);
        vtx(b, m, x1 - nx, y1 - ny, c);
        end();
    }

    private static void outline(Matrix4f m, float cx, float cy, float r, int c) {
        for (int i = 0; i < 5; i++) {
            float[] a = pt(cx, cy, r, i, 1.0F), b = pt(cx, cy, r, (i + 1) % 5, 1.0F);
            line(m, a[0], a[1], b[0], b[1], 1.0F, c);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int l = left(), t = top();
        for (int i = 0; i < 10; i++) {
            int idx = i + scroll, y = t + 26 + i * 18;
            if (idx < list.size() && mx >= l + 4 && mx < l + 108 && my >= y && my < y + 17) {
                selected = idx;
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        scroll = Math.max(0, Math.min(Math.max(0, list.size() - 10), scroll - (int) Math.signum(delta)));
        return true;
    }
}
