package chantierlink;

import java.time.LocalDate;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public final class OrganizerApp {
    private final ApiClient api;
    private final DefaultTableModel tasks = Ui.model("Date", "Task", "Worker", "Client", "Hours", "Cost €", "Status", "%");
    private final DefaultTableModel requests = Ui.model("No.", "Client", "Contact", "Address", "Work needed");
    private final JTable requestTable = new JTable(requests);
    private final JLabel total = new JLabel();
    private final JFrame frame;

    /** An entry of a drop-down list: shows the label, keeps the database id. */
    private record Choice(String id, String label) {
        @Override public String toString() { return label; }
    }

    OrganizerApp(ApiClient api) {
        this.api = api;
        requestTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JTabbedPane tabs = new JTabbedPane();
        JPanel planning = new JPanel(new java.awt.BorderLayout());
        planning.add(new JScrollPane(new JTable(tasks)));
        planning.add(total, java.awt.BorderLayout.SOUTH);
        tabs.addTab("Schedule", planning);
        tabs.addTab("Client requests", new JScrollPane(requestTable));
        frame = Ui.window("ChantierLink: organizer", tabs,
                Ui.button("New task…", this::newTask),
                Ui.button("Refresh", this::refresh));
        refresh();
    }

    private void refresh() {
        Ui.run(frame, () -> List.of(api.list("/api/tasks"), api.list("/api/requests")), data -> {
            Ui.fill(tasks, data.get(0), "work_date", "title", "worker", "client_name", "hours", "cost", "status", "progress");
            Ui.fill(requests, data.get(1), "id", "client_name", "contact", "address", "description");
            double sum = data.get(0).stream()
                    .filter(t -> !"declined".equals(t.get("status")))
                    .mapToDouble(t -> Double.parseDouble(t.get("cost").toString())).sum();
            total.setText(String.format(Locale.US, "  Planned total cost (declined tasks excluded): €%.2f", sum));
        });
    }

    private void newTask() {
        int row = requestTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(frame, "First select a request in the \"Client requests\" tab.");
            return;
        }
        String request = (String) requests.getValueAt(row, 0);
        Ui.run(frame, () -> api.list("/api/workers"), workers -> {
            JComboBox<Choice> worker = new JComboBox<>();
            for (Map<?, ?> w : workers) worker.addItem(new Choice(Ui.show(w.get("id")), (String) w.get("name")));
            JTextField title = new JTextField(20);
            JTextField date = new JTextField(LocalDate.now().plusDays(1).toString());
            JTextField hours = new JTextField("8");
            JTextField rate = new JTextField("35");
            JTextField materials = new JTextField("0");
            JPanel form = Ui.form("Task", title, "Worker", worker, "Date (YYYY-MM-DD)", date,
                    "Hours", hours, "Hourly rate €", rate, "Materials €", materials);
            if (JOptionPane.showConfirmDialog(frame, form, "New task", JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION || worker.getSelectedItem() == null) return;
            Map<String, String> values = Map.of("request_id", request, "worker_id", ((Choice) worker.getSelectedItem()).id(),
                    "title", title.getText(), "work_date", date.getText().trim(), "hours", hours.getText(),
                    "hourly_rate", rate.getText(), "materials", materials.getText());
            Ui.run(frame, () -> { api.post("/api/tasks", values); return null; }, ignored -> refresh());
        });
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> Ui.login("organizer", api -> new OrganizerApp(api).frame.setVisible(true)));
    }
}
