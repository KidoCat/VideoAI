package videocomposer.ui;

import videocomposer.AppConfig;
import videocomposer.model.GeneratedImage;
import videocomposer.model.Project;
import videocomposer.model.Scene;
import videocomposer.net.HttpUtil;
import videocomposer.net.MagicHourClient;
import videocomposer.net.GeminiClient;
import videocomposer.service.FfmpegUtil;
import videocomposer.service.ProjectStore;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

public class MainFrame extends JFrame {

    private final AppConfig config;
    private final MagicHourClient magicHourClient;
    private final GeminiClient geminiClient;

    private Project project;

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel centerCards = new JPanel();
    private final JPanel sceneListPanel = new JPanel();
    private final JTextField projectTitleField = new JTextField();
    private final JLabel aspectLabel = new JLabel();

    private static final String CARD_WELCOME = "welcome";
    private static final String CARD_PROJECT = "project";

    public MainFrame() {
        super("動画コンポーザー - MagicHour連携ツール");
        this.config = new AppConfig();
        this.magicHourClient = new MagicHourClient(config::magicHourKey);
        this.geminiClient = new GeminiClient(config::geminiKey, config::geminiModel);

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1180, 820);
        setMinimumSize(new Dimension(880, 600));
        setLocationRelativeTo(null);
        getContentPane().setBackground(Theme.BG);

        setJMenuBar(buildMenuBar());

        centerCards.setLayout(cardLayout);
        centerCards.add(buildWelcomeCard(), CARD_WELCOME);
        centerCards.add(buildProjectCard(), CARD_PROJECT);
        add(centerCards, BorderLayout.CENTER);

        cardLayout.show(centerCards, CARD_WELCOME);
    }

    // ---------------- Menu ----------------

    private JMenuBar buildMenuBar() {
        JMenuBar bar = new JMenuBar();

        JMenu fileMenu = new JMenu("ファイル");
        JMenuItem newItem = new JMenuItem("新規プロジェクト...");
        newItem.addActionListener(e -> onNewProject());
        JMenuItem openItem = new JMenuItem("プロジェクトを開く...");
        openItem.addActionListener(e -> onOpenProject());
        JMenuItem saveItem = new JMenuItem("保存");
        saveItem.addActionListener(e -> saveProjectSilently());
        JMenuItem exitItem = new JMenuItem("終了");
        exitItem.addActionListener(e -> System.exit(0));
        fileMenu.add(newItem);
        fileMenu.add(openItem);
        fileMenu.add(saveItem);
        fileMenu.addSeparator();
        fileMenu.add(exitItem);

        JMenu settingsMenu = new JMenu("設定");
        JMenuItem settingsItem = new JMenuItem("APIキー・出力先の設定...");
        settingsItem.addActionListener(e -> {
            SettingsDialog dlg = new SettingsDialog(this, config);
            dlg.setVisible(true);
        });
        settingsMenu.add(settingsItem);

        bar.add(fileMenu);
        bar.add(settingsMenu);
        return bar;
    }

    // ---------------- Welcome card ----------------

    private JComponent buildWelcomeCard() {
        JPanel wrap = new JPanel(new GridBagLayout());
        wrap.setBackground(Theme.BG);

        JPanel box = Theme.card();
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setPreferredSize(new Dimension(460, 280));

        JLabel title = new JLabel("動画コンポーザー");
        title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));
        title.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel sub = new JLabel("<html><center>パートごとに画像を作り、そこから動画を組み立てるツールです。<br>"
                + "まずは新規プロジェクトを作成してください。</center></html>");
        sub.setFont(Theme.FONT_BASE);
        sub.setForeground(Theme.SUBTEXT);
        sub.setAlignmentX(Component.CENTER_ALIGNMENT);

        JButton newBtn = Theme.primaryButton("＋ 新規プロジェクトを作成");
        newBtn.setAlignmentX(Component.CENTER_ALIGNMENT);
        newBtn.addActionListener(e -> onNewProject());

        JButton openBtn = Theme.secondaryButton("既存のプロジェクトを開く");
        openBtn.setAlignmentX(Component.CENTER_ALIGNMENT);
        openBtn.addActionListener(e -> onOpenProject());

        JButton settingsBtn = Theme.secondaryButton("APIキーを設定する");
        settingsBtn.setAlignmentX(Component.CENTER_ALIGNMENT);
        settingsBtn.addActionListener(e -> new SettingsDialog(this, config).setVisible(true));

        box.add(Box.createVerticalGlue());
        box.add(title);
        box.add(Box.createVerticalStrut(10));
        box.add(sub);
        box.add(Box.createVerticalStrut(22));
        box.add(newBtn);
        box.add(Box.createVerticalStrut(10));
        box.add(openBtn);
        box.add(Box.createVerticalStrut(10));
        box.add(settingsBtn);
        box.add(Box.createVerticalGlue());

        wrap.add(box);
        return wrap;
    }

    // ---------------- Project card ----------------

    private JComponent buildProjectCard() {
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(Theme.BG);
        root.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        root.add(buildToolbar(), BorderLayout.NORTH);

        sceneListPanel.setLayout(new BoxLayout(sceneListPanel, BoxLayout.Y_AXIS));
        sceneListPanel.setBackground(Theme.BG);
        JScrollPane scroll = new JScrollPane(sceneListPanel);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        root.add(scroll, BorderLayout.CENTER);

        return root;
    }

    private JComponent buildToolbar() {
        JPanel bar = Theme.card();
        bar.setLayout(new BorderLayout(10, 0));

        JPanel left = new JPanel();
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.setOpaque(false);
        projectTitleField.setFont(Theme.FONT_TITLE);
        projectTitleField.setBorder(BorderFactory.createEmptyBorder());
        projectTitleField.setOpaque(false);
        projectTitleField.setAlignmentX(Component.LEFT_ALIGNMENT);
        projectTitleField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            void update() { if (project != null) { project.title = projectTitleField.getText(); saveProjectSilently(); } }
            public void insertUpdate(javax.swing.event.DocumentEvent e) { update(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { update(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { update(); }
        });
        aspectLabel.setFont(Theme.FONT_SMALL);
        aspectLabel.setForeground(Theme.SUBTEXT);
        aspectLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        left.add(projectTitleField);
        left.add(aspectLabel);
        bar.add(left, BorderLayout.CENTER);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        JButton addPartBtn = Theme.secondaryButton("＋ パート追加");
        addPartBtn.addActionListener(e -> onAddPart());
        JButton generateVideoBtn = Theme.primaryButton("🎬 動画を生成する");
        generateVideoBtn.addActionListener(e -> onGenerateAllVideos());
        right.add(addPartBtn);
        right.add(generateVideoBtn);
        bar.add(right, BorderLayout.EAST);

        return bar;
    }

    // ---------------- Project lifecycle ----------------

    private void onNewProject() {
        NewProjectDialog dlg = new NewProjectDialog(this);
        dlg.setVisible(true);
        Project created = dlg.getResult();
        if (created == null) return;

        String safeName = created.title.replaceAll("[\\\\/:*?\"<>|]", "_");
        if (safeName.isBlank()) safeName = "project";
        Path outDir = Paths.get(config.outputDir(), safeName + "_" + System.currentTimeMillis());
        created.outputDir = outDir.toString();
        try {
            Files.createDirectories(outDir);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "出力フォルダを作成できませんでした: " + ex.getMessage(),
                    "エラー", JOptionPane.ERROR_MESSAGE);
            return;
        }

        this.project = created;
        rebuildSceneList();
        refreshToolbarFromProject();
        cardLayout.show(centerCards, CARD_PROJECT);
        saveProjectSilently();
    }

    private void onOpenProject() {
        JFileChooser chooser = new JFileChooser(config.outputDir());
        chooser.setFileFilter(new FileNameExtensionFilter("プロジェクトファイル (project.json)", "json"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File selected = chooser.getSelectedFile();
        try {
            Project loaded = ProjectStore.load(selected.toPath());
            if (loaded.outputDir == null || loaded.outputDir.isBlank()) {
                loaded.outputDir = selected.getParentFile().getAbsolutePath();
            }
            this.project = loaded;
            rebuildSceneList();
            refreshToolbarFromProject();
            cardLayout.show(centerCards, CARD_PROJECT);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "プロジェクトを開けませんでした: " + ex.getMessage(),
                    "エラー", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void refreshToolbarFromProject() {
        projectTitleField.setText(project.title);
        aspectLabel.setText("画面比率: " + project.aspectRatio + "　出力先: " + project.outputDir);
    }

    private void saveProjectSilently() {
        if (project == null || project.outputDir == null) return;
        try {
            ProjectStore.save(project, Paths.get(project.outputDir, ProjectStore.PROJECT_FILE_NAME));
        } catch (Exception ignored) {
            // 自動保存の失敗は致命的ではないため無視する
        }
    }

    // ---------------- Scene list management ----------------

    private void rebuildSceneList() {
        sceneListPanel.removeAll();
        for (int i = 0; i < project.scenes.size(); i++) {
            Scene sc = project.scenes.get(i);
            ScenePanel panel = new ScenePanel(sc, i + 1, project, magicHourClient, geminiClient, new ScenePanel.Listener() {
                @Override public void onDelete(Scene scene) { deleteScene(scene); }
                @Override public void onMoveUp(Scene scene) { moveScene(scene, -1); }
                @Override public void onMoveDown(Scene scene) { moveScene(scene, 1); }
                @Override public void onChanged() { saveProjectSilently(); }
            });
            panel.setAlignmentX(Component.LEFT_ALIGNMENT);
            sceneListPanel.add(panel);
            sceneListPanel.add(Box.createVerticalStrut(12));
        }
        sceneListPanel.revalidate();
        sceneListPanel.repaint();
    }

    private void onAddPart() {
        Scene sc = new Scene();
        sc.durationSeconds = 5.0;
        project.scenes.add(sc);
        rebuildSceneList();
        saveProjectSilently();
    }

    private void deleteScene(Scene scene) {
        project.scenes.remove(scene);
        rebuildSceneList();
        saveProjectSilently();
    }

    private void moveScene(Scene scene, int delta) {
        int idx = project.scenes.indexOf(scene);
        int newIdx = idx + delta;
        if (idx < 0 || newIdx < 0 || newIdx >= project.scenes.size()) return;
        project.scenes.remove(idx);
        project.scenes.add(newIdx, scene);
        rebuildSceneList();
        saveProjectSilently();
    }

    // ---------------- Whole-project video generation ----------------

    private void onGenerateAllVideos() {
        if (project == null || project.scenes.isEmpty()) return;
        if (!magicHourClient.hasApiKey()) {
            JOptionPane.showMessageDialog(this,
                    "MagicHourのAPIキーが設定されていません。メニューの「設定」から入力してください。",
                    "APIキー未設定", JOptionPane.WARNING_MESSAGE);
            return;
        }
        List<Scene> missing = new ArrayList<>();
        for (Scene sc : project.scenes) {
            if (!sc.hasSelectedImage()) missing.add(sc);
        }
        if (!missing.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "画像が未生成のパートがあります。すべてのパートで画像を生成してから実行してください。",
                    "準備が未完了です", JOptionPane.WARNING_MESSAGE);
            return;
        }

        ProgressDialog progress = new ProgressDialog(this, "動画を生成しています");
        String resolutionSetting = config.videoResolution();

        SwingWorker<List<Path>, String> worker = new SwingWorker<>() {
            boolean combined = false;

            @Override
            protected List<Path> doInBackground() throws Exception {
                List<Path> clipPaths = new ArrayList<>();
                int total = project.scenes.size();
                Path videosDir = Paths.get(project.outputDir, "videos");
                Files.createDirectories(videosDir);

                for (int i = 0; i < total; i++) {
                    if (progress.isCancelRequested()) throw new InterruptedException("キャンセルされました");
                    Scene sc = project.scenes.get(i);
                    int n = i + 1;

                    publish("パート " + n + "/" + total + ": 画像をアップロード中…");
                    GeneratedImage img = sc.getSelectedImage();
                    String filePath = magicHourClient.uploadLocalImage(new File(img.localPath));

                    publish("パート " + n + "/" + total + ": 動画を生成中…（数分かかる場合があります）");
                    String jobId = magicHourClient.createImageToVideo(
                            filePath, null, sc.videoPrompt, sc.durationSeconds,
                            (resolutionSetting == null || resolutionSetting.isBlank()) ? null : resolutionSetting);

                    MagicHourClient.JobResult result = magicHourClient.pollVideo(jobId, status ->
                            publish("パート " + n + "/" + total + ": " + translateStatus(status)));

                    if (!result.isComplete() || result.downloadUrls.isEmpty()) {
                        throw new RuntimeException("パート " + n + " の動画生成に失敗しました: "
                                + (result.errorMessage != null ? result.errorMessage : "不明なエラー"));
                    }

                    publish("パート " + n + "/" + total + ": ダウンロード中…");
                    Path clipPath = videosDir.resolve("part_" + n + ".mp4");
                    HttpUtil.downloadToFile(result.downloadUrls.get(0), clipPath);
                    sc.videoClipPath = clipPath.toString();
                    sc.videoStatus = "complete";
                    clipPaths.add(clipPath);
                }

                if (clipPaths.size() > 1 && FfmpegUtil.isAvailable()) {
                    publish("動画パーツを結合しています…");
                    Path finalPath = videosDir.resolve("final_output.mp4");
                    if (FfmpegUtil.concatenate(clipPaths, finalPath)) {
                        combined = true;
                        project.finalVideoPath = finalPath.toString();
                        List<Path> out = new ArrayList<>();
                        out.add(finalPath);
                        return out;
                    }
                }
                if (clipPaths.size() == 1) {
                    combined = true; // 1パートのみの場合は結合不要
                    project.finalVideoPath = clipPaths.get(0).toString();
                }
                return clipPaths;
            }

            @Override
            protected void process(List<String> chunks) {
                if (!chunks.isEmpty()) progress.setStatus(chunks.get(chunks.size() - 1));
            }

            @Override
            protected void done() {
                progress.closeDialog();
                try {
                    List<Path> resultPaths = get();
                    saveProjectSilently();
                    ResultDialog rd = new ResultDialog(MainFrame.this, "動画が完成しました！", resultPaths, combined);
                    rd.setVisible(true);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    if (cause instanceof InterruptedException) {
                        return; // ユーザーによるキャンセル
                    }
                    JOptionPane.showMessageDialog(MainFrame.this,
                            "動画生成に失敗しました:\n" + HttpUtil.friendlyMessage(cause),
                            "エラー", JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
        progress.setVisible(true);
    }

    private static String translateStatus(String raw) {
        return switch (raw) {
            case "queued" -> "順番待ちです…";
            case "rendering" -> "生成中です…";
            case "complete" -> "完了しました";
            case "error" -> "エラーが発生しました";
            case "canceled" -> "キャンセルされました";
            default -> raw;
        };
    }
}
