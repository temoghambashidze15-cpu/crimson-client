package dev.crimson;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import org.lwjgl.glfw.GLFW;
import java.util.*;

public class Crimson implements ClientModInitializer {
    public static final List<Module> MODULES = new ArrayList<>();
    static final Minecraft mc = Minecraft.getInstance();
    private final Set<Integer> held = new HashSet<>();
    private static final ArrayDeque<Long> clicks = new ArrayDeque<>();
    private static boolean mouseWasDown, gaveVision;

    private boolean hadScreen; // stops the close key from instantly reopening the menu

    @Override
    public void onInitializeClient() {
        add("Combat", "Target HUD", "Totem Counter", "Armor HUD", "CPS Counter", "Hit Indicators");
        add("Crystal", "Crystal HUD", "Explosion Range", "Crystal Visuals");
        add("Mace", "Mace HUD", "Fall Distance", "Mace Information");
        add("Player", "Coordinates", "Inventory HUD", "Potion HUD", "Ping", "FPS");
        add("Movement", "Sprint Toggle", "Speed Indicator", "Movement HUD");
        add("Render", "Player ESP", "Entity ESP", "Item ESP", "Fullbright");
        Config.defaults();
        Config.start();
        ClientTickEvents.END_CLIENT_TICK.register(c -> tick());
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("crimson-client", "hud"), (g, delta) -> {
            countClicks();
            if (!(mc.screen instanceof HudEditor)) drawHud(g, false);
        });
    }

    private static void add(String cat, String... names) {
        for (String n : names) MODULES.add(new Module(cat, n, 0, 0));
    }

    static boolean on(String name) {
        for (Module m : MODULES) if (m.name.equals(name)) return m.on;
        return false;
    }

    /** Wallhack-style outlines only work in a private singleplayer world. */
    static boolean privateWorld() {
        return mc.getSingleplayerServer() != null && !mc.getSingleplayerServer().isPublished();
    }

    public static boolean glows(Entity e) {
        if (e == mc.player || !privateWorld()) return false;
        if (e instanceof Player) return on("Player ESP");
        if (e instanceof EndCrystal) return on("Crystal Visuals");
        if (e instanceof ItemEntity) return on("Item ESP");
        return e instanceof LivingEntity && on("Entity ESP");
    }

    private boolean pressed(int key) {
        if (key < 0) return false;
        boolean down = InputConstants.isKeyDown(mc.getWindow(), key);
        if (!down) { held.remove(key); return false; }
        return held.add(key);
    }

    private void tick() {
        if (mc.player == null) return;
        Set<Integer> now = new HashSet<>();
        for (Module m : MODULES) if (pressed(m.key)) now.add(m.key);
        boolean open = pressed(Config.openKey) || now.contains(Config.openKey);
        if (mc.screen == null && !hadScreen) {
            for (Module m : MODULES) if (now.contains(m.key)) { m.on = !m.on; Config.save(); }
            if (open) mc.setScreen(new ClickGui());
        }
        hadScreen = mc.screen != null;
        if (on("Sprint Toggle") && mc.screen == null && mc.options.keyUp.isDown()) mc.player.setSprinting(true);
        if (on("Fullbright")) {
            if (gaveVision || !mc.player.hasEffect(MobEffects.NIGHT_VISION)) {
                mc.player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 600, 0, false, false, false));
                gaveVision = true;
            }
        } else if (gaveVision) {
            mc.player.removeEffect(MobEffects.NIGHT_VISION);
            gaveVision = false;
        }
    }

    private static void countClicks() {
        boolean down = mc.screen == null && GLFW.glfwGetMouseButton(mc.getWindow().handle(), 0) == GLFW.GLFW_PRESS;
        long t = System.currentTimeMillis();
        if (down && !mouseWasDown) clicks.add(t);
        mouseWasDown = down;
        while (!clicks.isEmpty() && t - clicks.peek() > 1000) clicks.poll();
    }

    static void drawHud(GuiGraphics g, boolean editing) {
        if (mc.player == null) return;
        for (Module m : MODULES) {
            if (!m.on) continue;
            if (m.name.equals("Armor HUD")) {
                int i = 0;
                for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
                    item(g, mc.player.getItemBySlot(s), m.x + 18 * i++, m.y, m.bg);
            } else if (m.name.equals("Inventory HUD")) {
                for (int i = 0; i < 27; i++)
                    item(g, mc.player.getInventory().getItem(i + 9), m.x + 18 * (i % 9), m.y + 18 * (i / 9), m.bg);
            } else {
                String text = text(m.name);
                if (text == null && editing) text = m.name;
                if (text == null || text.isEmpty()) continue;
                if (m.bg) {
                    g.fill(m.x, m.y, m.x + mc.font.width(text) + 8, m.y + 14, 0xB0101012);
                    g.fill(m.x, m.y, m.x + 2, m.y + 14, 0xFFDC143C);
                }
                g.drawString(mc.font, text, m.x + 5, m.y + 3, 0xFFFFFFFF);
            }
        }
    }

    private static void item(GuiGraphics g, ItemStack s, int x, int y, boolean bg) {
        if (bg) g.fill(x, y, x + 17, y + 17, 0x90101012);
        g.renderItem(s, x, y);
        g.renderItemDecorations(mc.font, s, x, y);
    }

    private static int count(Item item) {
        int n = 0;
        var inv = mc.player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++)
            if (inv.getItem(i).is(item)) n += inv.getItem(i).getCount();
        return n;
    }

    private static double nearestCrystal() {
        double best = -1;
        for (Entity e : mc.level.entitiesForRendering())
            if (e instanceof EndCrystal) {
                double d = mc.player.distanceTo(e);
                if (best < 0 || d < best) best = d;
            }
        return best;
    }

    private static String text(String name) {
        var p = mc.player;
        LivingEntity target = mc.crosshairPickEntity instanceof LivingEntity l ? l : null;
        switch (name) {
            case "Target HUD": return target == null ? null : String.format("%s  %.1f/%.0f HP", target.getName().getString(), target.getHealth(), target.getMaxHealth());
            case "Hit Indicators": return target != null && target.hurtTime > 0 ? "✖ HIT" : null;
            case "Totem Counter": return "Totems: " + count(Items.TOTEM_OF_UNDYING);
            case "CPS Counter": return "CPS: " + clicks.size();
            case "Crystal HUD": return "Crystals: " + count(Items.END_CRYSTAL);
            case "Explosion Range": {
                double d = nearestCrystal();
                return d < 0 ? null : String.format("Crystal %.1fm %s", d, d <= 12 ? "IN BLAST RANGE" : "safe distance");
            }
            case "Mace HUD": return "Maces: " + count(Items.MACE);
            case "Fall Distance": return String.format("Fall: %.1f", (double) p.fallDistance);
            case "Mace Information": return !p.getMainHandItem().is(Items.MACE) ? null : p.fallDistance > 1.5 ? "Smash READY" : "Smash: fall 1.5+ blocks";
            case "Coordinates": return String.format("XYZ %.0f %.0f %.0f", p.getX(), p.getY(), p.getZ());
            case "Potion HUD": {
                StringJoiner s = new StringJoiner(", ");
                for (var e : p.getActiveEffects()) s.add(e.getEffect().value().getDisplayName().getString() + " " + e.getDuration() / 20 + "s");
                return s.length() == 0 ? null : s.toString();
            }
            case "Ping": {
                var info = p.connection.getPlayerInfo(p.getUUID());
                return "Ping: " + (info == null ? 0 : info.getLatency()) + " ms";
            }
            case "FPS": return "FPS: " + mc.getFps();
            case "Speed Indicator": return String.format("%.2f m/s", Math.hypot(p.getX() - p.xo, p.getZ() - p.zo) * 20);
            case "Movement HUD": {
                var o = mc.options;
                return (o.keyUp.isDown() ? "[W]" : " W ") + (o.keyLeft.isDown() ? "[A]" : " A ") + (o.keyDown.isDown() ? "[S]" : " S ")
                     + (o.keyRight.isDown() ? "[D]" : " D ") + (o.keyJump.isDown() ? "[JUMP]" : "");
            }
            default: return null;
        }
    }
}
