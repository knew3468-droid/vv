package Dev.lyricszymu.music;

public record TrackInfo(
        String videoId,
        String title,
        String artist,
        String album,
        long durationSeconds,
        String sourcePlaylist
) {
    public String formattedDuration() {
        long mins = durationSeconds / 60;
        long secs = durationSeconds % 60;
        return String.format("%d:%02d", mins, secs);
    }
}
