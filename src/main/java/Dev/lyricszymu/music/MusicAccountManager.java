package Dev.lyricszymu.music;

import Dev.lyricszymu.LyricsZymuClient;
import Dev.lyricszymu.config.ModConfig;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Direct YouTube Music native account login and personalized library fetcher.
 * Uses user-supplied authenticated session cookies (SAPISID / __Secure-3PAPISID)
 * to compute SAPISIDHASH headers and fetch the user's real Liked Music and playlists.
 */
public class MusicAccountManager {
    private static final String YTM_BROWSE_URL = "https://music.youtube.com/youtubei/v1/browse?prettyPrint=false";
    private static final String YTM_ACCOUNT_URL = "https://music.youtube.com/youtubei/v1/account/account_menu?prettyPrint=false";
    private static final String YTM_ORIGIN = "https://music.youtube.com";

    private final ModConfig config;
    private final HttpClient httpClient;

    private volatile boolean authenticated = false;
    private volatile String statusMessage = "Not logged in";

    public MusicAccountManager(ModConfig config) {
        this.config = config;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        if (hasStoredSession()) {
            verifySessionAsync();
        }
    }

    public boolean hasStoredSession() {
        return config.ytMusicCookieHeader != null
                && !config.ytMusicCookieHeader.isBlank()
                && extractSapisid(config.ytMusicCookieHeader) != null;
    }

    public boolean isAuthenticated() {
        return authenticated;
    }

    public String getStatusMessage() {
        return statusMessage;
    }

    /**
     * Logs in directly using browser/account Cookie header containing SAPISID or __Secure-3PAPISID.
     */
    public CompletableFuture<Boolean> loginWithCookieHeader(String rawCookieHeader, int authUserIndex) {
        String cleaned = rawCookieHeader == null ? "" : rawCookieHeader.trim();
        String sapisid = extractSapisid(cleaned);
        if (sapisid == null) {
            this.authenticated = false;
            this.statusMessage = "Invalid session: SAPISID cookie missing";
            return CompletableFuture.completedFuture(false);
        }

        config.ytMusicCookieHeader = cleaned;
        config.ytMusicAuthUserIndex = Math.max(0, authUserIndex);
        config.save();
        return verifySessionAsync();
    }

    public void logout() {
        config.ytMusicCookieHeader = "";
        config.accountDisplayName = "";
        config.accountEmail = "";
        config.save();
        authenticated = false;
        statusMessage = "Logged out";
    }

    public CompletableFuture<Boolean> verifySessionAsync() {
        String sapisid = extractSapisid(config.ytMusicCookieHeader);
        if (sapisid == null) {
            authenticated = false;
            statusMessage = "Not logged in";
            return CompletableFuture.completedFuture(false);
        }

        statusMessage = "Verifying YouTube Music account...";
        String payload = buildInnerTubeContextJson();

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(YTM_ACCOUNT_URL))
                .timeout(Duration.ofSeconds(12))
                .header("Content-Type", "application/json")
                .header("Origin", YTM_ORIGIN)
                .header("Referer", YTM_ORIGIN + "/")
                .header("Cookie", config.ytMusicCookieHeader)
                .header("Authorization", buildSapisidHash(sapisid))
                .header("X-Goog-AuthUser", String.valueOf(config.ytMusicAuthUserIndex))
                .header("X-Origin", YTM_ORIGIN)
                .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                .build();

        return httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .thenApply(response -> {
                    if (response.statusCode() == 200) {
                        parseAccountProfile(response.body());
                        authenticated = true;
                        statusMessage = "Connected: " + (config.accountDisplayName.isBlank()
                                ? "YouTube Music Account"
                                : config.accountDisplayName);
                        return true;
                    }
                    authenticated = false;
                    statusMessage = "Auth rejected (HTTP " + response.statusCode() + ")";
                    return false;
                })
                .exceptionally(ex -> {
                    LyricsZymuClient.LOGGER.warn("YouTube Music account verification error", ex);
                    authenticated = false;
                    statusMessage = "Connection error: " + ex.getMessage();
                    return false;
                });
    }

    /**
     * Fetches the authenticated user's Liked Music library ("FEmusic_liked_videos").
     */
    public CompletableFuture<List<TrackInfo>> fetchUserLibraryTracksAsync() {
        String sapisid = extractSapisid(config.ytMusicCookieHeader);
        if (sapisid == null) {
            return CompletableFuture.completedFuture(List.of());
        }

        JsonObject root = JsonParser.parseString(buildInnerTubeContextJson()).getAsJsonObject();
        root.addProperty("browseId", "FEmusic_liked_videos");

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(YTM_BROWSE_URL))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .header("Origin", YTM_ORIGIN)
                .header("Referer", YTM_ORIGIN + "/playlist?list=LM")
                .header("Cookie", config.ytMusicCookieHeader)
                .header("Authorization", buildSapisidHash(sapisid))
                .header("X-Goog-AuthUser", String.valueOf(config.ytMusicAuthUserIndex))
                .header("X-Origin", YTM_ORIGIN)
                .POST(HttpRequest.BodyPublishers.ofString(root.toString(), StandardCharsets.UTF_8))
                .build();

        return httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .thenApply(response -> {
                    if (response.statusCode() != 200) {
                        LyricsZymuClient.LOGGER.warn("Failed to fetch liked music: HTTP {}", response.statusCode());
                        return List.<TrackInfo>of();
                    }
                    return extractTracksFromBrowseJson(response.body(), "Liked Music");
                })
                .exceptionally(ex -> {
                    LyricsZymuClient.LOGGER.error("Error fetching user library tracks", ex);
                    return List.of();
                });
    }

    private void parseAccountProfile(String json) {
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            String raw = root.toString();
            int emailIdx = raw.indexOf("@gmail.com");
            if (emailIdx > 1) {
                int start = raw.lastIndexOf('"', emailIdx);
                if (start >= 0) {
                    config.accountEmail = raw.substring(start + 1, emailIdx + 10);
                }
            }
            if (config.accountDisplayName.isBlank()) {
                config.accountDisplayName = config.accountEmail.isBlank() ? "YT Music User" : config.accountEmail;
            }
            config.save();
        } catch (Exception ignored) {
        }
    }

    private List<TrackInfo> extractTracksFromBrowseJson(String body, String playlistName) {
        List<TrackInfo> tracks = new ArrayList<>();
        try {
            JsonObject root = JsonParser.parseString(body).getAsJsonObject();
            collectResponsiveItems(root, tracks, playlistName);
        } catch (Exception e) {
            LyricsZymuClient.LOGGER.warn("Could not parse browse tracks JSON", e);
        }
        return tracks;
    }

    private void collectResponsiveItems(JsonElement element, List<TrackInfo> out, String playlistName) {
        if (element == null || element.isJsonNull()) {
            return;
        }
        if (element.isJsonObject()) {
            JsonObject obj = element.getAsJsonObject();
            if (obj.has("musicResponsiveListItemRenderer")) {
                TrackInfo parsed = parseListItem(obj.getAsJsonObject("musicResponsiveListItemRenderer"), playlistName);
                if (parsed != null) {
                    out.add(parsed);
                }
                return;
            }
            for (String key : obj.keySet()) {
                collectResponsiveItems(obj.get(key), out, playlistName);
            }
        } else if (element.isJsonArray()) {
            JsonArray arr = element.getAsJsonArray();
            for (JsonElement child : arr) {
                collectResponsiveItems(child, out, playlistName);
            }
        }
    }

    private TrackInfo parseListItem(JsonObject renderer, String playlistName) {
        try {
            String videoId = "";
            if (renderer.has("playlistItemData")) {
                JsonObject pid = renderer.getAsJsonObject("playlistItemData");
                if (pid.has("videoId")) {
                    videoId = pid.get("videoId").getAsString();
                }
            }
            if (videoId.isBlank()) {
                return null;
            }

            String title = "Unknown Title";
            String artist = "Unknown Artist";
            if (renderer.has("flexColumns")) {
                JsonArray cols = renderer.getAsJsonArray("flexColumns");
                if (!cols.isEmpty()) {
                    title = extractRunText(cols.get(0).getAsJsonObject(), title);
                }
                if (cols.size() > 1) {
                    artist = extractRunText(cols.get(1).getAsJsonObject(), artist);
                }
            }
            return new TrackInfo(videoId, title, artist, "YouTube Music", 210L, playlistName);
        } catch (Exception e) {
            return null;
        }
    }

    private String extractRunText(JsonObject flexCol, String fallback) {
        try {
            JsonArray runs = flexCol.getAsJsonObject("musicResponsiveListItemFlexColumnRenderer")
                    .getAsJsonObject("text")
                    .getAsJsonArray("runs");
            if (!runs.isEmpty()) {
                return runs.get(0).getAsJsonObject().get("text").getAsString();
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    private static String extractSapisid(String cookieHeader) {
        if (cookieHeader == null) return null;
        for (String part : cookieHeader.split(";")) {
            String trimmed = part.trim();
            if (trimmed.startsWith("__Secure-3PAPISID=")) {
                return trimmed.substring("__Secure-3PAPISID=".length());
            }
            if (trimmed.startsWith("SAPISID=")) {
                return trimmed.substring("SAPISID=".length());
            }
        }
        return null;
    }

    private static String buildSapisidHash(String sapisid) {
        try {
            long timestamp = Instant.now().getEpochSecond();
            String input = timestamp + " " + sapisid + " " + YTM_ORIGIN;
            MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
            byte[] digest = sha1.digest(input.getBytes(StandardCharsets.UTF_8));
            String hex = HexFormat.of().formatHex(digest);
            return "SAPISIDHASH " + timestamp + "_" + hex;
        } catch (Exception e) {
            throw new IllegalStateException("SHA-1 unavailable", e);
        }
    }

    private static String buildInnerTubeContextJson() {
        JsonObject client = new JsonObject();
        client.addProperty("clientName", "WEB_REMIX");
        client.addProperty("clientVersion", "1.20261101.01.00");
        client.addProperty("hl", "en");
        client.addProperty("gl", "ID");

        JsonObject context = new JsonObject();
        context.add("client", client);

        JsonObject root = new JsonObject();
        root.add("context", context);
        return root.toString();
    }
}
