package chantierlink;

import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public final class WorkerApp {
    private final ApiClient api;
    private final DefaultTableModel model = Ui.model("Date", "Task", "Address", "Hours", "Status", "Progress %");
    private final JTable table = new JTable(model);
    private final JFrame frame;
    private List<Map<?, ?>> tasks = List.of();

    WorkerApp(ApiClient api) {
        this.api = api;
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        frame = Ui.window("ChantierLink: my tasks", new JScrollPane(table),
                Ui.button("Accept", () -> change("respond", "answer", "accepted")),
                Ui.button("Decline", () -> change("respond", "answer", "declined")),
                Ui.button("Progress…", this::progress),
                Ui.button("Refresh", this::refresh));
        refresh();
    }

    private void refresh() {
        Ui.run(frame, () -> api.list("/api/tasks"), rows -> {
            tasks = rows;
            Ui.fill(model, rows, "work_date", "title", "address", "hours", "status", "progress");
        });
    }

    private void change(String action, String key, String value) {
        int row = table.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(frame, "Select a task.");
            return;
        }
        String path = "/api/tasks/" + Ui.show(tasks.get(row).get("id")) + "/" + action;
        Ui.run(frame, () -> { api.post(path, Map.of(key, value)); return null; }, ignored -> refresh());
    }

    private void progress() {
        String value = JOptionPane.showInputDialog(frame, "Progress in % (0 to 100)");
        if (value != null) change("progress", "progress", value);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> Ui.login("worker", api -> new WorkerApp(api).frame.setVisible(true)));
    }
}
