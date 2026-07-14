package videocomposer.model;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class Scene {
    public String id = UUID.randomUUID().toString();

    public String imagePrompt = "";     // 画像生成に使うプロンプト
    public String videoPrompt = "";     // 動画化する際の動きの説明（任意）
    public double durationSeconds = 5.0;

    public List<GeneratedImage> imageHistory = new ArrayList<>();
    public int selectedImageIndex = -1;

    public String videoClipPath;        // 生成済み動画クリップのローカルパス
    public String videoStatus = "idle"; // idle / queued / rendering / complete / error

    public GeneratedImage getSelectedImage() {
        if (selectedImageIndex >= 0 && selectedImageIndex < imageHistory.size()) {
            return imageHistory.get(selectedImageIndex);
        }
        return null;
    }

    public boolean hasSelectedImage() {
        return getSelectedImage() != null;
    }
}
