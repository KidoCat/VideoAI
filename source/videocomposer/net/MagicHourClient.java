package videocomposer.net;

import videocomposer.json.Json;
import videocomposer.json.JsonObject;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * MagicHour API (https://docs.magichour.ai) のクライアント。
 * - AI Image Generator: プロンプトのみから画像生成
 * - AI Image Editor: 既存画像 + プロンプトで画像編集
 * - Image-to-Video: 画像から動画生成
 * - Files: ローカル画像のアップロード
 */
public class MagicHourClient {

    private static final String BASE = "https://api.magichour.ai";

    private final Supplier<String> apiKeySupplier;

    public MagicHourClient(Supplier<String> apiKeySupplier) {
        this.apiKeySupplier = apiKeySupplier;
    }

    private Map<String, String> authHeaders() {
        Map<String, String> h = new LinkedHashMap<>();
        String key = apiKeySupplier.get();
        h.put("Authorization", "Bearer " + (key == null ? "" : key.trim()));
        return h;
    }

    public boolean hasApiKey() {
        String key = apiKeySupplier.get();
        return key != null && !key.isBlank();
    }

    public static class JobResult {
        public String status = "unknown";
        public List<String> downloadUrls = new ArrayList<>();
        public String errorMessage;

        public boolean isComplete() { return "complete".equals(status); }
        public boolean isFailed() { return "error".equals(status) || "canceled".equals(status); }
    }

    public interface StatusCallback {
        void onStatus(String status);
    }

    // ---------------- AI Image Generator (prompt -> image) ----------------

    public String createImageFromPrompt(String prompt, String aspectRatio, int imageCount) throws IOException, InterruptedException {
        JsonObject style = new JsonObject().set("prompt", prompt);
        JsonObject body = new JsonObject()
                .set("image_count", imageCount)
                .set("aspect_ratio", aspectRatio)
                .set("style", style);
        String resp = HttpUtil.postJson(BASE + "/v1/ai-image-generator", Json.stringify(body), authHeaders());
        Map<String, Object> map = Json.asMap(Json.parse(resp));
        return String.valueOf(map.get("id"));
    }

    // ---------------- AI Image Editor (image + prompt -> new image) ----------------

    public String createImageEdit(String prompt, List<String> imageFilePaths) throws IOException, InterruptedException {
        JsonObject style = new JsonObject().set("prompt", prompt);
        JsonObject assets = new JsonObject().set("image_file_paths", imageFilePaths);
        JsonObject body = new JsonObject()
                .set("image_count", 1)
                .set("style", style)
                .set("assets", assets);
        String resp = HttpUtil.postJson(BASE + "/v1/ai-image-editor", Json.stringify(body), authHeaders());
        Map<String, Object> map = Json.asMap(Json.parse(resp));
        return String.valueOf(map.get("id"));
    }

    public JobResult getImageStatus(String id) throws IOException, InterruptedException {
        String resp = HttpUtil.getJson(BASE + "/v1/image-projects/" + id, authHeaders());
        return parseJobResult(resp);
    }

    public JobResult pollImage(String id, StatusCallback cb) throws IOException, InterruptedException {
        return poll(() -> getImageStatus(id), cb);
    }

    // ---------------- Image to Video ----------------

    public String createImageToVideo(String imageFilePathOrUrl, String endImageFilePathOrUrl, String prompt,
                                      double endSeconds, String resolutionOrNull) throws IOException, InterruptedException {
        JsonObject assets = new JsonObject().set("image_file_path", imageFilePathOrUrl);
        if (endImageFilePathOrUrl != null && !endImageFilePathOrUrl.isBlank()) {
            assets.set("end_image_file_path", endImageFilePathOrUrl);
        }
        JsonObject body = new JsonObject()
                .set("end_seconds", endSeconds)
                .set("assets", assets);
        if (resolutionOrNull != null && !resolutionOrNull.isBlank()) {
            body.set("resolution", resolutionOrNull);
        }
        if (prompt != null && !prompt.isBlank()) {
            body.set("style", new JsonObject().set("prompt", prompt));
        }
        String resp = HttpUtil.postJson(BASE + "/v1/image-to-video", Json.stringify(body), authHeaders());
        Map<String, Object> map = Json.asMap(Json.parse(resp));
        return String.valueOf(map.get("id"));
    }

    public JobResult getVideoStatus(String id) throws IOException, InterruptedException {
        String resp = HttpUtil.getJson(BASE + "/v1/video-projects/" + id, authHeaders());
        return parseJobResult(resp);
    }

    public JobResult pollVideo(String id, StatusCallback cb) throws IOException, InterruptedException {
        return poll(() -> getVideoStatus(id), cb);
    }

    // ---------------- File upload ----------------

    public static class UploadResult {
        public String uploadUrl;
        public String filePath;
    }

    public UploadResult requestUploadUrl(String type, String extension) throws IOException, InterruptedException {
        JsonObject item = new JsonObject().set("type", type).set("extension", extension);
        JsonObject body = new JsonObject().set("items", List.of(item));
        String resp = HttpUtil.postJson(BASE + "/v1/files/upload-urls", Json.stringify(body), authHeaders());
        Map<String, Object> map = Json.asMap(Json.parse(resp));
        List<Object> items = Json.asList(map.get("items"));
        if (items.isEmpty()) throw new IOException("アップロードURLの取得に失敗しました");
        Map<String, Object> first = Json.asMap(items.get(0));
        UploadResult r = new UploadResult();
        r.uploadUrl = String.valueOf(first.get("upload_url"));
        r.filePath = String.valueOf(first.get("file_path"));
        return r;
    }

    /** ローカル画像ファイルをMagicHourのストレージへアップロードし、file_pathを返す。 */
    public String uploadLocalImage(File file) throws IOException, InterruptedException {
        String name = file.getName();
        String ext = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase() : "png";
        UploadResult ur = requestUploadUrl("image", ext);
        byte[] data = Files.readAllBytes(file.toPath());
        String contentType = switch (ext) {
            case "jpg", "jpeg" -> "image/jpeg";
            case "webp" -> "image/webp";
            case "gif" -> "image/gif";
            case "bmp" -> "image/bmp";
            default -> "image/png";
        };
        HttpUtil.putBytes(ur.uploadUrl, data, contentType);
        return ur.filePath;
    }

    // ---------------- Polling ----------------

    private interface StatusFetcher {
        JobResult fetch() throws IOException, InterruptedException;
    }

    private JobResult poll(StatusFetcher fetcher, StatusCallback cb) throws IOException, InterruptedException {
        int attempts = 0;
        while (true) {
            JobResult r = fetcher.fetch();
            if (cb != null) cb.onStatus(r.status);
            if (r.isComplete() || r.isFailed()) {
                return r;
            }
            attempts++;
            if (attempts > 300) {
                r.status = "error";
                r.errorMessage = "タイムアウトしました（生成に時間がかかりすぎています。しばらくしてから再度お試しください）";
                return r;
            }
            long sleepMs = Math.min(3000L + attempts * 300L, 8000L);
            Thread.sleep(sleepMs);
        }
    }

    private JobResult parseJobResult(String json) {
        Map<String, Object> map = Json.asMap(Json.parse(json));
        JobResult r = new JobResult();
        r.status = Json.getStr(map, "status", "unknown");
        Object err = map.get("error");
        if (err instanceof Map) {
            r.errorMessage = Json.getStr(Json.asMap(err), "message", "不明なエラーが発生しました");
        }
        for (Object d : Json.asList(map.get("downloads"))) {
            Map<String, Object> dm = Json.asMap(d);
            Object u = dm.get("url");
            if (u != null) r.downloadUrls.add(String.valueOf(u));
        }
        return r;
    }
}
