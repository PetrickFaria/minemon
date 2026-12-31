package br.com.petrickfaria.minemon.menu;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;

/** Small shared vanilla-style drawing primitives; no interaction or server state. */
final class MinemonGui {
    private MinemonGui() { }
    static void text(GuiGraphics graphics, net.minecraft.client.gui.Font font, String text, float x, float y, int color) {
        graphics.drawString(font, text, Math.round(x), Math.round(y), color | 0xff000000, false);
    }

    static void text(GuiGraphics graphics, net.minecraft.client.gui.Font font, net.minecraft.network.chat.Component text, float x, float y, int color) {
        graphics.drawString(font, text, Math.round(x), Math.round(y), color | 0xff000000, false);
    }
    static net.minecraft.client.gui.components.Button button(int x,int y,int width,int height,
            net.minecraft.network.chat.Component label, net.minecraft.client.gui.components.Button.OnPress onPress) {
        return net.minecraft.client.gui.components.Button.builder(label,onPress).bounds(x,y,width,height).build();
    }

    static void panel(GuiGraphics p, int x, int y, int w, int h) {
        p.fill(x,y,x+w,y+h,0xFF373737);
        p.fill(x+1,y+1,x+w-1,y+h-1,0xFFFFFFFF);
        p.fill(x+3,y+3,x+w-1,y+h-1,0xFF555555);
        p.fill(x+3,y+3,x+w-3,y+h-3,0xFFC6C6C6);
    }
    static void slot(GuiGraphics p, int x, int y, int w, int h) {
        p.fill(x,y,x+w,y+h,0xFFFFFFFF);
        p.fill(x,y,x+w-1,y+h-1,0xFF373737);
        p.fill(x+1,y+1,x+w-1,y+h-1,0xFF8B8B8B);
    }
}
