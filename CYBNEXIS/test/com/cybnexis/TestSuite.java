package com.cybnexis;

import com.cybnexis.detection.DetectionEngineReliabilityTest;
import com.cybnexis.detection.DetectionLogicTest;
import com.cybnexis.dsa.DSAStabilityTest;
import com.cybnexis.util.PasswordHashTest;
import com.cybnexis.util.CSVExportSecurityTest;
import com.cybnexis.admin.ReportGeneratorTest;
import com.cybnexis.service.UserServiceTest;
import com.cybnexis.repository.RepositoryIntegrationTest;
import com.cybnexis.service.IncidentServiceTest;
import com.cybnexis.forensics.ForensicsStabilityTest;
import com.cybnexis.integration.CentralApiClientTest;
import com.cybnexis.integration.auth.OidcStep2Test;
import com.cybnexis.integration.CentralDtoAdapterTest;
import com.cybnexis.integration.incident.CentralIncidentServiceTest;
import com.cybnexis.integration.alert.CentralAlertServiceTest;
import com.cybnexis.integration.eventaudit.CentralEventAuditServiceTest;
import com.cybnexis.integration.mode.BackendModeTest;
import com.cybnexis.ui.panels.DashboardPanelTest;
import com.cybnexis.ui.panels.NetworkMonitorPanelTest;
import com.cybnexis.ui.panels.ReportsPanelTest;
import com.cybnexis.ui.panels.CentralPanelRegistrationTest;
import com.cybnexis.ui.components.SidebarTest;

public final class TestSuite {

    private TestSuite() {}

    public static void main(String[] args) throws Exception {
        DSAStabilityTest.main(args);
        DetectionLogicTest.main(args);
        DetectionEngineReliabilityTest.main(args);
        PasswordHashTest.main(args);
        CSVExportSecurityTest.main(args);
        ReportGeneratorTest.main(args);
        UserServiceTest.main(args);
        IncidentServiceTest.main(args);
        ForensicsStabilityTest.main(args);
        CentralApiClientTest.main(args);
        OidcStep2Test.main(args);
        CentralDtoAdapterTest.main(args);
        CentralIncidentServiceTest.main(args);
        CentralAlertServiceTest.main(args);
        CentralEventAuditServiceTest.main(args);
        BackendModeTest.main(args);
        DashboardPanelTest.main(args);
        NetworkMonitorPanelTest.main(args);
        ReportsPanelTest.main(args);
        CentralPanelRegistrationTest.main(args);
        SidebarTest.main(args);
        RepositoryIntegrationTest.runIfConfigured();
    }
}
