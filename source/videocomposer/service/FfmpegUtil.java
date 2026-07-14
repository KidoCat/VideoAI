package videocomposer.service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * ffmpegがシステムにインストールされていれば、複数の動画クリップを1本に結合する。
 * ffmpegが無い場合は自動結合を諦め、各クリップを個別に提供する（呼び出し側でハンドリング）。
 */
public final class FfmpegUtil {
    private FfmpegUtil() {}

    public static boolean isAvailable() {
        try {
            Process p = new ProcessBuilder("ffmpeg", "-version").redirectErrorStream(true).start();
            boolean finished = p.waitFor(5, TimeUnit.SECONDS);
            if (!finished) {
                p.destroyForcibly();
                return false;
            }
            return p.exitValue() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    /** clipsを与えられた順序で連結し、outputFileへ書き出す。成功したらtrue。 */
    public static boolean concatenate(List<Path> clips, Path outputFile) {
        Path listFile = null;
        try {
            listFile = Files.createTempFile("vc_concat_", ".txt");
            StringBuilder sb = new StringBuilder();
            for (Path clip : clips) {
                String p = clip.toAbsolutePath().toString().replace("\\", "\\\\").replace("'", "\\'");
                sb.append("file '").append(p).append("'\n");
            }
            Files.writeString(listFile, sb.toString(), StandardCharsets.UTF_8);
            if (outputFile.getParent() != null) {
                Files.createDirectories(outputFile.getParent());
            }

            List<String> cmd = List.of(
                    "ffmpeg", "-y", "-f", "concat", "-safe", "0",
                    "-i", listFile.toAbsolutePath().toString(),
                    "-c", "copy",
                    outputFile.toAbsolutePath().toString());
            Process proc = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                while (r.readLine() != null) {
                    // ログは読み捨てる（デッドロック防止のため出力ストリームは必ず読み切る）
                }
            }
            boolean finished = proc.waitFor(10, TimeUnit.MINUTES);
            if (!finished) {
                proc.destroyForcibly();
                return false;
            }
            return proc.exitValue() == 0 && Files.exists(outputFile) && Files.size(outputFile) > 0;
        } catch (Exception e) {
            return false;
        } finally {
            if (listFile != null) {
                try { Files.deleteIfExists(listFile); } catch (Exception ignored) {}
            }
        }
    }
}
