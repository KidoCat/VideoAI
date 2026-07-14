package videocomposer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

public class AppConfig {
    private final Path configFile;
    private final Properties props = new Properties();

    public AppConfig() {
        String home = System.getProperty("user.home");
        Path dir = Paths.get(home, ".videocomposer");
        this.configFile = dir.resolve("config.properties");
        load();
    }

    private void load() {
        if (Files.exists(configFile)) {
            try (InputStream in = Files.newInputStream(configFile)) {
                props.load(in);
            } catch (IOException ignored) {
                // 読み込みに失敗した場合はデフォルト値を使う
            }
        }
        props.putIfAbsent("magichour.api.key", "");
        props.putIfAbsent("gemini.api.key", "");
        props.putIfAbsent("gemini.model", "gemini-2.5-flash");
        props.putIfAbsent("video.resolution", "");
        props.putIfAbsent("output.dir", Paths.get(System.getProperty("user.home"), "VideoComposerOutput").toString());
    }

    public void save() {
        try {
            if (configFile.getParent() != null) {
                Files.createDirectories(configFile.getParent());
            }
            try (OutputStream out = Files.newOutputStream(configFile)) {
                props.store(out, "Video Composer settings");
            }
        } catch (IOException ignored) {
            // 保存に失敗しても致命的ではないため無視する
        }
    }

    public String get(String key) { return props.getProperty(key, ""); }
    public void set(String key, String value) { props.setProperty(key, value == null ? "" : value); }

    public String magicHourKey() { return get("magichour.api.key"); }
    public String geminiKey() { return get("gemini.api.key"); }
    public String geminiModel() { return get("gemini.model"); }
    public String videoResolution() { return get("video.resolution"); }
    public String outputDir() { return get("output.dir"); }
}
