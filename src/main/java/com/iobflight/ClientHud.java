package com.iobflight;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Small ride HUD: level, personality, bond, boost and ability cooldowns. */
@Mod.EventBusSubscriber(modid = "iobelytraflight", value = Dist.CLIENT)
public class ClientHud {
    @SubscribeEvent
    public static void onRender(RenderGameOverlayEvent.Post e) {
        if (e.getType() != RenderGameOverlayEvent.ElementType.ALL || !FlightConfig.hud()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        Entity v = mc.player.getVehicle();
        if (v == null || !DragonLevels.isIoB(v)) return;
        PoseStack ps = e.getMatrixStack();
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        int x = w - 112, y = h - 62;
        GuiComponent.fill(ps, x - 4, y - 4, x + 106, y + 48, 0x80000000);
        String pers = ClientState.personality.isEmpty() ? "" : "  " + DragonPersonality.label(ClientState.personality);
        mc.font.drawShadow(ps, "Lv " + ClientState.level + pers, x, y, 0xFFFFE080);
        mc.font.drawShadow(ps, "Bond: " + DragonBond.tierName(ClientState.bond) + " " + ClientState.bond + "%", x, y + 10, 0xFFFFA0E0);
        float boost = 1F, boostMax = 1F;
        if (v instanceof ManeuverDuck md) { boostMax = Math.max(1, md.iobflight$boostCoolMax()); boost = 1F - Math.min(1F, md.iobflight$boostCoolLeft() / boostMax); }
        bar(ps, mc, x, y + 22, "Boost [C]", boost, 0xFFFF9030, ClientState.level >= FlightConfig.unlock("boost"));
        float ab = ClientState.abilityMax <= 0 ? 1F : 1F - Math.min(1F, ClientState.abilityLeft / (float) ClientState.abilityMax);
        bar(ps, mc, x, y + 35, "Ability [H]", ab, 0xFFE0C040, ClientState.level >= FlightConfig.unlock("ability"));
    }

    private static void bar(PoseStack ps, Minecraft mc, int x, int y, String label, float f, int col, boolean unlocked) {
        mc.font.drawShadow(ps, label, x, y - 1, unlocked ? 0xFFFFFFFF : 0xFF808080);
        int bx = x + 54, bw = 50;
        GuiComponent.fill(ps, bx, y, bx + bw, y + 7, 0xFF202020);
        if (unlocked) GuiComponent.fill(ps, bx, y, bx + (int) (bw * f), y + 7, f >= 1F ? col : (col & 0x00FFFFFF) | 0x90000000);
    }
}
