package Dev.lyricszymu.ui;

import Dev.lyricszymu.LyricsZymuClient;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Clean, responsive Tablet Dashboard Screen combining:
 *  - Native YouTube Music Account Player & Shuffle/Next Controls
 *  - Photo Gallery with separated Photos & Screenshots folders
 *  - Full In-Game Minecraft Wikipedia Reader
 * All pro-mode paywalls and streamer-mode controls have been removed.
 */
public class TabletDashboardScreen extends Screen {
    public enum ActiveTab {
        MUSIC,
        GALLERY,
        WIKI
    }

    private ActiveTab activeTab = ActiveTab.MUSIC;
    private MusicTabView musicTabView;
    private GalleryTabView galleryTabView;
    private WikiTabView wikiTabView;

    public TabletDashboardScreen() {
        super(Component.translatable("screen.lyricszymu.tablet.title"));
    }

    @Override
    protected void init() {
        super.init();

        int tabletLeft = 24;
        int tabletTop = 18;
        int tabletWidth = this.width - 48;
        int tabletHeight = this.height - 36;

        // Top Navigation Bar inside Tablet Frame
        int tabWidth = 105;
        int tabY = tabletTop + 8;

        addRenderableWidget(Button.builder(Component.translatable("tab.lyricszymu.music"), btn -> switchTab(ActiveTab.MUSIC))
                .bounds(tabletLeft + 12, tabY, tabWidth, 20)
                .build());

        addRenderableWidget(Button.builder(Component.translatable("tab.lyricszymu.gallery"), btn -> switchTab(ActiveTab.GALLERY))
                .bounds(tabletLeft + 12 + tabWidth + 6, tabY, tabWidth, 20)
                .build());

        addRenderableWidget(Button.builder(Component.translatable("tab.lyricszymu.wiki"), btn -> switchTab(ActiveTab.WIKI))
                .bounds(tabletLeft + 12 + (tabWidth + 6) * 2, tabY, tabWidth, 20)
                .build());

        // HUD Toggle & Close Button
        boolean hudOn = LyricsZymuClient.getConfig().hudEnabled;
        addRenderableWidget(Button.builder(Component.literal(hudOn ? "HUD: ON" : "HUD: OFF"), btn -> {
                    LyricsZymuClient.getConfig().hudEnabled = !LyricsZymuClient.getConfig().hudEnabled;
                    LyricsZymuClient.getConfig().save();
                    btn.setMessage(Component.literal(LyricsZymuClient.getConfig().hudEnabled ? "HUD: ON" : "HUD: OFF"));
                })
                .bounds(tabletLeft + tabletWidth - 110, tabY, 72, 20)
                .build());

        addRenderableWidget(Button.builder(Component.literal("X"), btn -> onClose())
                .bounds(tabletLeft + tabletWidth - 32, tabY, 22, 20)
                .build());

        int contentTop = tabY + 28;
        int contentHeight = tabletHeight - 44;

        musicTabView = new MusicTabView(this, tabletLeft + 12, contentTop, tabletWidth - 24, contentHeight);
        galleryTabView = new GalleryTabView(this, tabletLeft + 12, contentTop, tabletWidth - 24, contentHeight);
        wikiTabView = new WikiTabView(this, tabletLeft + 12, contentTop, tabletWidth - 24, contentHeight);

        switch (activeTab) {
            case MUSIC -> musicTabView.initWidgets(this::addRenderableWidget);
            case GALLERY -> galleryTabView.initWidgets(this::addRenderableWidget);
            case WIKI -> wikiTabView.initWidgets(this::addRenderableWidget);
        }
    }

    private void switchTab(ActiveTab next) {
        if (this.activeTab != next) {
            this.activeTab = next;
            this.rebuildWidgets();
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Use a simple dark translucent overlay without double-blurring the screen
        graphics.fill(0, 0, this.width, this.height, 0x88000000);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int tabletLeft = 24;
        int tabletTop = 18;
        int tabletWidth = this.width - 48;
        int tabletHeight = this.height - 36;

        // Tablet Bezel & Body
        graphics.fill(tabletLeft - 3, tabletTop - 3, tabletLeft + tabletWidth + 3, tabletTop + tabletHeight + 3, 0xFF334155);
        graphics.fill(tabletLeft, tabletTop, tabletLeft + tabletWidth, tabletTop + tabletHeight, 0xEE0F172A);
        graphics.fill(tabletLeft, tabletTop + 32, tabletLeft + tabletWidth, tabletTop + 33, 0xFF1E293B);

        super.render(graphics, mouseX, mouseY, partialTick);

        switch (activeTab) {
            case MUSIC -> musicTabView.render(graphics, this.font, mouseX, mouseY);
            case GALLERY -> galleryTabView.render(graphics, this.font, mouseX, mouseY);
            case WIKI -> wikiTabView.render(graphics, this.font, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (activeTab == ActiveTab.WIKI && wikiTabView != null) {
            wikiTabView.onScroll(scrollY);
            return true;
        }
        if (activeTab == ActiveTab.GALLERY && galleryTabView != null) {
            galleryTabView.onScroll(scrollY);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
