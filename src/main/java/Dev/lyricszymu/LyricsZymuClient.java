package Dev.lyricszymu;

import Dev.lyricszymu.config.ModConfig;
import Dev.lyricszymu.gallery.GalleryManager;
import Dev.lyricszymu.hud.LyricsHudRenderer;
import Dev.lyricszymu.music.MusicAccountManager;
import Dev.lyricszymu.music.MusicPlayerService;
import Dev.lyricszymu.ui.TabletDashboardScreen;
import Dev.lyricszymu.wiki.MinecraftWikiService;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class LyricsZymuClient implements ClientModInitializer {
    public static final String MOD_ID = "lyricszymu";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static ModConfig config;
    private static MusicAccountManager accountManager;
    private static MusicPlayerService musicPlayerService;
    private static GalleryManager galleryManager;
    private static MinecraftWikiService wikiService;
    private static LyricsHudRenderer lyricsHudRenderer;

    private static KeyMapping openTabletKey;
    private static KeyMapping nextTrackKey;
    private static KeyMapping toggleShuffleKey;

    @Override
    public void onInitializeClient() {
        LOGGER.info("Initializing Lyrics Zymu Custom v1.6.0 (Clean Edition - MC 1.21.11)");

        config = ModConfig.load();
        accountManager = new MusicAccountManager(config);
        musicPlayerService = new MusicPlayerService(config, accountManager);
        galleryManager = new GalleryManager(config);
        wikiService = new MinecraftWikiService(config);
        lyricsHudRenderer = new LyricsHudRenderer(config, musicPlayerService);

        galleryManager.ensureFoldersExist();

        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath(MOD_ID, "main")
        );

        openTabletKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.lyricszymu.open_tablet",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_J,
                category
        ));

        nextTrackKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.lyricszymu.next_track",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_N,
                category
        ));

        toggleShuffleKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.lyricszymu.toggle_shuffle",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_M,
                category
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            musicPlayerService.tick();

            while (openTabletKey.consumeClick()) {
                if (client.screen == null) {
                    client.setScreen(new TabletDashboardScreen());
                }
            }
            while (nextTrackKey.consumeClick()) {
                musicPlayerService.nextTrack();
            }
            while (toggleShuffleKey.consumeClick()) {
                musicPlayerService.toggleShuffle();
            }
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            galleryManager.releaseAllTextures();
            musicPlayerService.shutdown();
            wikiService.shutdown();
            config.save();
        });
    }

    public static ModConfig getConfig() {
        return config;
    }

    public static MusicAccountManager getAccountManager() {
        return accountManager;
    }

    public static MusicPlayerService getMusicPlayerService() {
        return musicPlayerService;
    }

    public static GalleryManager getGalleryManager() {
        return galleryManager;
    }

    public static MinecraftWikiService getWikiService() {
        return wikiService;
    }

    public static LyricsHudRenderer getLyricsHudRenderer() {
        return lyricsHudRenderer;
    }
}
