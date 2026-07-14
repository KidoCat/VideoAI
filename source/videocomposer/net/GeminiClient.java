package videocomposer.net;

import videocomposer.json.Json;
import videocomposer.json.JsonObject;

import java.io.IOException;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Gemini API (generateContent) のクライアント。
 * プロンプト作成支援・画像の内容確認に使用する。
 */
public class GeminiClient {

    private static final String BASE = "https://generativelanguage.googleapis.com/v1beta/models/";
    private static final String DEFAULT_MODEL = "gemini-2.5-flash";

    private final Supplier<String> apiKeySupplier;
    private final Supplier<String> modelSupplier;

    public GeminiClient(Supplier<String> apiKeySupplier, Supplier<String> modelSupplier) {
        this.apiKeySupplier = apiKeySupplier;
        this.modelSupplier = modelSupplier;
    }

    public boolean hasApiKey() {
        String key = apiKeySupplier.get();
        return key != null && !key.isBlank();
    }

    public String generateText(String prompt) throws IOException, InterruptedException {
        JsonObject part = new JsonObject().set("text", prompt);
        JsonObject content = new JsonObject().set("parts", List.of(part));
        JsonObject body = new JsonObject().set("contents", List.of(content));
        return callGemini(body);
    }

    public String generateTextWithImage(String prompt, byte[] imageBytes, String mimeType) throws IOException, InterruptedException {
        JsonObject textPart = new JsonObject().set("text", prompt);
        JsonObject inlineData = new JsonObject()
                .set("mime_type", mimeType)
                .set("data", Base64.getEncoder().encodeToString(imageBytes));
        JsonObject imagePart = new JsonObject().set("inline_data", inlineData);
        JsonObject content = new JsonObject().set("parts", List.of(textPart, imagePart));
        JsonObject body = new JsonObject().set("contents", List.of(content));
        return callGemini(body);
    }

    private String callGemini(JsonObject body) throws IOException, InterruptedException {
        String model = modelSupplier.get();
        if (model == null || model.isBlank()) model = DEFAULT_MODEL;
        String url = BASE + model + ":generateContent";

        Map<String, String> headers = new LinkedHashMap<>();
        String key = apiKeySupplier.get();
        headers.put("x-goog-api-key", key == null ? "" : key.trim());

        String resp = HttpUtil.postJson(url, Json.stringify(body), headers);
        Map<String, Object> map = Json.asMap(Json.parse(resp));
        List<Object> candidates = Json.asList(map.get("candidates"));
        if (candidates.isEmpty()) {
            return "(AIからの応答が空でした。プロンプトの内容を変えて再度お試しください)";
        }
        Map<String, Object> first = Json.asMap(candidates.get(0));
        Map<String, Object> contentMap = Json.asMap(first.get("content"));
        List<Object> parts = Json.asList(contentMap.get("parts"));
        StringBuilder sb = new StringBuilder();
        for (Object p : parts) {
            Map<String, Object> pm = Json.asMap(p);
            Object t = pm.get("text");
            if (t != null) sb.append(String.valueOf(t));
        }
        return sb.toString();
    }
}
