package com.cybnexis.ui.panels;

import com.cybnexis.integration.dto.CentralAlertDto;

import javax.swing.JComboBox;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

public final class ReportsPanelTest {
    private ReportsPanelTest() {}

    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(ReportsPanelTest::testCombinedFilters);
        System.out.println("Reports panel tests passed (1 case).");
    }

    private static void testCombinedFilters() {
        try {
            ReportsPanel panel = new ReportsPanel(null, null, null, null);
            field(panel, "severityFilter", JComboBox.class).setSelectedItem("HIGH");
            field(panel, "statusFilter", JComboBox.class).setSelectedItem("NEW");
            field(panel, "fromDate", JTextField.class).setText("2026-12-01");
            field(panel, "toDate", JTextField.class).setText("2026-12-31");

            CentralAlertDto inRange = alert(1L, "HIGH", "NEW",
                    "2026-12-06T10:00:00Z");
            CentralAlertDto wrongSeverity = alert(2L, "LOW", "NEW",
                    "2026-12-06T10:00:00Z");
            CentralAlertDto wrongStatus = alert(3L, "HIGH", "RESOLVED",
                    "2026-12-06T10:00:00Z");
            CentralAlertDto outOfRange = alert(4L, "HIGH", "NEW",
                    "2026-11-30T23:59:59Z");

            Method filter = ReportsPanel.class.getDeclaredMethod(
                    "selectAlerts", List.class);
            filter.setAccessible(true);
            @SuppressWarnings("unchecked")
            List<CentralAlertDto> selected = (List<CentralAlertDto>) filter.invoke(
                    panel, List.of(inRange, wrongSeverity, wrongStatus, outOfRange));
            if (!selected.equals(List.of(inRange))) {
                throw new AssertionError(
                        "Severity, status, and inclusive date filters must compose.");
            }
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError("Could not verify report filter behavior.", ex);
        }
    }

    private static CentralAlertDto alert(long id, String severity, String status,
                                         String createdAt) {
        return new CentralAlertDto(id, null, "192.0.2.1", "alert", null,
                severity, status, createdAt, createdAt,
                null, null, "collector", List.of());
    }

    private static <T> T field(Object target, String name, Class<T> type)
            throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return type.cast(field.get(target));
    }
}
