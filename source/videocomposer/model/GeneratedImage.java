package videocomposer.model;

public class GeneratedImage {
    public String remoteUrl;   // MagicHour上のURL（image-to-videoにそのまま使える）
    public String localPath;   // ローカルに保存したファイルパス（プレビュー表示用）
    public long timestamp = System.currentTimeMillis();
}
