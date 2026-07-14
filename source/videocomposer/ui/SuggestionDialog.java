package videocomposer.ui;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/** AI（Gemini）が提案したプロンプト候補を一覧表示し、選んだものを採用できるダイアログ。 */
public class SuggestionDialog extends JDialog {

    private String adopted; // 採用された提案。キャンセル時はnull

    public SuggestionDialog(Frame owner, String rawSuggestionText) {
        super(owner, "AIからの提案", true);
        setLayout(new BorderLayout(0, 12));
        ((JPanel) getContentPane()).setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));
        getContentPane().setBackground(Theme.CARD_BG);

        JLabel title = new JLabel("気に入った案があれば「これを採用」を押してください");
        title.setFont(Theme.FONT_HEADER);
        add(title, BorderLayout.NORTH);

        DefaultListModel<String> model = new DefaultListModel<>();
        for (String line : splitSuggestions(rawSuggestionText)) {
            model.addElement(line);
        }
        JList<String> list = new JList<>(model);
        list.setFont(Theme.FONT_BASE);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setFixedCellHeight(-1);
        list.setCellRenderer(new WrappingCellRenderer());
        if (!model.isEmpty()) list.setSelectedIndex(0);

        JScrollPane scroll = new JScrollPane(list);
        scroll.setPreferredSize(new Dimension(480, 220));
        add(scroll, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        JButton close = Theme.secondaryButton("閉じる");
        JButton adopt = Theme.primaryButton("これを採用");
        close.addActionListener(e -> dispose());
        adopt.addActionListener(e -> {
            String sel = list.getSelectedValue();
            if (sel != null) {
                adopted = sel;
                dispose();
            }
        });
        buttons.add(close);
        buttons.add(adopt);
        add(buttons, BorderLayout.SOUTH);

        pack();
        setSize(520, 340);
        setLocationRelativeTo(owner);
    }

    public String getAdoptedSuggestion() {
        return adopted;
    }

    private static List<String> splitSuggestions(String raw) {
        List<String> out = new ArrayList<>();
        if (raw == null) return out;
        for (String line : raw.split("\\r?\\n")) {
            String cleaned = line.strip().replaceFirst("^[-*・\\d.)、\\s]+", "").strip();
            if (!cleaned.isEmpty()) out.add(cleaned);
        }
        if (out.isEmpty() && !raw.isBlank()) out.add(raw.strip());
        return out;
    }

    private static class WrappingCellRenderer extends JTextArea implements ListCellRenderer<String> {
        WrappingCellRenderer() {
            setLineWrap(true);
            setWrapStyleWord(true);
            setFont(Theme.FONT_BASE);
            setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends String> list, String value, int index,
                                                        boolean isSelected, boolean cellHasFocus) {
            setText(value);
            setBackground(isSelected ? new Color(0xE7ECFF) : Color.WHITE);
            setForeground(Theme.TEXT);
            int width = list.getWidth() > 0 ? list.getWidth() - 20 : 440;
            setSize(width, Short.MAX_VALUE);
            return this;
        }
    }
}
