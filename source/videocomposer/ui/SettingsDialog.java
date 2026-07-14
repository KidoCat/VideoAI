package videocomposer.ui;

import videocomposer.AppConfig;

import javax.swing.*;
import java.awt.*;

/** MagicHour / Gemini のAPIキーや出力先フォルダなどを設定するダイアログ。 */
public class SettingsDialog extends JDialog {

    private final AppConfig config;
    private boolean saved = false;

    private JTextField magicHourKeyField;
    private JTextField geminiKeyField;
    private JTextField geminiModelField;
    private JComboBox<String> resolutionCombo;
    private JTextField outputDirField;

    public SettingsDialog(Frame owner, AppConfig config) {
        super(owner, "設定 - APIキーなど", true);
        this.config = config;
        buildUi();
    }

    private void buildUi() {
        JPanel root = new JPanel();
        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setBorder(BorderFactory.createEmptyBorder(20, 24, 16, 24));
        root.setBackground(Theme.CARD_BG);

        root.add(sectionLabel("MagicHour APIキー"));
        magicHourKeyField = new JTextField(config.magicHourKey());
        root.add(fieldWithHint(magicHourKeyField,
                "画像生成・動画生成に使用します。https://magichour.ai/developer?tab=api-keys で取得できます。"));
        root.add(Box.createVerticalStrut(14));

        root.add(sectionLabel("Gemini APIキー（任意・プロンプト提案機能に使用）"));
        geminiKeyField = new JTextField(config.geminiKey());
        root.add(fieldWithHint(geminiKeyField,
                "https://aistudio.google.com/apikey で取得できます。未設定でも画像・動画生成は利用できます。"));
        root.add(Box.createVerticalStrut(14));

        root.add(sectionLabel("Geminiモデル名"));
        geminiModelField = new JTextField(config.geminiModel());
        root.add(fieldWithHint(geminiModelField,
                "通常は変更不要です。将来モデル名が変わった場合はここを書き換えてください。"));
        root.add(Box.createVerticalStrut(14));

        root.add(sectionLabel("動画の解像度"));
        resolutionCombo = new JComboBox<>(new String[]{"サーバーのおまかせ", "480p", "720p", "1080p", "4k"});
        String current = config.videoResolution();
        if (current == null || current.isBlank()) {
            resolutionCombo.setSelectedIndex(0);
        } else {
            resolutionCombo.setSelectedItem(current);
        }
        resolutionCombo.setAlignmentX(Component.LEFT_ALIGNMENT);
        resolutionCombo.setMaximumSize(new Dimension(240, 30));
        root.add(resolutionCombo);
        root.add(Box.createVerticalStrut(14));

        root.add(sectionLabel("出力フォルダ"));
        outputDirField = new JTextField(config.outputDir());
        JPanel dirRow = new JPanel(new BorderLayout(6, 0));
        dirRow.setOpaque(false);
        dirRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        dirRow.setMaximumSize(new Dimension(560, 32));
        dirRow.add(outputDirField, BorderLayout.CENTER);
        JButton browse = Theme.smallButton("参照...");
        browse.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser(outputDirField.getText());
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                outputDirField.setText(chooser.getSelectedFile().getAbsolutePath());
            }
        });
        dirRow.add(browse, BorderLayout.EAST);
        root.add(dirRow);

        JScrollPane scroll = new JScrollPane(root);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        add(scroll, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        JButton cancel = Theme.secondaryButton("キャンセル");
        JButton save = Theme.primaryButton("保存");
        cancel.addActionListener(e -> dispose());
        save.addActionListener(e -> onSave());
        bottom.add(cancel);
        bottom.add(save);
        add(bottom, BorderLayout.SOUTH);

        setSize(560, 560);
        setLocationRelativeTo(getOwner());
    }

    private JLabel sectionLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.FONT_HEADER);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private JPanel fieldWithHint(JTextField field, String hint) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setMaximumSize(new Dimension(3000, 30));
        field.setFont(Theme.FONT_BASE);
        p.add(Box.createVerticalStrut(4));
        p.add(field);
        JLabel hintLabel = new JLabel(hint);
        hintLabel.setFont(Theme.FONT_SMALL);
        hintLabel.setForeground(Theme.SUBTEXT);
        hintLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(Box.createVerticalStrut(3));
        p.add(hintLabel);
        return p;
    }

    private void onSave() {
        config.set("magichour.api.key", magicHourKeyField.getText().trim());
        config.set("gemini.api.key", geminiKeyField.getText().trim());
        String model = geminiModelField.getText().trim();
        config.set("gemini.model", model.isEmpty() ? "gemini-2.5-flash" : model);
        String res = (String) resolutionCombo.getSelectedItem();
        config.set("video.resolution", (res == null || res.equals("サーバーのおまかせ")) ? "" : res);
        String outDir = outputDirField.getText().trim();
        if (!outDir.isEmpty()) config.set("output.dir", outDir);
        config.save();
        saved = true;
        dispose();
    }

    public boolean isSaved() {
        return saved;
    }
}
