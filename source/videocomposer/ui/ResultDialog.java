package videocomposer.ui;

import videocomposer.net.QrCodeUtil;
import videocomposer.service.LocalFileServer;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.file.Path;
import java.util.List;

/** 動画（結合済み、または個別クリップ）の再生・共有を行う結果ダイアログ。 */
public class ResultDialog extends JDialog {

    private final LocalFileServer fileServer = new LocalFileServer();

    public ResultDialog(Frame owner, String heading, List<Path> videoFiles, boolean isCombined) {
        super(owner, "生成結果", false);
        setLayout(new BorderLayout(0, 12));
        ((JPanel) getContentPane()).setBorder(BorderFactory.createEmptyBorder(20, 22, 18, 22));
        getContentPane().setBackground(Theme.CARD_BG);

        JLabel title = new JLabel(heading);
        title.setFont(Theme.FONT_TITLE);
        add(title, BorderLayout.NORTH);

        JPanel listPanel = new JPanel();
        listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS));
        listPanel.setOpaque(false);

        if (!isCombined) {
            JLabel note = new JLabel("<html>ffmpegが見つからなかったため自動結合できませんでした。<br>各パートの動画クリップを個別にご利用ください。</html>");
            note.setFont(Theme.FONT_SMALL);
            note.setForeground(Theme.SUBTEXT);
            listPanel.add(note);
            listPanel.add(Box.createVerticalStrut(10));
        }

        int i = 1;
        for (Path video : videoFiles) {
            listPanel.add(buildVideoRow(isCombined ? "完成動画" : ("パート " + i), video));
            listPanel.add(Box.createVerticalStrut(8));
            i++;
        }

        JScrollPane scroll = new JScrollPane(listPanel);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setPreferredSize(new Dimension(560, 320));
        add(scroll, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.setOpaque(false);
        JButton close = Theme.secondaryButton("閉じる");
        close.addActionListener(e -> {
            fileServer.stop();
            dispose();
        });
        bottom.add(close);
        add(bottom, BorderLayout.SOUTH);

        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) { fileServer.stop(); }
        });

        pack();
        setSize(620, 480);
        setLocationRelativeTo(owner);
    }

    private JPanel buildVideoRow(String label, Path video) {
        JPanel row = Theme.card();
        row.setLayout(new BorderLayout(12, 0));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90));

        JLabel nameLabel = new JLabel("<html><b>" + label + "</b><br><span style='color:#767C8C;font-size:90%'>"
                + video.getFileName() + "</span></html>");
        nameLabel.setFont(Theme.FONT_BASE);
        row.add(nameLabel, BorderLayout.WEST);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        actions.setOpaque(false);

        JButton playBtn = Theme.secondaryButton("▶ 再生");
        playBtn.addActionListener(e -> openWithSystemPlayer(video));
        actions.add(playBtn);

        JButton folderBtn = Theme.secondaryButton("フォルダを開く");
        folderBtn.addActionListener(e -> revealInFolder(video));
        actions.add(folderBtn);

        JButton qrBtn = Theme.secondaryButton("スマホへ転送(QR)");
        qrBtn.addActionListener(e -> showQrForFile(video));
        actions.add(qrBtn);

        row.add(actions, BorderLayout.EAST);
        return row;
    }

    private void openWithSystemPlayer(Path video) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(video.toFile());
            } else {
                JOptionPane.showMessageDialog(this, "この環境では自動再生に対応していません。フォルダを開いて手動で再生してください。");
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "再生できませんでした: " + ex.getMessage(),
                    "エラー", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void revealInFolder(Path video) {
        try {
            File dir = video.toAbsolutePath().getParent().toFile();
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(dir);
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "フォルダを開けませんでした: " + ex.getMessage(),
                    "エラー", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void showQrForFile(Path video) {
        JDialog qrDialog = new JDialog(this, "スマホでスキャンしてダウンロード", true);
        qrDialog.setLayout(new BorderLayout(10, 10));
        JPanel content = new JPanel(new BorderLayout(10, 10));
        content.setBorder(BorderFactory.createEmptyBorder(20, 20, 16, 20));
        content.setBackground(Theme.CARD_BG);

        JLabel statusLabel = new JLabel("準備中...", SwingConstants.CENTER);
        statusLabel.setFont(Theme.FONT_BASE);
        content.add(statusLabel, BorderLayout.CENTER);
        qrDialog.setContentPane(content);
        qrDialog.setSize(360, 420);
        qrDialog.setLocationRelativeTo(this);

        SwingWorker<ImageIcon, Void> worker = new SwingWorker<>() {
            String urlText;
            String errorText;

            @Override
            protected ImageIcon doInBackground() {
                try {
                    if (!fileServer.isRunning()) {
                        fileServer.start(video.toAbsolutePath().getParent());
                    }
                    urlText = fileServer.urlFor(video.getFileName().toString());
                    byte[] png = QrCodeUtil.fetchQrPng(urlText, 260);
                    BufferedImage img = ImageIO.read(new ByteArrayInputStream(png));
                    return img != null ? new ImageIcon(img) : null;
                } catch (Exception ex) {
                    errorText = ex.getMessage();
                    return null;
                }
            }

            @Override
            protected void done() {
                content.removeAll();
                if (errorText != null) {
                    JLabel err = new JLabel("<html>QRコードを表示できませんでした。<br>同じWi-Fiに接続されているか確認するか、<br>「フォルダを開く」から直接転送してください。<br><span style='color:#999'>(" + errorText + ")</span></html>", SwingConstants.CENTER);
                    err.setFont(Theme.FONT_SMALL);
                    content.add(err, BorderLayout.CENTER);
                } else {
                    ImageIcon icon;
                    try {
                        icon = get();
                    } catch (Exception ex) {
                        icon = null;
                    }
                    JLabel imgLabel = new JLabel(icon, SwingConstants.CENTER);
                    content.add(imgLabel, BorderLayout.CENTER);
                    JLabel urlLabel = new JLabel("<html><center>同じWi-Fi内のスマホのカメラで<br>読み取ってください<br><span style='font-size:85%;color:#767C8C'>" + urlText + "</span></center></html>", SwingConstants.CENTER);
                    urlLabel.setFont(Theme.FONT_SMALL);
                    content.add(urlLabel, BorderLayout.SOUTH);
                }
                content.revalidate();
                content.repaint();
            }
        };
        worker.execute();

        qrDialog.setVisible(true);
    }
}
