package videocomposer.ui;

import javax.swing.*;
import java.awt.*;

/** 動画生成など、時間のかかる処理の進捗状況を表示するモーダルダイアログ。 */
public class ProgressDialog extends JDialog {

    private final JLabel statusLabel = new JLabel("準備中...");
    private final JProgressBar progressBar = new JProgressBar();
    private volatile boolean cancelRequested = false;

    public ProgressDialog(Frame owner, String title) {
        super(owner, title, true);
        setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
        JPanel panel = new JPanel(new BorderLayout(10, 14));
        panel.setBorder(BorderFactory.createEmptyBorder(24, 28, 20, 28));
        panel.setBackground(Theme.CARD_BG);

        statusLabel.setFont(Theme.FONT_BASE);
        progressBar.setIndeterminate(true);
        progressBar.setPreferredSize(new Dimension(380, 18));

        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);
        top.add(statusLabel, BorderLayout.NORTH);
        top.add(progressBar, BorderLayout.SOUTH);
        panel.add(top, BorderLayout.CENTER);

        JButton cancelBtn = Theme.secondaryButton("キャンセル");
        cancelBtn.addActionListener(e -> {
            cancelRequested = true;
            cancelBtn.setEnabled(false);
            statusLabel.setText("キャンセルしています…（現在の通信が終わるまでお待ちください）");
        });
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.setOpaque(false);
        bottom.add(cancelBtn);
        panel.add(bottom, BorderLayout.SOUTH);

        setContentPane(panel);
        pack();
        setSize(Math.max(getWidth(), 440), getHeight());
        setLocationRelativeTo(owner);
        setResizable(false);
    }

    public void setStatus(String text) {
        SwingUtilities.invokeLater(() -> statusLabel.setText(text));
    }

    public boolean isCancelRequested() {
        return cancelRequested;
    }

    public void closeDialog() {
        SwingUtilities.invokeLater(this::dispose);
    }
}
