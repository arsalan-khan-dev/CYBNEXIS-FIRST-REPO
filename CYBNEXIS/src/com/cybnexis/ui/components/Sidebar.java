package com.cybnexis.ui.components;

import com.cybnexis.config.AppSession;
import com.cybnexis.ui.util.UITheme;
import com.cybnexis.ui.util.UIIcons;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Left navigation sidebar with icon + label menu items.
 * Admin-only items are hidden from analyst role.
 */
public class Sidebar extends JPanel {

    public static final String NAV_DASHBOARD   = "Dashboard";
    public static final String NAV_NETWORK     = "Network Monitor";
    public static final String NAV_ALERTS      = "Alerts";
    public static final String NAV_INCIDENTS   = "Incidents";
    public static final String NAV_THREAT      = "Threat Intel";
    public static final String NAV_GRAPH       = "Graph Analysis";
    public static final String NAV_FORENSICS   = "Forensics";
    public static final String NAV_AUDIT       = "Audit Log";
    public static final String NAV_REPORTS     = "Reports";
    public static final String NAV_BLOCKLIST   = "Blocklist";     // admin
    public static final String NAV_ADMIN       = "Administration"; // admin

    private static final NavEntry[] ALL_ITEMS = {
        new NavEntry(UIIcons.Name.DASHBOARD, NAV_DASHBOARD),
        new NavEntry(UIIcons.Name.NETWORK, NAV_NETWORK),
        new NavEntry(UIIcons.Name.ALERT, NAV_ALERTS),
        new NavEntry(UIIcons.Name.INCIDENT, NAV_INCIDENTS),
        new NavEntry(UIIcons.Name.SHIELD, NAV_THREAT),
        new NavEntry(UIIcons.Name.GRAPH, NAV_GRAPH),
        new NavEntry(UIIcons.Name.FILE, NAV_FORENSICS),
        new NavEntry(UIIcons.Name.BLOCK, NAV_BLOCKLIST),
        new NavEntry(UIIcons.Name.SETTINGS, NAV_ADMIN)
    };

    private static final NavEntry[] CENTRAL_ITEMS = {
        new NavEntry(UIIcons.Name.DASHBOARD, NAV_DASHBOARD),
        new NavEntry(UIIcons.Name.NETWORK, NAV_NETWORK),
        new NavEntry(UIIcons.Name.ALERT, NAV_ALERTS),
        new NavEntry(UIIcons.Name.INCIDENT, NAV_INCIDENTS),
        new NavEntry(UIIcons.Name.FILE, NAV_FORENSICS),
        new NavEntry(UIIcons.Name.GRAPH, NAV_GRAPH),
        new NavEntry(UIIcons.Name.SETTINGS, NAV_AUDIT),
        new NavEntry(UIIcons.Name.FILE, NAV_REPORTS)
    };

    private record NavEntry(UIIcons.Name icon, String label) {}

    private final List<NavItem> items = new ArrayList<>();
    private final boolean centralOnly;
    private String selected = NAV_DASHBOARD;
    private Consumer<String> onSelect;

    public Sidebar() {
        this(false);
    }

    public Sidebar(boolean centralOnly) {
        this.centralOnly = centralOnly;
        setPreferredSize(new Dimension(UITheme.SIDEBAR_W, 0));
        setMinimumSize(new Dimension(UITheme.SIDEBAR_W, 400));
        setBackground(UITheme.BG_SIDEBAR);
        setLayout(new BorderLayout());

        JPanel top = buildTop();
        JPanel nav = buildNav();
        JPanel bottom = buildBottom();

        add(top,    BorderLayout.NORTH);
        add(nav,    BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
    }

    private JPanel buildTop() {
        JPanel p = new JPanel(new GridLayout(2, 1));
        p.setBackground(UITheme.BG_SIDEBAR);
        p.setBorder(new EmptyBorder(UITheme.PAD_LG, UITheme.PAD_MD, UITheme.PAD_LG, UITheme.PAD_MD));

        JLabel brand = new JLabel("CYBNEXIS");
        brand.setIcon(UIIcons.of(UIIcons.Name.SHIELD, UITheme.ACCENT_CYAN, 24));
        brand.setIconTextGap(10);
        brand.setFont(new Font("Segoe UI", Font.BOLD, 19));
        brand.setForeground(UITheme.ACCENT_CYAN);

        JLabel user = new JLabel(getUserLabel());
        user.setFont(UITheme.FONT_SMALL);
        user.setForeground(UITheme.TEXT_MUTED);

        p.add(brand);
        p.add(user);
        return p;
    }

    private JPanel buildNav() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(UITheme.BG_SIDEBAR);
        p.setBorder(new EmptyBorder(UITheme.PAD_SM, 0, 0, 0));

        boolean isAdmin = AppSession.getInstance().isAdmin();

        NavEntry[] visibleItems = centralOnly ? CENTRAL_ITEMS : ALL_ITEMS;
        for (NavEntry item : visibleItems) {
            String label = item.label();
            boolean adminOnly = label.equals(NAV_BLOCKLIST) || label.equals(NAV_ADMIN);
            if (!centralOnly && adminOnly && !isAdmin) continue;

            NavItem nav = new NavItem(item.icon(), label);
            nav.addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    selectItem(label);
                }
            });
            items.add(nav);
            p.add(nav);
        }

        return p;
    }

    private JPanel buildBottom() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(UITheme.BG_SIDEBAR);
        p.setBorder(new EmptyBorder(UITheme.PAD_SM, UITheme.PAD_MD, UITheme.PAD_MD, UITheme.PAD_MD));

        JLabel version = new JLabel("v1.0  |  Educational Prototype");
        version.setFont(UITheme.FONT_SMALL);
        version.setForeground(UITheme.TEXT_MUTED);
        p.add(version, BorderLayout.SOUTH);
        return p;
    }

    private String getUserLabel() {
        if (centralOnly) return "Central backend";
        var user = AppSession.getInstance().getCurrentUser();
        if (user == null) return "Not logged in";
        return user.getUsername() + " · " + user.getRole().name();
    }

    private void selectItem(String label) {
        selected = label;
        for (NavItem item : items) item.setSelected(item.label.equals(label));
        if (onSelect != null) onSelect.accept(label);
        repaint();
    }

    public void setOnSelect(Consumer<String> handler) { this.onSelect = handler; }

    public void select(String label) { selectItem(label); }

    // ── NavItem ───────────────────────────────────────────────
    private static class NavItem extends JPanel {
        final String label;
        private boolean isSelected = false;
        private final JLabel iconLabel;
        private final UIIcons.Name iconName;

        NavItem(UIIcons.Name icon, String label) {
            this.label = label;
            this.iconName = icon;
            setLayout(new BorderLayout(12, 0));
            setBackground(UITheme.BG_SIDEBAR);
            setBorder(new EmptyBorder(0, 16, 0, 14));
            setMaximumSize(new Dimension(UITheme.SIDEBAR_W, 50));
            setPreferredSize(new Dimension(UITheme.SIDEBAR_W, 50));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            iconLabel = new JLabel(UIIcons.of(icon, UITheme.TEXT_MUTED, 19));

            JLabel textLbl = new JLabel(label);
            textLbl.setFont(UITheme.FONT_BODY);
            textLbl.setForeground(UITheme.TEXT_SECONDARY);

            add(iconLabel, BorderLayout.WEST);
            add(textLbl, BorderLayout.CENTER);

            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) {
                    if (!isSelected) setBackground(UITheme.BG_HOVER);
                }
                @Override public void mouseExited(MouseEvent e) {
                    if (!isSelected) setBackground(UITheme.BG_SIDEBAR);
                }
            });
        }

        void setSelected(boolean selected) {
            this.isSelected = selected;
            setBackground(selected ? UITheme.BG_SECONDARY : UITheme.BG_SIDEBAR);
            setBorder(selected
                ? BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 3, 0, 0, UITheme.ACCENT_CYAN),
                    new EmptyBorder(0, 13, 0, 14))
                : new EmptyBorder(0, 16, 0, 14));
            iconLabel.setIcon(UIIcons.of(iconName,
                selected ? UITheme.ACCENT_CYAN : UITheme.TEXT_MUTED, 19));
            // Update child label colors
            for (Component c : getComponents()) {
                if (c instanceof JLabel) {
                    ((JLabel) c).setForeground(selected ? UITheme.ACCENT_CYAN : UITheme.TEXT_SECONDARY);
                }
            }
        }
    }
}
