package Dev.lyricszymu.ui;

import Dev.lyricszymu.LyricsZymuClient;
import Dev.lyricszymu.gallery.GalleryFolderType;
import Dev.lyricszymu.gallery.GalleryItem;
import Dev.lyricszymu.gallery.GalleryManager;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

public class GalleryTabView {
    private final TabletDashboardScreen parent;
    private final int x;
    private final int y;
    private final int width;
    private final int height;

    private GalleryFolderType activeFolder = GalleryFolderType.PHOTOS;
    private List<GalleryItem> currentItems = List.of();
    private int selectedIndex = 0;

    public GalleryTabView(TabletDashboardScreen parent, int x, int y, int width, int height) {
        this.parent = parent;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        refreshList();
    }

    private void refreshList() {
        this.currentItems = LyricsZymuClient.getGalleryManager().listItems(activeFolder);
        if (selectedIndex >= currentItems.size()) {
            selectedIndex = Math.max(0, currentItems.size() - 1);
        }
    }

    public void initWidgets(Consumer<AbstractWidget> adder) {
        // Folder Switchers: Photos vs Screenshots
        adder.accept(Button.builder(Component.literal("Folder: Photos"), btn -> {
                    activeFolder = GalleryFolderType.PHOTOS;
                    selectedIndex = 0;
                    refreshList();
                })
                .bounds(x, y + 4, 110, 20)
                .build());

        adder.accept(Button.builder(Component.literal("Folder: Screenshots"), btn -> {
                    activeFolder = GalleryFolderType.SCREENSHOTS;
                    selectedIndex = 0;
                    refreshList();
                })
                .bounds(x + 116, y + 4, 130, 20)
                .build());

        adder.accept(Button.builder(Component.literal("Refresh"), btn -> refreshList())
                .bounds(x + 252, y + 4, 64, 20)
                .build());

        adder.accept(Button.builder(Component.literal("Open Folder"), btn -> {
                    GalleryManager gm = LyricsZymuClient.getGalleryManager();
                    Path target = activeFolder == GalleryFolderType.PHOTOS
                            ? gm.getPhotosDirectory()
                            : gm.getCustomScreenshotsDirectory();
                    Util.getPlatform().openPath(target);
                })
                .bounds(x + 322, y + 4, 86, 20)
                .build());

        // Navigation & Delete controls
        int bottomY = y + height - 24;
        adder.accept(Button.builder(Component.literal("< Prev"), btn -> {
                    if (!currentItems.isEmpty()) {
                        selectedIndex = (selectedIndex - 1 + currentItems.size()) % currentItems.size();
                    }
                })
                .bounds(x, bottomY, 64, 20)
                .build());

        adder.accept(Button.builder(Component.literal("Next >"), btn -> {
                    if (!currentItems.isEmpty()) {
                        selectedIndex = (selectedIndex + 1) % currentItems.size();
                    }
                })
                .bounds(x + 70, bottomY, 64, 20)
                .build());

        adder.accept(Button.builder(Component.literal("Delete"), btn -> {
                    if (!currentItems.isEmpty() && selectedIndex < currentItems.size()) {
                        LyricsZymuClient.getGalleryManager().deleteItem(currentItems.get(selectedIndex));
                        refreshList();
                    }
                })
                .bounds(x + 140, bottomY, 64, 20)
                .build());
    }

    public void render(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        String folderBanner = "Active Folder: " + activeFolder.getLabel()
                + " (" + currentItems.size() + " images)";
        graphics.drawString(font, folderBanner, x, y + 30, 0xFF38BDF8, true);

        if (currentItems.isEmpty()) {
            GalleryManager gm = LyricsZymuClient.getGalleryManager();
            Path dir = activeFolder == GalleryFolderType.PHOTOS
                    ? gm.getPhotosDirectory()
                    : gm.getCustomScreenshotsDirectory();
            graphics.drawString(font, "No images found in " + activeFolder.getLabel() + ".", x, y + 52, 0xFFCBD5E1, true);
            graphics.drawString(font, "Path: " + dir.toAbsolutePath(), x, y + 66, 0xFF94A3B8, false);
            return;
        }

        GalleryItem selected = currentItems.get(selectedIndex);
        GalleryManager.LoadedTexture tex = LyricsZymuClient.getGalleryManager().getOrLoadTexture(selected);

        int previewTop = y + 46;
        int previewMaxW = width - 16;
        int previewMaxH = height - 88;

        if (tex != null && tex.width() > 0 && tex.height() > 0) {
            float scale = Math.min((float) previewMaxW / tex.width(), (float) previewMaxH / tex.height());
            int drawW = Math.max(16, (int) (tex.width() * scale));
            int drawH = Math.max(16, (int) (tex.height() * scale));
            int drawX = x + (previewMaxW - drawW) / 2;
            int drawY = previewTop + (previewMaxH - drawH) / 2;

            graphics.fill(drawX - 2, drawY - 2, drawX + drawW + 2, drawY + drawH + 2, 0xFF475569);
            graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    tex.location(),
                    drawX, drawY,
                    0.0f, 0.0f,
                    drawW, drawH,
                    drawW, drawH
            );
        }

        String caption = String.format("[%d/%d] %s (%s)",
                selectedIndex + 1, currentItems.size(), selected.fileName(), selected.formattedSize());
        graphics.drawString(font, font.plainSubstrByWidth(caption, width - 220), x + 214, y + height - 18, 0xFFE2E8F0, true);
    }

    public void onScroll(double delta) {
        if (currentItems.isEmpty()) return;
        if (delta < 0) {
            selectedIndex = (selectedIndex + 1) % currentItems.size();
        } else if (delta > 0) {
            selectedIndex = (selectedIndex - 1 + currentItems.size()) % currentItems.size();
        }
    }
}
