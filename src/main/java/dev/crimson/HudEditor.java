package dev.crimson;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class HudEditor extends Screen {
    private Module drag;
    private int dx, dy;

    public HudEditor() { super(Component.literal("HUD Editor")); }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { Config.save(); minecraft.setScreen(new ClickGui()); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        g.drawCenteredString(font, "Drag enabled HUD items. Esc to finish.", width / 2, height / 2, 0xFFDC143C);
        Crimson.drawHud(g, true);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
        for (Module m : Crimson.MODULES) {
            boolean inv = m.name.equals("Inventory HUD");
            int w = inv ? 162 : 80, h = inv ? 54 : 16;
            if (m.on && !m.cat.equals("Render") && e.x() >= m.x && e.x() < m.x + w && e.y() >= m.y && e.y() < m.y + h) {
                drag = m; dx = (int) e.x() - m.x; dy = (int) e.y() - m.y;
            }
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double ax, double ay) {
        if (drag != null) {
            drag.x = Math.max(0, Math.min(width - 16, (int) e.x() - dx));
            drag.y = Math.max(0, Math.min(height - 14, (int) e.y() - dy));
        }
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) { drag = null; Config.save(); return true; }
}
