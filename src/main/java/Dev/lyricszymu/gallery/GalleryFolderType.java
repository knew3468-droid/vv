package Dev.lyricszymu.gallery;

public enum GalleryFolderType {
    PHOTOS("Photos"),
    SCREENSHOTS("Screenshots");

    private final String label;

    GalleryFolderType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
