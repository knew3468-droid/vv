package Dev.lyricszymu.gallery;

import java.nio.file.Path;

public record GalleryItem(
        String fileName,
        Path filePath,
        GalleryFolderType folderType,
        long lastModifiedMillis,
        long sizeBytes
) {
    public String formattedSize() {
        if (sizeBytes < 1024) return sizeBytes + " B";
        if (sizeBytes < 1024 * 1024) return String.format("%.1f KB", sizeBytes / 1024.0);
        return String.format("%.2f MB", sizeBytes / (1024.0 * 1024.0));
    }
}
