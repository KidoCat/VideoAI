package videocomposer.ui;

import videocomposer.model.GeneratedImage;
import videocomposer.model.Project;
import videocomposer.model.Scene;
import videocomposer.net.GeminiClient;
import videocomposer.net.HttpUtil;
import videocomposer.net.MagicHourClient;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/** 動画1パート分のプロンプト入力・画像生成・再生成・履歴選択を扱うUIパネル。 */
public class ScenePanel extends JPanel {

    public interface Listener {
        void onDelete(Scene scene);
        void onMoveUp(Scene scene);
        void onMoveDown(Scene scene);
        void onChanged();
    }

    private final Scene scene;
    private final Project project;
    private final MagicHourClient magicHourClient;
    private final GeminiClient geminiClient;
    private final Listener listener;

    private final JLabel indexLabel = new JLabel();
    private final JTextArea imagePromptArea = new JTextArea(3, 20);
    private final JTextField videoPromptField = new JTextField();
    private JSpinner durationSpinner;
    private final JLabel statusLabel = new JLabel(" ");
    private final ImagePreviewPanel previewPanel = new ImagePreviewPanel();
    private final JPanel historyStrip = new JPanel();
    private final JButton generateBtn = Theme.primaryButton("画像を生成");
    private final JButton suggestBtn = Theme.smallButton("AIに相談");

    private boolean suppressAutosave = false;

    public ScenePanel(Scene scene, int displayIndex, Project project,
                       MagicHourClient magicHourClient, GeminiClient geminiClient, Listener listener) {
        this.scene = scene;
        this.project = project;
        this.magicHourClient = magicHourClient;
        this.geminiClient = geminiClient;
        this.listener = listener;

        setLayout(new BorderLayout(0, 10));
        setBackground(Theme.CARD_BG);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER, 1, true),
                new EmptyBorder(14, 16, 14, 16)));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, 330));

        add(buildHeader(), BorderLayout.NORTH);
        add(buildBody(), BorderLayout.CENTER);

        setDisplayIndex(displayIndex);
        loadFromScene();
        refreshHistoryStrip();
    }

    // ---------------- UI construction ----------------

    private JComponent buildHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);

        indexLabel.setFont(Theme.FONT_TITLE);
        indexLabel.setForeground(Theme.PRIMARY_DARK);
        header.add(indexLabel, BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        right.setOpaque(false);

        right.add(new JLabel("尺(秒):"));
        durationSpinner = new JSpinner(new SpinnerNumberModel(scene.durationSeconds, 1.0, 20.0, 1.0));
        durationSpinner.setPreferredSize(new Dimension(64, 26));
        durationSpinner.addChangeListener(e -> {
            scene.durationSeconds = ((Number) durationSpinner.getValue()).doubleValue();
            fireChanged();
        });
        right.add(durationSpinner);

        JButton up = Theme.smallButton("▲");
        up.addActionListener(e -> listener.onMoveUp(scene));
        right.add(up);

        JButton down = Theme.smallButton("▼");
        down.addActionListener(e -> listener.onMoveDown(scene));
        right.add(down);

        JButton del = Theme.dangerButton("削除");
        del.addActionListener(e -> {
            int ans = JOptionPane.showConfirmDialog(this, "このパートを削除しますか？",
                    "確認", JOptionPane.YES_NO_OPTION);
            if (ans == JOptionPane.YES_OPTION) listener.onDelete(scene);
        });
        right.add(del);

        header.add(right, BorderLayout.EAST);
        return header;
    }

    private JComponent buildBody() {
        JPanel body = new JPanel(new GridBagLayout());
        body.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.fill = GridBagConstraints.BOTH;
        gc.insets = new Insets(0, 0, 0, 14);

        // ---- left: prompts ----
        JPanel left = new JPanel();
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.setOpaque(false);

        JLabel l1 = new JLabel("画像プロンプト（このシーンに何を映すか）");
        l1.setFont(Theme.FONT_SMALL);
        l1.setForeground(Theme.SUBTEXT);
        l1.setAlignmentX(Component.LEFT_ALIGNMENT);
        left.add(l1);

        imagePromptArea.setLineWrap(true);
        imagePromptArea.setWrapStyleWord(true);
        imagePromptArea.setFont(Theme.FONT_BASE);
        imagePromptArea.getDocument().addDocumentListener(simpleDocListener(() -> {
            scene.imagePrompt = imagePromptArea.getText();
            fireChanged();
        }));
        JScrollPane promptScroll = new JScrollPane(imagePromptArea);
        promptScroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        promptScroll.setMaximumSize(new Dimension(3000, 90));
        left.add(promptScroll);

        left.add(Box.createVerticalStrut(6));
        JPanel promptButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        promptButtons.setOpaque(false);
        promptButtons.setAlignmentX(Component.LEFT_ALIGNMENT);
        suggestBtn.addActionListener(e -> onSuggestClicked());
        generateBtn.addActionListener(e -> onGenerateClicked());
        promptButtons.add(suggestBtn);
        promptButtons.add(generateBtn);
        left.add(promptButtons);

        left.add(Box.createVerticalStrut(10));
        JLabel l2 = new JLabel("動画の動き・カメラワーク（任意）");
        l2.setFont(Theme.FONT_SMALL);
        l2.setForeground(Theme.SUBTEXT);
        l2.setAlignmentX(Component.LEFT_ALIGNMENT);
        left.add(l2);
        videoPromptField.setFont(Theme.FONT_BASE);
        videoPromptField.setAlignmentX(Component.LEFT_ALIGNMENT);
        videoPromptField.setMaximumSize(new Dimension(3000, 30));
        videoPromptField.getDocument().addDocumentListener(simpleDocListener(() -> {
            scene.videoPrompt = videoPromptField.getText();
            fireChanged();
        }));
        left.add(videoPromptField);

        left.add(Box.createVerticalStrut(8));
        statusLabel.setFont(Theme.FONT_SMALL);
        statusLabel.setForeground(Theme.SUBTEXT);
        statusLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        left.add(statusLabel);

        gc.gridx = 0;
        gc.weightx = 0.55;
        body.add(left, gc);

        // ---- right: preview + history ----
        JPanel right = new JPanel();
        right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));
        right.setOpaque(false);
        previewPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        right.add(previewPanel);
        right.add(Box.createVerticalStrut(6));

        historyStrip.setLayout(new FlowLayout(FlowLayout.LEFT, 4, 2));
        historyStrip.setOpaque(false);
        historyStrip.setAlignmentX(Component.LEFT_ALIGNMENT);
        JScrollPane historyScroll = new JScrollPane(historyStrip,
                JScrollPane.VERTICAL_SCROLLBAR_NEVER, JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        historyScroll.setBorder(BorderFactory.createEmptyBorder());
        historyScroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        historyScroll.setPreferredSize(new Dimension(260, 56));
        historyScroll.setMaximumSize(new Dimension(3000, 56));
        right.add(historyScroll);

        gc.gridx = 1;
        gc.weightx = 0.45;
        gc.insets = new Insets(0, 0, 0, 0);
        body.add(right, gc);

        return body;
    }

    private DocumentListener simpleDocListener(Runnable r) {
        return new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { if (!suppressAutosave) r.run(); }
            @Override public void removeUpdate(DocumentEvent e) { if (!suppressAutosave) r.run(); }
            @Override public void changedUpdate(DocumentEvent e) { if (!suppressAutosave) r.run(); }
        };
    }

    private void fireChanged() {
        if (!suppressAutosave) listener.onChanged();
    }

    private void loadFromScene() {
        suppressAutosave = true;
        imagePromptArea.setText(scene.imagePrompt);
        videoPromptField.setText(scene.videoPrompt);
        suppressAutosave = false;
        refreshPreviewFromSelection();
    }

    public void setDisplayIndex(int index) {
        indexLabel.setText("パート " + index);
    }

    // ---------------- Image generation ----------------

    private void onGenerateClicked() {
        if (!magicHourClient.hasApiKey()) {
            JOptionPane.showMessageDialog(this,
                    "MagicHourのAPIキーが設定されていません。メニューの「設定」から入力してください。",
                    "APIキー未設定", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String prompt = imagePromptArea.getText().trim();
        if (prompt.isEmpty()) {
            JOptionPane.showMessageDialog(this, "画像プロンプトを入力してください。",
                    "入力不足", JOptionPane.WARNING_MESSAGE);
            return;
        }
        setBusy(true, "画像を生成しています…");

        SwingWorker<GeneratedImage, String> worker = new SwingWorker<>() {
            @Override
            protected GeneratedImage doInBackground() throws Exception {
                String id = magicHourClient.createImageFromPrompt(prompt, project.aspectRatio, 1);
                MagicHourClient.JobResult r = magicHourClient.pollImage(id, status -> publish(translateStatus(status)));
                if (!r.isComplete() || r.downloadUrls.isEmpty()) {
                    throw new RuntimeException(r.errorMessage != null ? r.errorMessage : "画像生成に失敗しました");
                }
                String remoteUrl = r.downloadUrls.get(0);
                Path imagesDir = Paths.get(project.outputDir, "images");
                String fileName = "scene_" + scene.id + "_" + System.currentTimeMillis() + ".png";
                Path dest = imagesDir.resolve(fileName);
                HttpUtil.downloadToFile(remoteUrl, dest);

                GeneratedImage gi = new GeneratedImage();
                gi.remoteUrl = remoteUrl;
                gi.localPath = dest.toString();
                return gi;
            }

            @Override
            protected void process(List<String> chunks) {
                if (!chunks.isEmpty()) statusLabel.setText(chunks.get(chunks.size() - 1));
            }

            @Override
            protected void done() {
                try {
                    GeneratedImage gi = get();
                    scene.imageHistory.add(gi);
                    scene.selectedImageIndex = scene.imageHistory.size() - 1;
                    refreshPreviewFromSelection();
                    refreshHistoryStrip();
                    statusLabel.setText("生成が完了しました");
                    listener.onChanged();
                } catch (Exception ex) {
                    statusLabel.setText(" ");
                    JOptionPane.showMessageDialog(ScenePanel.this,
                            "画像生成に失敗しました:\n" + HttpUtil.friendlyMessage(unwrap(ex)),
                            "エラー", JOptionPane.ERROR_MESSAGE);
                } finally {
                    setBusy(false, null);
                }
            }
        };
        worker.execute();
    }

    private void onSuggestClicked() {
        if (!geminiClient.hasApiKey()) {
            JOptionPane.showMessageDialog(this,
                    "GeminiのAPIキーが設定されていません。メニューの「設定」から入力してください。",
                    "APIキー未設定", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String current = imagePromptArea.getText().trim();
        setBusy(true, "AIに相談しています…");

        SwingWorker<String, Void> worker = new SwingWorker<>() {
            @Override
            protected String doInBackground() throws Exception {
                String ask = "あなたは短尺動画の画像生成プロンプトを考えるアシスタントです。"
                        + "プロジェクト名は「" + project.title + "」、全" + scene.durationSeconds + "秒程度のワンシーン用の画像プロンプトを考えます。"
                        + "ユーザーが今のところ考えている内容: 「" + (current.isEmpty() ? "（まだ未定）" : current) + "」。"
                        + "この動画のシーンに合う、画像生成AI向けの具体的で映像的な短いプロンプト案を日本語で3つ、"
                        + "1行につき1案、余計な説明なしで箇条書きしてください。";
                return geminiClient.generateText(ask);
            }

            @Override
            protected void done() {
                setBusy(false, null);
                try {
                    String result = get();
                    SuggestionDialog dialog = new SuggestionDialog(
                            (Frame) SwingUtilities.getWindowAncestor(ScenePanel.this), result);
                    dialog.setVisible(true);
                    String adopted = dialog.getAdoptedSuggestion();
                    if (adopted != null) {
                        imagePromptArea.setText(adopted);
                    }
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(ScenePanel.this,
                            "AIへの相談に失敗しました:\n" + HttpUtil.friendlyMessage(unwrap(ex)),
                            "エラー", JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }

    private void setBusy(boolean busy, String statusText) {
        generateBtn.setEnabled(!busy);
        suggestBtn.setEnabled(!busy);
        if (statusText != null) statusLabel.setText(statusText);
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

    private static Throwable unwrap(Exception ex) {
        Throwable cause = ex.getCause();
        return cause != null ? cause : ex;
    }

    // ---------------- Preview / history ----------------

    private void refreshPreviewFromSelection() {
        GeneratedImage gi = scene.getSelectedImage();
        if (gi == null || gi.localPath == null) {
            previewPanel.setImage(null);
            return;
        }
        loadImageAsync(gi.localPath, previewPanel::setImage);
    }

    private void loadImageAsync(String path, java.util.function.Consumer<BufferedImage> onLoaded) {
        SwingWorker<BufferedImage, Void> worker = new SwingWorker<>() {
            @Override
            protected BufferedImage doInBackground() {
                try {
                    File f = new File(path);
                    if (!f.exists()) return null;
                    return ImageIO.read(f);
                } catch (Exception e) {
                    return null;
                }
            }

            @Override
            protected void done() {
                try {
                    onLoaded.accept(get());
                } catch (Exception ignored) {
                }
            }
        };
        worker.execute();
    }

    private void refreshHistoryStrip() {
        historyStrip.removeAll();
        for (int i = 0; i < scene.imageHistory.size(); i++) {
            int idx = i;
            GeneratedImage gi = scene.imageHistory.get(i);
            JButton thumb = new JButton();
            thumb.setPreferredSize(new Dimension(44, 44));
            thumb.setMargin(new Insets(0, 0, 0, 0));
            boolean selected = idx == scene.selectedImageIndex;
            thumb.setBorder(BorderFactory.createLineBorder(
                    selected ? Theme.THUMB_SELECTED : Theme.BORDER, selected ? 3 : 1));
            thumb.setToolTipText("この画像を使用する");
            thumb.addActionListener(e -> {
                scene.selectedImageIndex = idx;
                refreshPreviewFromSelection();
                refreshHistoryStrip();
                listener.onChanged();
            });
            historyStrip.add(thumb);

            if (gi.localPath != null) {
                loadImageAsync(gi.localPath, img -> {
                    if (img != null) {
                        Image scaled = img.getScaledInstance(40, 40, Image.SCALE_SMOOTH);
                        thumb.setIcon(new ImageIcon(scaled));
                    }
                });
            }
        }
        historyStrip.revalidate();
        historyStrip.repaint();
    }

    // ---------------- inner: image preview panel ----------------

    private static class ImagePreviewPanel extends JPanel {
        private BufferedImage image;

        ImagePreviewPanel() {
            setBackground(new Color(0xEDEEF3));
            setBorder(BorderFactory.createLineBorder(Theme.BORDER));
            setPreferredSize(new Dimension(260, 180));
            setMaximumSize(new Dimension(3000, 180));
        }

        void setImage(BufferedImage img) {
            this.image = img;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            if (image != null) {
                double scale = Math.min((double) w / image.getWidth(), (double) h / image.getHeight());
                int iw = Math.max(1, (int) (image.getWidth() * scale));
                int ih = Math.max(1, (int) (image.getHeight() * scale));
                int x = (w - iw) / 2, y = (h - ih) / 2;
                g2.drawImage(image, x, y, iw, ih, null);
            } else {
                String text = "画像はまだありません";
                g2.setColor(Theme.SUBTEXT);
                g2.setFont(Theme.FONT_SMALL);
                FontMetrics fm = g2.getFontMetrics();
                int tw = fm.stringWidth(text);
                g2.drawString(text, (w - tw) / 2, h / 2);
            }
            g2.dispose();
        }
    }
}
