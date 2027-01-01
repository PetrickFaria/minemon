package br.com.petrickfaria.minemon.gametest;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** Copies native game frames at three simulation-time samples per 20 Hz tick. */
final class ShowcaseFrameRecorder {
    static final String PIPE = System.getenv("MINEMON_SHOWCASE_PIPE");
    static final boolean ACTIVE = PIPE != null;
    private static final int WIDTH = Integer.parseInt(System.getenv().getOrDefault("MINEMON_SHOWCASE_WIDTH", "1920"));
    private static final int HEIGHT = Integer.parseInt(System.getenv().getOrDefault("MINEMON_SHOWCASE_HEIGHT", "1080"));
    private static FileChannel channel;
    private static int pending;

    private ShowcaseFrameRecorder() {}

    static void capture(Minecraft client) {
        RenderTarget target = client.getMainRenderTarget();
        var texture = target.getColorTexture();
        if (target.width != WIDTH || target.height != HEIGHT || texture.getFormat() != TextureFormat.RGBA8) {
            throw new IllegalStateException("Unexpected native Minecraft framebuffer: " + target.width + "x" + target.height
                    + " " + texture.getFormat());
        }
        if (channel == null) {
            try { channel = FileChannel.open(Path.of(PIPE), StandardOpenOption.WRITE); }
            catch (IOException ex) { throw new UncheckedIOException(ex); }
        }
        var device = RenderSystem.getDevice();
        var encoder = device.createCommandEncoder();
        var buffer = device.createBuffer(() -> "Minemon showcase frame", GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST,
                (long) WIDTH * HEIGHT * 4);
        pending++;
        encoder.copyTextureToBuffer(texture, buffer, 0, () -> {
            try (buffer; var mapped = device.createCommandEncoder().mapBuffer(buffer, true, false)) {
                var pixels = mapped.data();
                while (pixels.hasRemaining()) channel.write(pixels);
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            } finally {
                pending--;
            }
        }, 0);
    }

    static void finish(Minecraft client) {
        if (pending != 0) return;
        if (channel != null) {
            try { channel.close(); }
            catch (IOException ex) { throw new UncheckedIOException(ex); }
            channel = null;
        }
        client.stop();
    }
}
