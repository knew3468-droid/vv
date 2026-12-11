package Dev.lyricszymu.wiki;

import java.util.List;

public record WikiArticle(
        String title,
        String language,
        String summary,
        List<String> sections,
        String fullUrl
) {}
