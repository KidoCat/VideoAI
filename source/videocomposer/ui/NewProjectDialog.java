package videocomposer.ui;

import videocomposer.model.Project;
import videocomposer.model.Scene;

import javax.swing.*;
import java.awt.*;

/** 新規プロジェクト作成ダイアログ。全体の尺とパート数から均等にパートを自動生成する。 */
public class NewProjectDialog extends JDialog {

    private Project result;

    private final JTextField titleField = new JTextField("新しい動画プロジェクト");
    private final JSpinner totalSecondsSpinner = new JSpinner(new SpinnerNumberModel(15, 3, 120, 1));
    private final JSpinner partCountSpinner = new JSpinner(new SpinnerNumberModel(3, 1, 12, 1));
    private final JComboBox<String> aspectCombo = new JComboBox<>(new String[]{"16:9（横動画）", "9:16（縦動画・ショート）", "1:1（正方形）"});

    public NewProjectDialog(Frame owner) {
        super(owner, "新規プロジェクト作成", true);
        buildUi();
    }

    private void buildUi() {
        JPanel root = new JPanel();
        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setBorder(BorderFactory.createEmptyBorder(22, 26, 10, 26));
        root.setBackground(Theme.CARD_BG);

        root.add(label("プロジェクト名"));
        titleField.setAlignmentX(Component.LEFT_ALIGNMENT);
        titleField.setMaximumSize(new Dimension(3000, 30));
        titleField.setFont(Theme.FONT_BASE);
        root.add(titleField);
        root.add(Box.createVerticalStrut(16));

        root.add(label("画面の向き"));
        aspectCombo.setAlignmentX(Component.LEFT_ALIGNMENT);
        aspectCombo.setMaximumSize(new Dimension(3000, 30));
        root.add(aspectCombo);
        root.add(Box.createVerticalStrut(16));

        JPanel row = new JPanel(new GridLayout(1, 2, 20, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(3000, 60));

        JPanel col1 = new JPanel();
        col1.setLayout(new BoxLayout(col1, BoxLayout.Y_AXIS));
        col1.setOpaque(false);
        col1.add(label("動画全体の長さ（秒）"));
        totalSecondsSpinner.setAlignmentX(Component.LEFT_ALIGNMENT);
        totalSecondsSpinner.setMaximumSize(new Dimension(120, 30));
        col1.add(totalSecondsSpinner);
        row.add(col1);

        JPanel col2 = new JPanel();
        col2.setLayout(new BoxLayout(col2, BoxLayout.Y_AXIS));
        col2.setOpaque(false);
        col2.add(label("パート数（シーン数）"));
        partCountSpinner.setAlignmentX(Component.LEFT_ALIGNMENT);
        partCountSpinner.setMaximumSize(new Dimension(120, 30));
        col2.add(partCountSpinner);
        row.add(col2);

        root.add(row);
        root.add(Box.createVerticalStrut(8));

        JLabel hint = new JLabel("<html><span style='color:#767C8C;font-size:90%'>"
                + "例: 15秒の動画なら「3パート × 5秒」がおすすめです。<br>"
                + "パートごとに画像を作り、そこから動画パーツを生成して最後に自動でつなげます。</span></html>");
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(hint);

        add(root, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        JButton cancel = Theme.secondaryButton("キャンセル");
        JButton create = Theme.primaryButton("作成する");
        cancel.addActionListener(e -> dispose());
        create.addActionListener(e -> onCreate());
        bottom.add(cancel);
        bottom.add(create);
        add(bottom, BorderLayout.SOUTH);

        setSize(480, 400);
        setLocationRelativeTo(getOwner());
    }

    private JLabel label(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.FONT_HEADER);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private void onCreate() {
        String title = titleField.getText().trim();
        if (title.isEmpty()) title = "無題プロジェクト";
        int totalSeconds = (Integer) totalSecondsSpinner.getValue();
        int partCount = (Integer) partCountSpinner.getValue();

        String aspectLabel = (String) aspectCombo.getSelectedItem();
        String aspect = "16:9";
        if (aspectLabel != null) {
            if (aspectLabel.startsWith("9:16")) aspect = "9:16";
            else if (aspectLabel.startsWith("1:1")) aspect = "1:1";
        }

        Project project = new Project();
        project.title = title;
        project.aspectRatio = aspect;

        double perPart = Math.max(1.0, Math.round(((double) totalSeconds / partCount) * 10.0) / 10.0);
        for (int i = 0; i < partCount; i++) {
            Scene sc = new Scene();
            sc.durationSeconds = perPart;
            project.scenes.add(sc);
        }
        this.result = project;
        dispose();
    }

    public Project getResult() {
        return result;
    }
}
