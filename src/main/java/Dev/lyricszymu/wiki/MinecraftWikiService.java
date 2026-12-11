package Dev.lyricszymu.wiki;

import Dev.lyricszymu.LyricsZymuClient;
import Dev.lyricszymu.config.ModConfig;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Full in-game Minecraft Wikipedia client querying the official MediaWiki API
 * (minecraft.wiki & id.minecraft.wiki) with local JSON disk caching for offline reading.
 */
public class MinecraftWikiService {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final ModConfig config;
    private final HttpClient httpClient;
    private final Path cacheDir;

    public MinecraftWikiService(ModConfig config) {
        this.config = config;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        this.cacheDir = FabricLoader.getInstance().getConfigDir().resolve("lyricszymu_wiki_cache");
        try {
            Files.createDirectories(cacheDir);
        } catch (Exception ignored) {
        }
    }

    private String getApiBaseUrl() {
        return "id".equalsIgnoreCase(config.wikiLanguage)
                ? "https://id.minecraft.wiki/api.php"
                : "https://minecraft.wiki/api.php";
    }

    private String getWikiPageBaseUrl() {
        return "id".equalsIgnoreCase(config.wikiLanguage)
                ? "https://id.minecraft.wiki/w/"
                : "https://minecraft.wiki/w/";
    }

    public CompletableFuture<List<String>> searchArticlesAsync(String query) {
        if (query == null || query.isBlank()) {
            return CompletableFuture.completedFuture(config.pinnedWikiArticles);
        }
        String encoded = URLEncoder.encode(query.trim(), StandardCharsets.UTF_8);
        String url = getApiBaseUrl() + "?action=opensearch&search=" + encoded + "&limit=12&namespace=0&format=json";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .header("User-Agent", "LyricsZymuCustom/1.6.0 (Minecraft 1.21.11 Fabric)")
                .GET()
                .build();

        return httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .thenApply(res -> {
                    if (res.statusCode() != 200) {
                        return List.<String>of();
                    }
                    JsonArray root = JsonParser.parseString(res.body()).getAsJsonArray();
                    if (root.size() < 2) {
                        return List.<String>of();
                    }
                    JsonArray titles = root.get(1).getAsJsonArray();
                    List<String> results = new ArrayList<>();
                    for (JsonElement el : titles) {
                        results.add(el.getAsString());
                    }
                    return results;
                })
                .exceptionally(ex -> {
                    LyricsZymuClient.LOGGER.warn("Minecraft Wiki search failed", ex);
                    return List.of();
                });
    }

    public CompletableFuture<WikiArticle> fetchArticleAsync(String title) {
        String normalized = title.trim().replace(' ', '_');
        Path cachedFile = cacheDir.resolve(config.wikiLanguage + "_" + normalized.replaceAll("[^a-zA-Z0-9_-]", "_") + ".json");

        String encodedTitle = URLEncoder.encode(normalized, StandardCharsets.UTF_8);
        String url = getApiBaseUrl()
                + "?action=query&prop=extracts&explaintext=1&exsectionformat=plain&redirects=1&titles="
                + encodedTitle + "&format=json";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(12))
                .header("User-Agent", "LyricsZymuCustom/1.6.0 (Minecraft 1.21.11 Fabric)")
                .GET()
                .build();

        return httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .thenApply(res -> {
                    if (res.statusCode() == 200) {
                        WikiArticle parsed = parseQueryResponse(res.body(), title);
                        saveToCache(cachedFile, parsed);
                        return parsed;
                    }
                    return loadFromCache(cachedFile, title);
                })
                .exceptionally(ex -> loadFromCache(cachedFile, title));
    }

    private WikiArticle parseQueryResponse(String json, String requestedTitle) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        JsonObject pages = root.getAsJsonObject("query").getAsJsonObject("pages");
        String resolvedTitle = requestedTitle;
        String extract = "No article text found on Minecraft Wiki.";

        for (String pageId : pages.keySet()) {
            JsonObject page = pages.getAsJsonObject(pageId);
            if (page.has("title")) {
                resolvedTitle = page.get("title").getAsString();
            }
            if (page.has("extract")) {
                extract = page.get("extract").getAsString();
            }
            break;
        }

        List<String> paragraphs = new ArrayList<>();
        for (String block : extract.split("\\n\\n+")) {
            String trimmed = block.trim();
            if (!trimmed.isEmpty()) {
                paragraphs.add(trimmed);
            }
        }

        String summary = paragraphs.isEmpty() ? extract : paragraphs.get(0);
        String fullUrl = getWikiPageBaseUrl() + resolvedTitle.replace(' ', '_');
        return new WikiArticle(resolvedTitle, config.wikiLanguage, summary, paragraphs, fullUrl);
    }

    private void saveToCache(Path file, WikiArticle article) {
        try {
            Files.writeString(file, GSON.toJson(article), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    private WikiArticle loadFromCache(Path file, String fallbackTitle) {
        try {
            if (Files.exists(file)) {
                return GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), WikiArticle.class);
            }
        } catch (Exception ignored) {
        }
        return new WikiArticle(
                fallbackTitle,
                config.wikiLanguage,
                "Offline or article unavailable. Check your internet connection and retry.",
                List.of("Offline or article unavailable."),
                getWikiPageBaseUrl() + fallbackTitle.replace(' ', '_')
        );
    }

    public void shutdown() {
        // HttpClient cleans up daemon threads automatically
    }
}
