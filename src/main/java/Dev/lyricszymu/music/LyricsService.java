package Dev.lyricszymu.music;

import Dev.lyricszymu.LyricsZymuClient;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Fetches timestamped LRC lyrics from LRCLIB for real-time HUD synchronization.
 */
public class LyricsService {
    private static final Pattern LRC_LINE_PATTERN = Pattern.compile("\\[(\\d{2}):(\\d{2})\\.(\\d{2,3})\\](.*)");
    private final HttpClient httpClient;

    public record TimedLyric(long timestampMs, String text) {}

    public LyricsService() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(8))
                .build();
    }

    public CompletableFuture<List<TimedLyric>> fetchSyncedLyricsAsync(TrackInfo track) {
        String q = URLEncoder.encode(track.title() + " " + track.artist(), StandardCharsets.UTF_8);
        String url = "https://lrclib.net/api/search?q=" + q;

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .header("User-Agent", "LyricsZymuCustom/1.6.0 (Fabric 1.21.11)")
                .GET()
                .build();

        return httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .thenApply(res -> {
                    if (res.statusCode() != 200) {
                        return List.<TimedLyric>of();
                    }
                    JsonArray arr = JsonParser.parseString(res.body()).getAsJsonArray();
                    for (int i = 0; i < arr.size(); i++) {
                        JsonObject item = arr.get(i).getAsJsonObject();
                        if (item.has("syncedLyrics") && !item.get("syncedLyrics").isJsonNull()) {
                            String lrc = item.get("syncedLyrics").getAsString();
                            if (!lrc.isBlank()) {
                                return parseLrc(lrc);
                            }
                        }
                    }
                    return List.<TimedLyric>of();
                })
                .exceptionally(ex -> {
                    LyricsZymuClient.LOGGER.debug("Lyrics lookup failed for {}", track.title(), ex);
                    return List.of();
                });
    }

    public static List<TimedLyric> parseLrc(String lrcContent) {
        List<TimedLyric> result = new ArrayList<>();
        for (String rawLine : lrcContent.split("\\R")) {
            Matcher matcher = LRC_LINE_PATTERN.matcher(rawLine.trim());
            if (matcher.matches()) {
                long minutes = Long.parseLong(matcher.group(1));
                long seconds = Long.parseLong(matcher.group(2));
                String fracStr = matcher.group(3);
                long millis = fracStr.length() == 2
                        ? Long.parseLong(fracStr) * 10L
                        : Long.parseLong(fracStr);
                long totalMs = (minutes * 60_000L) + (seconds * 1_000L) + millis;
                String text = matcher.group(4).trim();
                if (!text.isEmpty()) {
                    result.add(new TimedLyric(totalMs, text));
                }
            }
        }
        result.sort(Comparator.comparingLong(TimedLyric::timestampMs));
        return result;
    }
}
