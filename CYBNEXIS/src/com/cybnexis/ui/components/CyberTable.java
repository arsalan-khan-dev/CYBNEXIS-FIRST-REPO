package com.cybnexis.ui.components;

import com.cybnexis.ui.util.UITheme;

import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;

/**
 * Styled dark-theme JTable with alternating row colours and
 * custom severity column rendering.
 */
public class CyberTable extends JTable {

    public CyberTable(TableModel model) {
        super(model);
        applyStyle();
    }

    public CyberTable() {
        super();
        applyStyle();
    }

    private void applyStyle() {
        setBackground(UITheme.BG_SECONDARY);
        setForeground(UITheme.TEXT_PRIMARY);
        setFont(UITheme.FONT_BODY);
        setGridColor(UITheme.BORDER_COLOR);
        setRowHeight(38);
        setSelectionBackground(UITheme.ACCENT_BLUE);
        setSelectionForeground(Color.WHITE);
        setShowVerticalLines(false);
        setShowHorizontalLines(true);
        setFillsViewportHeight(true);
        setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        setIntercellSpacing(new Dimension(0, 1));

        // Header styling
        JTableHeader header = getTableHeader();
        header.setBackground(UITheme.BG_CARD);
        header.setForeground(UITheme.TEXT_SECONDARY);
        header.setFont(UITheme.FONT_SUBHEADING);
        header.setReorderingAllowed(false);
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, 40));
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, UITheme.BORDER_COLOR));

        // Alternating row renderer
        setDefaultRenderer(Object.class, new AlternatingRowRenderer());
    }

    // ── Alternating row renderer ──────────────────────────────
    public static class AlternatingRowRenderer extends DefaultTableCellRenderer {
        private static final Color ROW_ALT = new Color(0x19, 0x22, 0x37);

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            setFont(UITheme.FONT_BODY);
            setBorder(new javax.swing.border.EmptyBorder(0, 8, 0, 8));

            if (isSelected) {
                setBackground(UITheme.ACCENT_BLUE);
                setForeground(Color.WHITE);
            } else {
                setBackground(row % 2 == 0 ? UITheme.BG_SECONDARY : ROW_ALT);
                setForeground(UITheme.TEXT_PRIMARY);
            }
            return this;
        }
    }

    // ── Severity column renderer ──────────────────────────────
    public static class SeverityRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            if (value != null) {
                String sev = value.toString().toUpperCase();
                setForeground(UITheme.severityColor(sev));
                setText(value.toString());
                setFont(UITheme.FONT_SUBHEADING);
            }
            if (!isSelected) setBackground(row % 2 == 0 ? UITheme.BG_SECONDARY : new Color(0x19, 0x22, 0x37));
            else setBackground(UITheme.ACCENT_BLUE);
            setBorder(new javax.swing.border.EmptyBorder(0, 8, 0, 8));
            return this;
        }
    }

    // ── Wrapped in a scroll pane ──────────────────────────────
    public JScrollPane inScrollPane() {
        JScrollPane sp = new JScrollPane(this);
        sp.setBackground(UITheme.BG_SECONDARY);
        sp.getViewport().setBackground(UITheme.BG_SECONDARY);
        sp.setBorder(BorderFactory.createLineBorder(UITheme.BORDER_COLOR));
        return sp;
    }
}
