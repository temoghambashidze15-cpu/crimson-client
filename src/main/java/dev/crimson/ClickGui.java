package dev.crimson;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;
import java.util.*;

public class ClickGui extends Screen {
    private static final String[] CATS = {"Combat", "Crystal", "Mace", "Player", "Movement", "Render", "Client"};
    private static final int W = 360, H = 224, RED = 0xFFDC143C, ROW = 0xFF1D1D21;
    private String cat = "Combat", search = "";
    private Module selected, binding;
    private int bindingGlobal, scroll; // 1 = open key, 2 = close key
    private float fade;
    private final List<Hit> hits = new ArrayList<>();
    private record Hit(int x, int y, int w, int h, Runnable left, Runnable right) {}

    public ClickGui() { super(Component.literal("Crimson Client")); }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { Config.save(); super.onClose(); }

    private void button(GuiGraphics g, int x, int y, int w, String label, boolean active, Runnable left, Runnable right) {
        g.fill(x, y, x + w, y + 18, active ? 0xFF4A0D18 : ROW);
        if (active) g.fill(x, y, x + 2, y + 18, RED);
        g.drawString(font, label, x + 7, y + 5, 0xFFFFFFFF);
        hits.add(new Hit(x, y, w, 18, left, right));
    }

    private static String keyName(int k) {
        return k < 0 ? "None" : InputConstants.Type.KEYSYM.getOrCreate(k).getDisplayName().getString();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        hits.clear();
        fade = Math.min(1, fade + delta * 0.2f);
        int x = (width - W) / 2, y = (height - H) / 2 + (int) ((1 - fade) * 14);
        g.fill(x, y, x + W, y + H, 0xF50D0D0F);
        g.fill(x, y, x + W, y + 2, RED);
        g.drawString(font, "CRIMSON CLIENT", x + 8, y + 9, RED);
        g.drawString(font, search.isEmpty() ? "Type to search..." : search + "_", x + 116, y + 9, search.isEmpty() ? 0xFF77777F : 0xFFFFFFFF);
        for (int i = 0; i < CATS.length; i++) {
            String c = CATS[i];
            button(g, x + 6, y + 26 + i * 20, 70, c, search.isEmpty() && c.equals(cat),
                   () -> { cat = c; search = ""; scroll = 0; selected = null; }, null);
        }
        if (search.isEmpty() && cat.equals("Client")) {
            int bx = x + 82, by = y + 26;
            button(g, bx, by, 160, "Open key: " + (bindingGlobal == 1 ? "..." : keyName(Config.openKey)), false, () -> bindingGlobal = 1, null);
            button(g, bx, by + 20, 160, "Close key: " + (bindingGlobal == 2 ? "..." : keyName(Config.closeKey)), false, () -> bindingGlobal = 2, null);
            button(g, bx, by + 40, 160, "Profile: " + Config.profile + "  >", false, Config::nextProfile, null);
            button(g, bx, by + 60, 160, "New profile", false, Config::newProfile, null);
            button(g, bx, by + 80, 160, "HUD editor", false, () -> minecraft.setScreen(new HudEditor()), null);
            button(g, bx, by + 100, 160, "Reset to defaults", false, Config::reset, null);
            return;
        }
        List<Module> list = Crimson.MODULES.stream().filter(m -> search.isEmpty() ? m.cat.equals(cat)
                : m.name.toLowerCase().contains(search.toLowerCase())).toList();
        scroll = Math.max(0, Math.min(scroll, list.size() - 9));
        for (int i = scroll; i < Math.min(list.size(), scroll + 9); i++) {
            Module m = list.get(i);
            int ry = y + 26 + (i - scroll) * 20;
            button(g, x + 82, ry, 160, m.name, m == selected, () -> m.on = !m.on, () -> selected = m);
            m.anim += ((m.on ? 1 : 0) - m.anim) * Math.min(1, delta * 0.5f);
            g.fill(x + 214, ry + 5, x + 236, ry + 13, m.on ? RED : 0xFF44444C);
            int knob = x + 214 + (int) (m.anim * 14);
            g.fill(knob, ry + 4, knob + 8, ry + 14, 0xFFFFFFFF);
        }
        g.drawString(font, "Left: toggle  Right: settings", x + 82, y + H - 12, 0xFF77777F);
        if (selected != null) {
            Module m = selected;
            g.drawString(font, m.name, x + 250, y + 30, RED);
            button(g, x + 248, y + 44, 106, "Key: " + (binding == m ? "..." : keyName(m.key)), false, () -> binding = m, () -> m.key = -1);
            button(g, x + 248, y + 64, 106, "HUD bg: " + (m.bg ? "On" : "Off"), false, () -> m.bg = !m.bg, null);
            if (m.name.contains("ESP") || m.name.equals("Crystal Visuals"))
                g.drawString(font, "Singleplayer only", x + 250, y + 90, 0xFF99999F);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
        for (Hit h : List.copyOf(hits))
            if (e.x() >= h.x && e.x() < h.x + h.w && e.y() >= h.y && e.y() < h.y + h.h) {
                Runnable r = e.button() == 1 ? h.right : h.left;
                if (r != null) { r.run(); if (minecraft.screen == this) Config.save(); }
                return true;
            }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        scroll -= (int) Math.signum(sy);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        int k = e.key();
        if (binding != null || bindingGlobal != 0) {
            if (k != 256) { // Escape cancels
                if (binding != null) binding.key = k;
                else if (bindingGlobal == 1) Config.openKey = k;
                else Config.closeKey = k;
            }
            binding = null; bindingGlobal = 0;
            Config.save();
            return true;
        }
        if (k == 256 || k == Config.closeKey) { onClose(); return true; }
        if (k == 259 && !search.isEmpty()) { search = search.substring(0, search.length() - 1); return true; }
        return super.keyPressed(e);
    }

    @Override
    public boolean charTyped(CharacterEvent e) {
        if (search.length() < 20) { search += e.codepointAsString(); scroll = 0; }
        return true;
    }
}
