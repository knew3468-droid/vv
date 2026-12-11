package Dev.lyricszymu.gallery;

import Dev.lyricszymu.LyricsZymuClient;
import Dev.lyricszymu.config.ModConfig;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Manages the in-game Photo Gallery with strict separation between:
 *  1) Photos folder (lyricszymu/gallery/photos)
 *  2) Screenshots folder (Minecraft screenshots/ + lyricszymu/gallery/screenshots)
 * Uses a bounded texture cache (max 16 loaded textures) to protect mobile/low-RAM devices.
 */
public class GalleryManager {
    private static final int MAX_CACHED_TEXTURES = 16;

    public record LoadedTexture(ResourceLocation location, int width, int height) {}

    private final ModConfig config;
    private final Path gameDir;
    private final Map<Path, LoadedTexture> textureCache = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Path, LoadedTexture> eldest) {
            if (size() > MAX_CACHED_TEXTURES) {
                Minecraft.getInstance().getTextureManager().release(eldest.getValue().location());
                return true;
            }
            return false;
        }
    };

    public GalleryManager(ModConfig config) {
        this.config = config;
        this.gameDir = FabricLoader.getInstance().getGameDir();
    }

    public Path getPhotosDirectory() {
        return gameDir.resolve(config.photosFolder);
    }

    public Path getCustomScreenshotsDirectory() {
        return gameDir.resolve(config.customScreenshotsFolder);
    }

    public Path getDefaultMinecraftScreenshotsDirectory() {
        return gameDir.resolve("screenshots");
    }

    public void ensureFoldersExist() {
        try {
            Files.createDirectories(getPhotosDirectory());
            Files.createDirectories(getCustomScreenshotsDirectory());
            Files.createDirectories(getDefaultMinecraftScreenshotsDirectory());
        } catch (IOException e) {
            LyricsZymuClient.LOGGER.error("Failed to create gallery directories", e);
        }
    }

    public List<GalleryItem> listItems(GalleryFolderType folderType) {
        ensureFoldersExist();
        List<GalleryItem> items = new ArrayList<>();

        if (folderType == GalleryFolderType.PHOTOS) {
            scanFolder(getPhotosDirectory(), GalleryFolderType.PHOTOS, items);
        } else {
            scanFolder(getCustomScreenshotsDirectory(), GalleryFolderType.SCREENSHOTS, items);
            if (config.includeDefaultMinecraftScreenshots) {
                scanFolder(getDefaultMinecraftScreenshotsDirectory(), GalleryFolderType.SCREENSHOTS, items);
            }
        }

        items.sort(Comparator.comparingLong(GalleryItem::lastModifiedMillis).reversed());
        return items;
    }

    private void scanFolder(Path dir, GalleryFolderType type, List<GalleryItem> out) {
        if (!Files.isDirectory(dir)) {
            return;
        }
        try (Stream<Path> stream = Files.list(dir)) {
            stream.filter(Files::isRegularFile)
                    .filter(this::isSupportedImage)
                    .forEach(path -> {
                        try {
                            long modified = Files.getLastModifiedTime(path).toMillis();
                            long size = Files.size(path);
                            out.add(new GalleryItem(
                                    path.getFileName().toString(),
                                    path,
                                    type,
                                    modified,
                                    size
                            ));
                        } catch (IOException ignored) {
                        }
                    });
        } catch (IOException e) {
            LyricsZymuClient.LOGGER.warn("Error scanning gallery directory: {}", dir, e);
        }
    }

    private boolean isSupportedImage(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg");
    }

    public LoadedTexture getOrLoadTexture(GalleryItem item) {
        LoadedTexture cached = textureCache.get(item.filePath());
        if (cached != null) {
            return cached;
        }

        try (InputStream in = Files.newInputStream(item.filePath())) {
            NativeImage image = NativeImage.read(in);
            int width = image.getWidth();
            int height = image.getHeight();
            DynamicTexture dynamicTexture = new DynamicTexture(image);
            String safeId = "gallery_" + Integer.toHexString(item.filePath().toString().hashCode());
            ResourceLocation location = ResourceLocation.fromNamespaceAndPath(LyricsZymuClient.MOD_ID, safeId);
            Minecraft.getInstance().getTextureManager().register(location, dynamicTexture);

            LoadedTexture loaded = new LoadedTexture(location, width, height);
            textureCache.put(item.filePath(), loaded);
            return loaded;
        } catch (Exception e) {
            LyricsZymuClient.LOGGER.warn("Unable to decode image {}", item.filePath(), e);
            return null;
        }
    }

    public boolean deleteItem(GalleryItem item) {
        try {
            LoadedTexture cached = textureCache.remove(item.filePath());
            if (cached != null) {
                Minecraft.getInstance().getTextureManager().release(cached.location());
            }
            return Files.deleteIfExists(item.filePath());
        } catch (IOException e) {
            LyricsZymuClient.LOGGER.error("Failed to delete gallery item {}", item.filePath(), e);
            return false;
        }
    }

    public void releaseAllTextures() {
        for (LoadedTexture texture : textureCache.values()) {
            Minecraft.getInstance().getTextureManager().release(texture.location());
        }
        textureCache.clear();
    }
}
