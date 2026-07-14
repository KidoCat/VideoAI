package videocomposer.service;

import videocomposer.json.Json;
import videocomposer.json.JsonObject;
import videocomposer.model.GeneratedImage;
import videocomposer.model.Project;
import videocomposer.model.Scene;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ProjectStore {
    private ProjectStore() {}

    public static final String PROJECT_FILE_NAME = "project.json";

    public static void save(Project project, Path file) throws IOException {
        JsonObject root = new JsonObject()
                .set("title", project.title)
                .set("aspectRatio", project.aspectRatio)
                .set("outputDir", project.outputDir)
                .set("finalVideoPath", project.finalVideoPath);

        List<Object> sceneArr = new ArrayList<>();
        for (Scene sc : project.scenes) {
            JsonObject so = new JsonObject()
                    .set("id", sc.id)
                    .set("imagePrompt", sc.imagePrompt)
                    .set("videoPrompt", sc.videoPrompt)
                    .set("durationSeconds", sc.durationSeconds)
                    .set("selectedImageIndex", sc.selectedImageIndex)
                    .set("videoClipPath", sc.videoClipPath)
                    .set("videoStatus", sc.videoStatus);

            List<Object> imgArr = new ArrayList<>();
            for (GeneratedImage gi : sc.imageHistory) {
                imgArr.add(new JsonObject()
                        .set("remoteUrl", gi.remoteUrl)
                        .set("localPath", gi.localPath)
                        .set("timestamp", gi.timestamp));
            }
            so.set("imageHistory", imgArr);
            sceneArr.add(so);
        }
        root.set("scenes", sceneArr);

        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        Files.writeString(file, Json.stringify(root), StandardCharsets.UTF_8);
    }

    public static Project load(Path file) throws IOException {
        String text = Files.readString(file, StandardCharsets.UTF_8);
        Map<String, Object> root = Json.asMap(Json.parse(text));

        Project p = new Project();
        p.title = Json.getStr(root, "title", "無題プロジェクト");
        p.aspectRatio = Json.getStr(root, "aspectRatio", "16:9");
        p.outputDir = Json.getStr(root, "outputDir", null);
        p.finalVideoPath = Json.getStr(root, "finalVideoPath", null);

        for (Object so : Json.asList(root.get("scenes"))) {
            Map<String, Object> sm = Json.asMap(so);
            Scene sc = new Scene();
            sc.id = Json.getStr(sm, "id", UUID.randomUUID().toString());
            sc.imagePrompt = Json.getStr(sm, "imagePrompt", "");
            sc.videoPrompt = Json.getStr(sm, "videoPrompt", "");
            sc.durationSeconds = Json.getNum(sm, "durationSeconds", 5.0);
            sc.selectedImageIndex = (int) Json.getNum(sm, "selectedImageIndex", -1);
            sc.videoClipPath = Json.getStr(sm, "videoClipPath", null);
            sc.videoStatus = Json.getStr(sm, "videoStatus", "idle");

            for (Object io : Json.asList(sm.get("imageHistory"))) {
                Map<String, Object> im = Json.asMap(io);
                GeneratedImage gi = new GeneratedImage();
                gi.remoteUrl = Json.getStr(im, "remoteUrl", null);
                gi.localPath = Json.getStr(im, "localPath", null);
                gi.timestamp = (long) Json.getNum(im, "timestamp", System.currentTimeMillis());
                sc.imageHistory.add(gi);
            }
            p.scenes.add(sc);
        }
        return p;
    }
}
