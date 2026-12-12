package chantierlink;

import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

/** Shared window pieces of both applications. */
final class Ui {
    /** Runs a network call outside the interface thread, then returns to it. */
    static <T> void run(Component parent, Callable<T> work, Consumer<T> done) {
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception { return work.call(); }
            @Override protected void done() {
                try {
                    done.accept(get());
                } catch (Exception e) {
                    Throwable cause = e.getCause() != null ? e.getCause() : e;
                    String message = cause.getMessage() != null ? cause.getMessage() : "Server unreachable";
                    JOptionPane.showMessageDialog(parent, message, "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    static JPanel form(Object... labelsAndFields) {
        JPanel panel = new JPanel(new GridLayout(0, 2, 8, 6));
        for (int i = 0; i < labelsAndFields.length; i += 2) {
            panel.add(new JLabel((String) labelsAndFields[i]));
            panel.add((Component) labelsAndFields[i + 1]);
        }
        return panel;
    }

    static void login(String role, Consumer<ApiClient> opened) {
        JTextField server = new JTextField("http://localhost:8080", 22);
        JTextField user = new JTextField();
        JPasswordField password = new JPasswordField();
        JPanel panel = form("Server", server, "Login", user, "Password", password);
        if (JOptionPane.showConfirmDialog(null, panel, "ChantierLink: sign in",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) System.exit(0);
        try {
            ApiClient api = new ApiClient(server.getText().trim());
            Map<?, ?> me = api.login(user.getText().trim(), new String(password.getPassword()));
            if (!role.equals(me.get("role"))) throw new IllegalStateException("This account uses the other application.");
            opened.accept(api);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, e.getMessage() != null ? e.getMessage() : "Server unreachable");
            login(role, opened);
        }
    }

    static DefaultTableModel model(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
    }

    static void fill(DefaultTableModel model, List<Map<?, ?>> rows, String... keys) {
        model.setRowCount(0);
        for (Map<?, ?> row : rows)
            model.addRow(Arrays.stream(keys).map(k -> show(row.get(k))).toArray());
    }

    static String show(Object value) {
        if (value instanceof Double d && d == Math.rint(d)) return String.valueOf(d.longValue());
        if (value == null) return "";
        return switch (value.toString()) {
            case "proposed" -> "proposed";
            case "accepted" -> "accepted";
            case "declined" -> "declined";
            case "done" -> "done";
            default -> value.toString();
        };
    }

    static JButton button(String label, Runnable action) {
        JButton button = new JButton(label);
        button.addActionListener(e -> action.run());
        return button;
    }

    static JFrame window(String title, JComponent content, JButton... buttons) {
        JFrame frame = new JFrame(title);
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        for (JButton button : buttons) bar.add(button);
        frame.add(content, BorderLayout.CENTER);
        frame.add(bar, BorderLayout.SOUTH);
        frame.setSize(1000, 460);
        frame.setLocationRelativeTo(null);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        return frame;
    }
}
