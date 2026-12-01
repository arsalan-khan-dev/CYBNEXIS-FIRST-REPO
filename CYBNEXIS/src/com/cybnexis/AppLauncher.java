package com.cybnexis;

import com.cybnexis.integration.mode.BackendModeConfiguration;
import com.cybnexis.ui.MainFrame;
import com.cybnexis.ui.util.UITheme;

import javax.swing.*;
import java.util.logging.Logger;

public class AppLauncher {

    private static final Logger LOG = Logger.getLogger(AppLauncher.class.getName());

    private AppLauncher() {}

    public static void main(String[] args) {
        BackendModeConfiguration backendConfiguration;
        try {
            backendConfiguration = BackendModeConfiguration.load();
        } catch (RuntimeException ex) {
            showStartupError("Backend configuration could not be loaded. "
                    + "The central-only desktop was not started.");
            return;
        }
        if (!backendConfiguration.isCentralOnly()) {
            showStartupError("CYBNEXIS now requires CENTRAL mode. "
                    + "Set CYBNEXIS_BACKEND_MODE=CENTRAL and configure the central API "
                    + "and OIDC provider before signing in. The desktop will not connect "
                    + "directly to MariaDB or fall back to LEGACY mode.");
            return;
        }

        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ex) {
            LOG.warning("Could not set cross-platform look and feel.");
        }
        UITheme.apply();

        SwingUtilities.invokeLater(() -> {
            try {
                MainFrame frame = new MainFrame(backendConfiguration);
                frame.setVisible(true);
                LOG.info("CYBNEXIS central-only desktop started.");
            } catch (RuntimeException ex) {
                LOG.severe("CYBNEXIS desktop startup failed.");
                JOptionPane.showMessageDialog(null,
                        "CYBNEXIS could not start the central desktop. "
                                + "Check the central API and OIDC configuration.",
                        "Startup Error", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
        });
    }

    private static void showStartupError(String message) {
        SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null, message,
                "Central Configuration Required", JOptionPane.ERROR_MESSAGE));
    }

}
