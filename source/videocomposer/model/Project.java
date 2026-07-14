package videocomposer.model;

import java.util.ArrayList;
import java.util.List;

public class Project {
    public String title = "無題プロジェクト";
    public String aspectRatio = "16:9"; // 16:9 / 9:16 / 1:1
    public List<Scene> scenes = new ArrayList<>();
    public String outputDir;            // このプロジェクトの出力先ディレクトリ（絶対パス）
    public String finalVideoPath;       // 結合済み最終動画のローカルパス（あれば）
}
