package videocomposer.net;

import videocomposer.json.Json;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;

public final class HttpUtil {

    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .build();

    private HttpUtil() {}

    public static class ApiException extends IOException {
        public final int statusCode;
        public ApiException(int statusCode, String message) {
            super(message);
            this.statusCode = statusCode;
        }
    }

    public static String postJson(String url, String jsonBody, Map<String, String> headers) throws IOException, InterruptedException {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(120))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));
        if (headers != null) headers.forEach(b::header);
        HttpResponse<String> res = CLIENT.send(b.build(), BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (res.statusCode() >= 200 && res.statusCode() < 300) {
            return res.body();
        }
        throw new ApiException(res.statusCode(), res.body());
    }

    public static String getJson(String url, Map<String, String> headers) throws IOException, InterruptedException {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(60))
                .header("Accept", "application/json")
                .GET();
        if (headers != null) headers.forEach(b::header);
        HttpResponse<String> res = CLIENT.send(b.build(), BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (res.statusCode() >= 200 && res.statusCode() < 300) {
            return res.body();
        }
        throw new ApiException(res.statusCode(), res.body());
    }

    public static void putBytes(String url, byte[] data, String contentType) throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(180))
                .header("Content-Type", contentType)
                .PUT(BodyPublishers.ofByteArray(data))
                .build();
        HttpResponse<String> res = CLIENT.send(req, BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (res.statusCode() < 200 || res.statusCode() >= 300) {
            throw new ApiException(res.statusCode(), res.body());
        }
    }

    public static byte[] getBytes(String url) throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(180))
                .GET()
                .build();
        HttpResponse<byte[]> res = CLIENT.send(req, BodyHandlers.ofByteArray());
        if (res.statusCode() >= 200 && res.statusCode() < 300) {
            return res.body();
        }
        throw new ApiException(res.statusCode(), "ダウンロードに失敗しました (HTTP " + res.statusCode() + ")");
    }

    public static void downloadToFile(String url, Path dest) throws IOException, InterruptedException {
        byte[] data = getBytes(url);
        if (dest.getParent() != null) {
            Files.createDirectories(dest.getParent());
        }
        Files.write(dest, data);
    }

    /** 例外から人間向けの分かりやすいエラーメッセージを取り出す。 */
    public static String friendlyMessage(Throwable e) {
        if (e == null) return "不明なエラー";
        if (e instanceof ApiException) {
            String body = e.getMessage();
            if (body != null) {
                try {
                    int idx = body.indexOf('{');
                    if (idx >= 0) {
                        Object parsed = Json.parse(body.substring(idx));
                        Map<String, Object> m = Json.asMap(parsed);
                        Object msg = m.get("message");
                        if (msg != null) return String.valueOf(msg);
                    }
                } catch (Exception ignore) {
                    // フォールバックして生のbodyを返す
                }
            }
            return "APIエラー (HTTP " + ((ApiException) e).statusCode + "): " + body;
        }
        String msg = e.getMessage();
        return (msg == null || msg.isBlank()) ? e.toString() : msg;
    }
}
