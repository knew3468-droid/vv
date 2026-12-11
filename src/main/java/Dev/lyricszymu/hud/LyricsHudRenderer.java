package Dev.lyricszymu.hud;

import Dev.lyricszymu.config.ModConfig;
import Dev.lyricszymu.music.MusicPlayerService;
import Dev.lyricszymu.music.TrackInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

public class LyricsHudRenderer {
    private final ModConfig config;
    private final MusicPlayerService playerService;

    public LyricsHudRenderer(ModConfig config, MusicPlayerService playerService) {
        this.config = config;
        this.playerService = playerService;
    }

    public void render(GuiGraphics graphics) {
        if (!config.hudEnabled) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui) {
            return;
        }

        TrackInfo current = playerService.getCurrentTrack();
        if (current == null || !playerService.isPlaying()) {
            return;
        }

        Font font = mc.font;
        String titleLine = "♪ " + current.title() + " - " + current.artist()
                + (playerService.isShuffleEnabled() ? " [SHUFFLE]" : "");
        String activeLyric = playerService.getCurrentLyricLine();
        String nextLyric = playerService.getNextLyricLine();

        int maxWidth = Math.max(font.width(titleLine), Math.max(font.width(activeLyric), font.width(nextLyric)));
        int boxWidth = Math.min(280, maxWidth + 14);
        int boxHeight = nextLyric.isEmpty() ? 30 : 42;

        int x = config.hudOffsetX;
        int y = config.hudOffsetY;
        int bgColor = (Math.clamp(config.hudBackgroundAlpha, 0, 255) << 24) | 0x10141C;

        graphics.fill(x, y, x + boxWidth, y + boxHeight, bgColor);
        graphics.fill(x, y, x + 2, y + boxHeight, 0xFF38BDF8);

        graphics.drawString(font, font.plainSubstrByWidth(titleLine, boxWidth - 10), x + 6, y + 4, 0xFF93C5FD, true);
        graphics.drawString(font, font.plainSubstrByWidth(activeLyric, boxWidth - 10), x + 6, y + 16, 0xFFFFFFFF, true);

        if (!nextLyric.isEmpty()) {
            graphics.drawString(font, font.plainSubstrByWidth(nextLyric, boxWidth - 10), x + 6, y + 28, 0xFF94A3B8, true);
        }
    }
}
