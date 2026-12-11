package Dev.lyricszymu.music;

import Dev.lyricszymu.config.ModConfig;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Native playback queue & state engine with Shuffle and Next/Previous track switching
 * driven directly by the logged-in YouTube Music account's library.
 */
public class MusicPlayerService {
    private final ModConfig config;
    private final MusicAccountManager accountManager;
    private final LyricsService lyricsService;
    private final Random random = new Random();

    private final List<TrackInfo> libraryTracks = new ArrayList<>();
    private final List<TrackInfo> activeQueue = new ArrayList<>();
    private List<LyricsService.TimedLyric> currentLyrics = List.of();

    private int queueIndex = -1;
    private boolean playing = false;
    private long elapsedMs = 0L;
    private long lastTickMs = 0L;

    public MusicPlayerService(ModConfig config, MusicAccountManager accountManager) {
        this.config = config;
        this.accountManager = accountManager;
        this.lyricsService = new LyricsService();

        if (accountManager.hasStoredSession()) {
            syncLibraryFromAccount();
        }
    }

    public void syncLibraryFromAccount() {
        accountManager.fetchUserLibraryTracksAsync().thenAccept(tracks -> {
            if (!tracks.isEmpty()) {
                libraryTracks.clear();
                libraryTracks.addAll(tracks);
                rebuildQueue(true);
            }
        });
    }

    public void rebuildQueue(boolean autoStart) {
        activeQueue.clear();
        activeQueue.addAll(libraryTracks);
        if (config.shuffleEnabled && activeQueue.size() > 1) {
            Collections.shuffle(activeQueue, random);
        }
        if (!activeQueue.isEmpty()) {
            queueIndex = 0;
            if (autoStart) {
                playTrackAt(0);
            }
        } else {
            queueIndex = -1;
            playing = false;
        }
    }

    public void playTrackAt(int index) {
        if (index < 0 || index >= activeQueue.size()) {
            return;
        }
        this.queueIndex = index;
        this.elapsedMs = 0L;
        this.lastTickMs = System.currentTimeMillis();
        this.playing = true;
        this.currentLyrics = List.of();

        TrackInfo track = activeQueue.get(index);
        lyricsService.fetchSyncedLyricsAsync(track).thenAccept(lines -> this.currentLyrics = lines);
    }

    public void togglePlayPause() {
        if (activeQueue.isEmpty() && !libraryTracks.isEmpty()) {
            rebuildQueue(true);
            return;
        }
        if (queueIndex >= 0) {
            this.playing = !this.playing;
            this.lastTickMs = System.currentTimeMillis();
        }
    }

    public void nextTrack() {
        if (activeQueue.isEmpty()) {
            return;
        }
        int nextIdx = queueIndex + 1;
        if (nextIdx >= activeQueue.size()) {
            if (config.shuffleEnabled && activeQueue.size() > 1) {
                Collections.shuffle(activeQueue, random);
            }
            nextIdx = 0;
        }
        playTrackAt(nextIdx);
    }

    public void previousTrack() {
        if (activeQueue.isEmpty()) {
            return;
        }
        if (elapsedMs > 4000L) {
            elapsedMs = 0L;
            lastTickMs = System.currentTimeMillis();
            return;
        }
        int prevIdx = (queueIndex - 1 + activeQueue.size()) % activeQueue.size();
        playTrackAt(prevIdx);
    }

    public void toggleShuffle() {
        config.shuffleEnabled = !config.shuffleEnabled;
        config.save();

        TrackInfo current = getCurrentTrack();
        activeQueue.clear();
        activeQueue.addAll(libraryTracks);

        if (config.shuffleEnabled && activeQueue.size() > 1) {
            Collections.shuffle(activeQueue, random);
        }

        if (current != null) {
            int foundIdx = activeQueue.indexOf(current);
            if (foundIdx > 0) {
                Collections.swap(activeQueue, 0, foundIdx);
            }
            queueIndex = activeQueue.isEmpty() ? -1 : 0;
        }
    }

    public void tick() {
        if (!playing || queueIndex < 0 || queueIndex >= activeQueue.size()) {
            lastTickMs = System.currentTimeMillis();
            return;
        }
        long now = System.currentTimeMillis();
        if (lastTickMs > 0L) {
            elapsedMs += (now - lastTickMs);
        }
        lastTickMs = now;

        TrackInfo track = activeQueue.get(queueIndex);
        long totalMs = Math.max(15_000L, track.durationSeconds() * 1000L);
        if (elapsedMs >= totalMs) {
            nextTrack();
        }
    }

    public TrackInfo getCurrentTrack() {
        if (queueIndex >= 0 && queueIndex < activeQueue.size()) {
            return activeQueue.get(queueIndex);
        }
        return null;
    }

    public List<TrackInfo> getActiveQueue() {
        return Collections.unmodifiableList(activeQueue);
    }

    public boolean isPlaying() {
        return playing;
    }

    public boolean isShuffleEnabled() {
        return config.shuffleEnabled;
    }

    public long getElapsedMs() {
        return elapsedMs;
    }

    public String getCurrentLyricLine() {
        if (currentLyrics.isEmpty()) {
            TrackInfo current = getCurrentTrack();
            return current != null ? "Playing from " + current.sourcePlaylist() : "";
        }
        String active = currentLyrics.get(0).text();
        for (LyricsService.TimedLyric line : currentLyrics) {
            if (line.timestampMs() <= elapsedMs) {
                active = line.text();
            } else {
                break;
            }
        }
        return active;
    }

    public String getNextLyricLine() {
        if (currentLyrics.isEmpty()) {
            return "";
        }
        for (LyricsService.TimedLyric line : currentLyrics) {
            if (line.timestampMs() > elapsedMs) {
                return line.text();
            }
        }
        return "";
    }

    public void shutdown() {
        playing = false;
    }
}
