package Dev.lyricszymu.ui;

import Dev.lyricszymu.LyricsZymuClient;
import Dev.lyricszymu.music.MusicAccountManager;
import Dev.lyricszymu.music.MusicPlayerService;
import Dev.lyricszymu.music.TrackInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;

public class MusicTabView {
    private final TabletDashboardScreen parent;
    private final int x;
    private final int y;
    private final int width;
    private final int height;

    private EditBox cookieInputBox;

    public MusicTabView(TabletDashboardScreen parent, int x, int y, int width, int height) {
        this.parent = parent;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public void initWidgets(Consumer<AbstractWidget> adder) {
        MusicAccountManager account = LyricsZymuClient.getAccountManager();
        MusicPlayerService player = LyricsZymuClient.getMusicPlayerService();

        // Native YouTube Music Account Cookie Input
        cookieInputBox = new EditBox(
                Minecraft.getInstance().font,
                x, y + 16,
                Math.min(340, width - 175), 20,
                Component.literal("YouTube Music Session Cookie (SAPISID)")
        );
        cookieInputBox.setMaxLength(8192);
        cookieInputBox.setHint(Component.literal("Paste YouTube Music Cookie header (SAPISID)..."));
        adder.accept(cookieInputBox);

        int btnX = x + cookieInputBox.getWidth() + 6;
        adder.accept(Button.builder(Component.literal("Login"), btn -> {
                    String raw = cookieInputBox.getValue();
                    account.loginWithCookieHeader(raw, LyricsZymuClient.getConfig().ytMusicAuthUserIndex)
                            .thenAccept(ok -> {
                                if (ok) {
                                    player.syncLibraryFromAccount();
                                }
                            });
                })
                .bounds(btnX, y + 16, 52, 20)
                .build());

        adder.accept(Button.builder(Component.literal("Sync Library"), btn -> player.syncLibraryFromAccount())
                .bounds(btnX + 56, y + 16, 78, 20)
                .build());

        adder.accept(Button.builder(Component.literal("Logout"), btn -> account.logout())
                .bounds(btnX + 138, y + 16, 52, 20)
                .build());

        // Playback Controls: Prev, Play/Pause, Next, Shuffle
        int controlY = y + 74;
        adder.accept(Button.builder(Component.literal("|< Prev"), btn -> player.previousTrack())
                .bounds(x, controlY, 64, 20)
                .build());

        adder.accept(Button.builder(Component.literal("Play / Pause"), btn -> player.togglePlayPause())
                .bounds(x + 68, controlY, 84, 20)
                .build());

        adder.accept(Button.builder(Component.literal("Next >|"), btn -> player.nextTrack())
                .bounds(x + 156, controlY, 64, 20)
                .build());

        adder.accept(Button.builder(
                        Component.literal(player.isShuffleEnabled() ? "Shuffle: ON" : "Shuffle: OFF"),
                        btn -> {
                            player.toggleShuffle();
                            btn.setMessage(Component.literal(player.isShuffleEnabled() ? "Shuffle: ON" : "Shuffle: OFF"));
                        })
                .bounds(x + 224, controlY, 88, 20)
                .build());
    }

    public void render(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        MusicAccountManager account = LyricsZymuClient.getAccountManager();
        MusicPlayerService player = LyricsZymuClient.getMusicPlayerService();

        graphics.drawString(font, "Native YouTube Music Account Login", x, y + 4, 0xFF38BDF8, true);
        graphics.drawString(font, "Status: " + account.getStatusMessage(), x, y + 42,
                account.isAuthenticated() ? 0xFF4ADE80 : 0xFFFBBF24, true);

        TrackInfo current = player.getCurrentTrack();
        String nowPlaying = current != null
                ? "Now Playing: " + current.title() + " — " + current.artist()
                : "Now Playing: None (Login & Sync Library to load your tracks)";
        graphics.drawString(font, font.plainSubstrByWidth(nowPlaying, width - 8), x, y + 58, 0xFFFFFFFF, true);

        // Queue list preview
        int listY = y + 104;
        graphics.drawString(font, "Your Account Queue (" + player.getActiveQueue().size() + " tracks):", x, listY, 0xFF94A3B8, true);
        listY += 14;

        List<TrackInfo> queue = player.getActiveQueue();
        int maxRows = Math.max(1, (height - 122) / 14);
        for (int i = 0; i < Math.min(queue.size(), maxRows); i++) {
            TrackInfo item = queue.get(i);
            boolean isCurrent = item.equals(current);
            String prefix = isCurrent ? "▶ " : (i + 1) + ". ";
            int color = isCurrent ? 0xFF38BDF8 : 0xFFE2E8F0;
            String line = prefix + item.title() + " - " + item.artist();
            graphics.drawString(font, font.plainSubstrByWidth(line, width - 12), x + 4, listY + (i * 14), color, false);
        }
    }
}
