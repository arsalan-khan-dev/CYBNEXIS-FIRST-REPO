package com.cybnexis.ui;

import com.cybnexis.ui.components.Sidebar;
import com.cybnexis.ui.panels.*;
import com.cybnexis.ui.util.UITheme;
import com.cybnexis.ui.util.UIIcons;
import com.cybnexis.integration.CentralApiProperties;
import com.cybnexis.integration.CentralApiClient;
import com.cybnexis.integration.auth.OidcAuthorizationClient;
import com.cybnexis.integration.auth.OidcAccessTokenProvider;
import com.cybnexis.integration.auth.OidcDesktopProperties;
import com.cybnexis.integration.auth.OidcSession;
import com.cybnexis.integration.incident.CentralIncidentService;
import com.cybnexis.integration.alert.CentralAlertService;
import com.cybnexis.integration.event.CentralEventService;
import com.cybnexis.integration.audit.CentralAuditService;
import com.cybnexis.integration.mode.BackendModeConfiguration;
import com.cybnexis.integration.mode.BackendModeRouter;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.concurrent.ExecutionException;
import java.util.logging.Logger;

public class MainFrame extends JFrame {

    private static final Logger LOG = Logger.getLogger(MainFrame.class.getName());

    private final OidcSession centralOidcSession;
    private final OidcDesktopProperties desktopOidcProperties;
    private final OidcAuthorizationClient oidcAuthorizationClient;
    private final OidcAccessTokenProvider oidcAccessTokenProvider;
    private final CentralIncidentService centralIncidentService;
    private final CentralAlertService centralAlertService;
    private final CentralEventService centralEventService;
    private final CentralAuditService centralAuditService;
    private final BackendModeRouter backendModeRouter;
    private JLabel backendModeLabel;
    private JLabel identityLabel;
    private JButton centralAuthButton;
    private SwingWorker<OidcSession, Void> centralLoginWorker;

    private final Sidebar    sidebar;
    private final JPanel     contentArea;
    private final CardLayout cardLayout = new CardLayout();

    private DashboardPanel      dashboardPanel;
    private NetworkMonitorPanel networkPanel;
    private AlertsPanel         alertsPanel;
    private IncidentsPanel      incidentsPanel;
    private AdminPanel          auditPanel;
    private ForensicsPanel      forensicsPanel;
    private GraphAnalysisPanel  graphPanel;
    private ReportsPanel        reportsPanel;

    public MainFrame(BackendModeConfiguration backendConfiguration) {
        super("CYBNEXIS — Advanced Security Monitoring System");

        if (backendConfiguration == null
                || !backendConfiguration.isCentralOnly()) {
            throw new IllegalArgumentException(
                    "A valid CENTRAL configuration is required for central-only startup.");
        }
        centralOidcSession = new OidcSession();
        desktopOidcProperties = loadDesktopOidcProperties();
        oidcAuthorizationClient = desktopOidcProperties != null
                && desktopOidcProperties.enabled()
                ? new OidcAuthorizationClient(desktopOidcProperties) : null;
        oidcAccessTokenProvider = oidcAuthorizationClient == null ? null
                : new OidcAccessTokenProvider(
                        centralOidcSession, oidcAuthorizationClient);

        backendModeRouter = createBackendModeRouter(backendConfiguration);
        centralIncidentService = centralIncidentServiceIfConfigured();
        centralAlertService = centralAlertServiceIfConfigured();
        centralEventService = centralEventServiceIfConfigured();
        centralAuditService = centralAuditServiceIfConfigured();

        sidebar = new Sidebar(true);
        contentArea = new JPanel(cardLayout);
        contentArea.setBackground(UITheme.BG_PRIMARY);

        setupWindow();
        buildPanels();
        wireSidebar();
        verifyBackendModeAtStartup();

        sidebar.select(Sidebar.NAV_DASHBOARD);
        cardLayout.show(contentArea, Sidebar.NAV_DASHBOARD);
    }

    private CentralIncidentService centralIncidentServiceIfConfigured() {
        try {
            CentralApiProperties apiProperties = CentralApiProperties.load();
            if (!backendModeRouter.isCentralRequested()
                    || !apiProperties.isEnabled()
                    || desktopOidcProperties == null
                    || !desktopOidcProperties.enabled()) {
                return null;
            }
            return new CentralIncidentService(
                    new CentralApiClient(apiProperties),
                    oidcAccessTokenProvider);
        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(null,
                    "Central incident integration could not be configured safely. "
                            + "CENTRAL remains selected; operations fail closed.",
                    "Central Integration Unavailable",
                    JOptionPane.WARNING_MESSAGE);
            return null;
        }
    }

    private CentralAlertService centralAlertServiceIfConfigured() {
        try {
            CentralApiProperties apiProperties = CentralApiProperties.load();
            if (!backendModeRouter.isCentralRequested()
                    || !apiProperties.isEnabled()
                    || desktopOidcProperties == null
                    || !desktopOidcProperties.enabled()) {
                return null;
            }
            return new CentralAlertService(
                    new CentralApiClient(apiProperties),
                    oidcAccessTokenProvider);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private BackendModeRouter createBackendModeRouter(
            BackendModeConfiguration modeConfiguration) {
        CentralApiProperties apiProperties = null;
        try {
            apiProperties = CentralApiProperties.load();
        } catch (RuntimeException ex) {
            apiProperties = null;
        }

        try {
            CentralApiClient apiClient =
                    apiProperties != null && apiProperties.isEnabled()
                            ? new CentralApiClient(apiProperties) : null;
            return new BackendModeRouter(
                    modeConfiguration,
                    apiClient,
                    desktopOidcProperties,
                    centralOidcSession);
        } catch (RuntimeException ex) {
            return new BackendModeRouter(
                    modeConfiguration,
                    null,
                    null,
                    centralOidcSession);
        }
    }

    private CentralEventService centralEventServiceIfConfigured() {
        try {
            CentralApiProperties apiProperties = CentralApiProperties.load();
            if (!backendModeRouter.isCentralRequested()
                    || !apiProperties.isEnabled()
                    || desktopOidcProperties == null
                    || !desktopOidcProperties.enabled()) {
                return null;
            }

            return new CentralEventService(
                    new CentralApiClient(apiProperties),
                    oidcAccessTokenProvider);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private CentralAuditService centralAuditServiceIfConfigured() {
        try {
            CentralApiProperties apiProperties = CentralApiProperties.load();
            if (!backendModeRouter.isCentralRequested()
                    || !apiProperties.isEnabled()
                    || desktopOidcProperties == null
                    || !desktopOidcProperties.enabled()) {
                return null;
            }
            return new CentralAuditService(
                    new CentralApiClient(apiProperties),
                    oidcAccessTokenProvider);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private void verifyBackendModeAtStartup() {
        new SwingWorker<Void, Void>() {
            private String resultReason;
            @Override
            protected Void doInBackground() {
                try {
                    backendModeRouter.verifyCentralStartup();
                    resultReason = backendModeRouter.getState().reason();
                } catch (com.cybnexis.integration.CentralApiException ex) {
                    resultReason = backendModeRouter.getState().reason();
                }
                return null;
            }
            @Override
            protected void done() {
                updateBackendStatus();
                if (resultReason != null
                        && !backendModeRouter.isCentralOperational()) {
                    JOptionPane.showMessageDialog(MainFrame.this,
                            resultReason,
                            "Central Mode Unavailable",
                            JOptionPane.WARNING_MESSAGE);
                }
            }
        }.execute();
    }

    private void setupWindow() {
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(1120, 700));
        setPreferredSize(new Dimension(1480, 920));

        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                int r = JOptionPane.showConfirmDialog(MainFrame.this,
                    "Sign out and exit CYBNEXIS?",
                    "Confirm Exit",
                    JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
                if (r == JOptionPane.YES_OPTION) {
                    centralOidcSession.clear();
                    dispose();
                    System.exit(0);
                }
            }
        });

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UITheme.BG_PRIMARY);
        root.add(sidebar,     BorderLayout.WEST);
        root.add(contentArea, BorderLayout.CENTER);
        root.add(buildStatusBar(), BorderLayout.SOUTH);

        setContentPane(root);
        pack();
        setLocationRelativeTo(null);
    }

    private JPanel buildStatusBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, UITheme.PAD_MD, 4));
        bar.setBackground(UITheme.BG_SIDEBAR);
        bar.setBorder(BorderFactory.createMatteBorder(1,0,0,0, UITheme.BORDER_COLOR));
        identityLabel = UITheme.label(
                "Central identity: Sign-in required",
                UITheme.FONT_SMALL, UITheme.TEXT_MUTED);
        JLabel noteLbl = UITheme.iconLabel(
            "Telemetry source and provenance are shown per central event",
            UITheme.FONT_SMALL, UITheme.SEV_MEDIUM, UIIcons.Name.ALERT);
        backendModeLabel = UITheme.label(
                "BACKEND: " + backendModeRouter.getStatusLabel(),
                UITheme.FONT_SMALL,
                UITheme.SEV_MEDIUM);
        bar.add(identityLabel);
        bar.add(Box.createHorizontalStrut(UITheme.PAD_XL));
        bar.add(backendModeLabel);
        if (backendModeRouter.isCentralRequested()) {
            centralAuthButton = UITheme.ghostButton(
                    "Sign in to Central", UIIcons.Name.KEY);
            centralAuthButton.setEnabled(oidcAuthorizationClient != null
                    && centralEventService != null);
            centralAuthButton.setToolTipText(
                    centralAuthButton.isEnabled()
                            ? "Sign in to the configured central service."
                            : "Configure approved OIDC desktop and central API settings.");
            centralAuthButton.addActionListener(event -> handleCentralAuthAction());
            bar.add(Box.createHorizontalStrut(UITheme.PAD_MD));
            bar.add(centralAuthButton);
        }
        bar.add(Box.createHorizontalStrut(UITheme.PAD_XL));
        bar.add(noteLbl);
        return bar;
    }

    private OidcDesktopProperties loadDesktopOidcProperties() {
        try {
            return OidcDesktopProperties.load();
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private void handleCentralAuthAction() {
        if (centralLoginWorker != null) {
            centralLoginWorker.cancel(true);
            return;
        }
        if (centralOidcSession.isAuthenticated()
                || centralOidcSession.getRefreshToken() != null) {
            String accessToken = centralOidcSession.getAccessToken();
            String refreshToken = centralOidcSession.getRefreshToken();
            centralOidcSession.clear();
            backendModeRouter.markCentralLoggedOut();
            clearCentralReadbackViews();
            updateBackendStatus();
            updateCentralAuthButton();
            if ((refreshToken != null || accessToken != null)
                    && oidcAuthorizationClient != null) {
                new SwingWorker<Boolean, Void>() {
                    @Override
                    protected Boolean doInBackground() throws Exception {
                        boolean centralCutoffConfirmed = false;
                        if (accessToken != null) {
                            try {
                                CentralApiProperties apiProperties =
                                        CentralApiProperties.load();
                                if (apiProperties.isEnabled()) {
                                    new CentralApiClient(apiProperties)
                                            .authenticatedPost(
                                                    "/api/v1/auth/logout", "{}",
                                                    accessToken);
                                    centralCutoffConfirmed = true;
                                }
                            } catch (Exception ex) {
                                LOG.warning("Central logout cutoff could not be confirmed.");
                            }
                        }
                        boolean providerRevocationConfirmed =
                                oidcAuthorizationClient.revokeRefreshToken(refreshToken);
                        return centralCutoffConfirmed && providerRevocationConfirmed;
                    }

                    @Override
                    protected void done() {
                        try {
                            if (!get()) showProviderLogoutWarning();
                        } catch (Exception ex) {
                            showProviderLogoutWarning();
                        }
                    }
                }.execute();
            }
            return;
        }
        if (oidcAuthorizationClient == null || centralEventService == null) {
            JOptionPane.showMessageDialog(this,
                    "Central sign-in is unavailable until approved OIDC and central API settings are configured.",
                    "Central Sign-in Unavailable",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        centralLoginWorker = new SwingWorker<>() {
            @Override
            protected OidcSession doInBackground() throws Exception {
                OidcSession authorized = oidcAuthorizationClient.authorize();
                if (isCancelled()) return authorized;
                centralOidcSession.replaceWith(authorized);
                backendModeRouter.verifyCentralStartup();
                return authorized;
            }

            @Override
            protected void done() {
                centralLoginWorker = null;
                if (isCancelled()) {
                    centralOidcSession.clear();
                    backendModeRouter.markCentralLoggedOut();
                    clearCentralReadbackViews();
                    updateBackendStatus();
                    updateCentralAuthButton();
                    return;
                }
                try {
                    get();
                    updateIdentityStatus();
                    updateBackendStatus();
                    updateCentralAuthButton();
                    networkPanel.refreshRecent();
                    alertsPanel.refreshCentralData();
                    refreshIncidentsPanel();
                    if (auditPanel != null) auditPanel.refreshCentralData();
                    if (forensicsPanel != null) forensicsPanel.refreshCentralData();
                    if (dashboardPanel != null) dashboardPanel.refreshCentralData();
                } catch (Exception ex) {
                    Throwable cause = ex instanceof ExecutionException
                            && ex.getCause() != null ? ex.getCause() : ex;
                    LOG.warning(
                            "Central sign-in failed: "
                                    + cause.getClass().getSimpleName() + ": "
                                    + safeFailureReason(cause));
                    centralOidcSession.clear();
                    backendModeRouter.markCentralLoggedOut();
                    clearCentralReadbackViews();
                    updateIdentityStatus();
                    updateBackendStatus();
                    updateCentralAuthButton();
                    JOptionPane.showMessageDialog(MainFrame.this,
                            "Central sign-in could not be completed: "
                                    + safeFailureReason(cause)
                                    + " Central workflows remain unavailable.",
                            "Central Sign-in Failed",
                            JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        updateCentralAuthButton();
        centralLoginWorker.execute();
    }

    private void updateBackendStatus() {
        if (backendModeLabel == null) return;
        backendModeLabel.setText("BACKEND: " + backendModeRouter.getStatusLabel());
        updateIdentityStatus();
        backendModeLabel.setForeground(backendModeRouter.isCentralOperational()
                ? UITheme.GREEN_OK : UITheme.SEV_MEDIUM);
    }

    private void updateIdentityStatus() {
        if (identityLabel == null) return;
        identityLabel.setText(centralOidcSession.isAuthenticated()
                ? "Central identity: Authenticated"
                : "Central identity: Sign-in required");
    }

    private void refreshIncidentsPanel() {
        if (incidentsPanel != null) incidentsPanel.refreshCentralData();
    }

    private void clearCentralReadbackViews() {
        if (dashboardPanel != null) dashboardPanel.clearCentralData();
        if (networkPanel != null) networkPanel.clearCentralData();
        if (alertsPanel != null) alertsPanel.clearCentralData();
        if (incidentsPanel != null) incidentsPanel.clearCentralData();
        if (auditPanel != null) auditPanel.clearCentralData();
        if (forensicsPanel != null) forensicsPanel.clearCentralData();
        if (graphPanel != null) graphPanel.clearCentralData();
    }

    private void updateCentralAuthButton() {
        if (centralAuthButton == null) return;
        if (centralLoginWorker != null) {
            centralAuthButton.setText("Cancel sign-in");
            centralAuthButton.setEnabled(true);
        } else if (centralOidcSession.isAuthenticated()
                || centralOidcSession.getRefreshToken() != null) {
            centralAuthButton.setText("Sign out of Central");
            centralAuthButton.setEnabled(true);
        } else {
            centralAuthButton.setText("Sign in to Central");
            centralAuthButton.setEnabled(oidcAuthorizationClient != null
                    && centralEventService != null);
        }
    }

    private void showProviderLogoutWarning() {
        JOptionPane.showMessageDialog(this,
                "You are signed out locally, but central access-token invalidation "
                        + "or provider refresh-token revocation could not be confirmed.",
                "Provider Sign-out Warning",
                JOptionPane.WARNING_MESSAGE);
    }

    private void buildPanels() {
        dashboardPanel = new DashboardPanel(null, null, null, backendModeRouter,
                centralEventService, centralAlertService, centralIncidentService);
        networkPanel   = new NetworkMonitorPanel(
                null, centralEventService, backendModeRouter);
        alertsPanel = new AlertsPanel(
                null, null, centralAlertService,
                centralEventService, centralIncidentService,
                backendModeRouter);
        incidentsPanel = new IncidentsPanel(
                null, centralIncidentService, centralAlertService,
                backendModeRouter);
        auditPanel = new AdminPanel(null, null, centralAuditService,
                backendModeRouter);
        forensicsPanel = new ForensicsPanel(
                centralEventService, backendModeRouter);
        graphPanel = new GraphAnalysisPanel(
                centralEventService, backendModeRouter);
        reportsPanel = new ReportsPanel(
                centralAlertService, centralIncidentService,
                centralEventService, backendModeRouter);

        contentArea.add(dashboardPanel, Sidebar.NAV_DASHBOARD);
        contentArea.add(networkPanel, Sidebar.NAV_NETWORK);
        contentArea.add(alertsPanel, Sidebar.NAV_ALERTS);
        contentArea.add(incidentsPanel, Sidebar.NAV_INCIDENTS);
        contentArea.add(forensicsPanel, Sidebar.NAV_FORENSICS);
        contentArea.add(graphPanel, Sidebar.NAV_GRAPH);
        contentArea.add(auditPanel, Sidebar.NAV_AUDIT);
        contentArea.add(reportsPanel, Sidebar.NAV_REPORTS);
    }

    private void wireSidebar() {
        sidebar.setOnSelect(panelName -> cardLayout.show(contentArea, panelName));
    }

    private static String safeFailureReason(Throwable cause) {
        if (cause == null) return "Authentication handshake failed.";
        Throwable current = cause;
        while (current != null) {
            if (current instanceof javax.net.ssl.SSLHandshakeException) {
                return "OIDC HTTPS certificate trust verification failed.";
            }
            if (current instanceof java.net.ConnectException) {
                return "Configured OIDC identity provider could not be reached.";
            }
            current = current.getCause();
        }
        if (cause instanceof java.net.http.HttpTimeoutException
                || cause instanceof java.net.SocketTimeoutException) {
            return "The identity provider did not respond before the timeout.";
        }
        return "Authentication handshake failed. Check identity-provider configuration and network reachability.";
    }

}
