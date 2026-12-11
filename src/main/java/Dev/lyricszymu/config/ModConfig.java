package Dev.lyricszymu.config;

import Dev.lyricszymu.LyricsZymuClient;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Clean JSON configuration for Lyrics Zymu Custom.
 * Pro-license locks, streamer mode flags, and unused telemetry fields are completely removed.
 */
public class ModConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("lyricszymu.json");

    // HUD Settings
    public boolean hudEnabled = true;
    public int hudOffsetX = 12;
    public int hudOffsetY = 12;
    public float hudScale = 1.0f;
    public int hudBackgroundAlpha = 140;

    // Native YouTube Music Account Session
    public String accountDisplayName = "";
    public String accountEmail = "";
    public String ytMusicCookieHeader = "";
    public int ytMusicAuthUserIndex = 0;
    public boolean shuffleEnabled = true;
    public int volumePercent = 80;

    // Gallery Folder Paths (relative to game directory)
    public String photosFolder = "lyricszymu/gallery/photos";
    public String customScreenshotsFolder = "lyricszymu/gallery/screenshots";
    public boolean includeDefaultMinecraftScreenshots = true;

    // Minecraft Wiki Settings
    public String wikiLanguage = "en"; // "en" (minecraft.wiki) or "id" (id.minecraft.wiki)
    public List<String> pinnedWikiArticles = new ArrayList<>(List.of(
            "Crafting",
            "Nether_Wart",
            "Enchanting",
            "Brewing",
            "Redstone_circuits"
    ));

    public static ModConfig load() {
        if (Files.exists(CONFIG_PATH)) {
            try {
                String json = Files.readString(CONFIG_PATH, StandardCharsets.UTF_8);
                ModConfig loaded = GSON.fromJson(json, ModConfig.class);
                if (loaded != null) {
                    return loaded;
                }
            } catch (Exception e) {
                LyricsZymuClient.LOGGER.error("Failed to read lyricszymu.json, restoring defaults", e);
            }
        }
        ModConfig defaults = new ModConfig();
        defaults.save();
        return defaults;
    }

    public void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LyricsZymuClient.LOGGER.error("Failed to save lyricszymu.json", e);
        }
    }
}
