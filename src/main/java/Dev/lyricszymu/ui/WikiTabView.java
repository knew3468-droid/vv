package Dev.lyricszymu.ui;

import Dev.lyricszymu.LyricsZymuClient;
import Dev.lyricszymu.wiki.MinecraftWikiService;
import Dev.lyricszymu.wiki.WikiArticle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class WikiTabView {
    private final TabletDashboardScreen parent;
    private final int x;
    private final int y;
    private final int width;
    private final int height;

    private EditBox searchBox;
    private List<String> searchResults = new ArrayList<>();
    private WikiArticle currentArticle;
    private int scrollOffsetLines = 0;

    public WikiTabView(TabletDashboardScreen parent, int x, int y, int width, int height) {
        this.parent = parent;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.searchResults = new ArrayList<>(LyricsZymuClient.getConfig().pinnedWikiArticles);
        if (!searchResults.isEmpty()) {
            loadArticle(searchResults.get(0));
        }
    }

    private void loadArticle(String title) {
        MinecraftWikiService wiki = LyricsZymuClient.getWikiService();
        wiki.fetchArticleAsync(title).thenAccept(article -> {
            this.currentArticle = article;
            this.scrollOffsetLines = 0;
        });
    }

    public void initWidgets(Consumer<AbstractWidget> adder) {
        MinecraftWikiService wiki = LyricsZymuClient.getWikiService();

        searchBox = new EditBox(
                Minecraft.getInstance().font,
                x, y + 4,
                Math.min(260, width - 220), 20,
                Component.literal("Search Minecraft Wiki")
        );
        searchBox.setHint(Component.literal("Search blocks, mobs, recipes, biomes..."));
        adder.accept(searchBox);

        int btnX = x + searchBox.getWidth() + 6;
        adder.accept(Button.builder(Component.literal("Search"), btn -> {
                    wiki.searchArticlesAsync(searchBox.getValue()).thenAccept(results -> {
                        this.searchResults = results;
                        if (!results.isEmpty()) {
                            loadArticle(results.get(0));
                        }
                    });
                })
                .bounds(btnX, y + 4, 58, 20)
                .build());

        // Toggle EN / ID Minecraft Wiki language
        adder.accept(Button.builder(
                        Component.literal("Wiki: " + LyricsZymuClient.getConfig().wikiLanguage.toUpperCase()),
                        btn -> {
                            String cur = LyricsZymuClient.getConfig().wikiLanguage;
                            String next = "en".equalsIgnoreCase(cur) ? "id" : "en";
                            LyricsZymuClient.getConfig().wikiLanguage = next;
                            LyricsZymuClient.getConfig().save();
                            btn.setMessage(Component.literal("Wiki: " + next.toUpperCase()));
                            if (currentArticle != null) {
                                loadArticle(currentArticle.title());
                            }
                        })
                .bounds(btnX + 64, y + 4, 68, 20)
                .build());

        adder.accept(Button.builder(Component.literal("Open Web"), btn -> {
                    if (currentArticle != null) {
                        Util.getPlatform().openUri(currentArticle.fullUrl());
                    }
                })
                .bounds(btnX + 138, y + 4, 72, 20)
                .build());

        // Quick topic buttons from top search results
        int pillX = x;
        int pillY = y + 28;
        for (int i = 0; i < Math.min(searchResults.size(), 5); i++) {
            final String topic = searchResults.get(i);
            int pillW = Math.min(100, Minecraft.getInstance().font.width(topic) + 14);
            if (pillX + pillW > x + width) break;
            adder.accept(Button.builder(Component.literal(topic), btn -> loadArticle(topic))
                    .bounds(pillX, pillY, pillW, 18)
                    .build());
            pillX += pillW + 4;
        }
    }

    public void render(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        int readerTop = y + 52;
        int readerHeight = height - 56;

        graphics.fill(x, readerTop, x + width, readerTop + readerHeight, 0x881E293B);

        if (currentArticle == null) {
            graphics.drawString(font, "Loading Minecraft Wiki...", x + 8, readerTop + 8, 0xFF94A3B8, true);
            return;
        }

        graphics.drawString(font, currentArticle.title() + " (" + currentArticle.language().toUpperCase() + ")",
                x + 8, readerTop + 6, 0xFF38BDF8, true);

        List<FormattedCharSequence> wrappedLines = new ArrayList<>();
        int textWidth = width - 18;
        for (String section : currentArticle.sections()) {
            wrappedLines.addAll(font.split(Component.literal(section), textWidth));
            wrappedLines.add(FormattedCharSequence.EMPTY);
        }

        int lineHeight = 11;
        int visibleRows = Math.max(1, (readerHeight - 24) / lineHeight);
        int maxScroll = Math.max(0, wrappedLines.size() - visibleRows);
        scrollOffsetLines = Math.clamp(scrollOffsetLines, 0, maxScroll);

        int drawY = readerTop + 20;
        for (int i = scrollOffsetLines; i < Math.min(wrappedLines.size(), scrollOffsetLines + visibleRows); i++) {
            graphics.drawString(font, wrappedLines.get(i), x + 8, drawY, 0xFFE2E8F0, false);
            drawY += lineHeight;
        }
    }

    public void onScroll(double delta) {
        if (delta < 0) {
            scrollOffsetLines += 3;
        } else if (delta > 0) {
            scrollOffsetLines = Math.max(0, scrollOffsetLines - 3);
        }
    }
}
