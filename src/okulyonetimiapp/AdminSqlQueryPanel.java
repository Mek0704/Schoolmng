package okulyonetimiapp;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.util.Vector;
import java.util.regex.Pattern;
import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

public class AdminSqlQueryPanel extends JPanel {

    private JTextArea queryArea;
    private JTable table;
    private JLabel lblSummary;
    private JButton btnRun, btnClear;

    // SELECT-only kontrol
    private static final Pattern SAFE_START =
            Pattern.compile("^\\s*(select|with)\\b", Pattern.CASE_INSENSITIVE);

    private static final String[] BANNED = {
            "insert","update","delete","drop","alter","create","truncate","replace",
            "grant","revoke","call","exec","execute"
    };

    public AdminSqlQueryPanel() {
        initUI();
    }

    private void initUI() {
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));

        // Üst bar
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(0, 2, 6, 2));

        JLabel lblTitle = new JLabel("SQL Query (SELECT-only)");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        lblTitle.setForeground(new Color(15, 23, 42));

        lblSummary = new JLabel("Ready.");
        lblSummary.setHorizontalAlignment(SwingConstants.RIGHT);
        lblSummary.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblSummary.setForeground(new Color(107, 114, 128));

        top.add(lblTitle, BorderLayout.WEST);
        top.add(lblSummary, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        // Kart wrapper (DashboardFrame içindeki RoundedPanel'i kullanıyoruz)
        JPanel wrapper = new DashboardFrame.RoundedPanel(18);
        wrapper.setLayout(new BorderLayout(12, 12));
        wrapper.setOpaque(false);
        wrapper.setBackground(new Color(255, 255, 255, 230));
        wrapper.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        // Query area
        queryArea = new JTextArea(7, 60);
        queryArea.setFont(new Font("Consolas", Font.PLAIN, 13));
        queryArea.setText("SELECT * FROM student LIMIT 50");

        JScrollPane queryScroll = new JScrollPane(queryArea);
        queryScroll.setPreferredSize(new Dimension(900, 150));

        // Butonlar
        JPanel btnPanel = new JPanel();
        btnPanel.setOpaque(false);
        btnRun = new JButton("Run");
        btnClear = new JButton("Clear");
        btnPanel.add(btnRun);
        btnPanel.add(btnClear);

        JPanel queryBox = new JPanel(new BorderLayout(8, 8));
        queryBox.setOpaque(false);
        queryBox.add(new JLabel("SQL:"), BorderLayout.NORTH);
        queryBox.add(queryScroll, BorderLayout.CENTER);
        queryBox.add(btnPanel, BorderLayout.SOUTH);

        // Table
        table = new JTable(new DefaultTableModel()) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        styleTable(table);

        JScrollPane tableScroll = new JScrollPane(table);
        tableScroll.setBorder(BorderFactory.createEmptyBorder());
        tableScroll.setPreferredSize(new Dimension(900, 420));

        wrapper.add(queryBox, BorderLayout.NORTH);
        wrapper.add(tableScroll, BorderLayout.CENTER);

        add(wrapper, BorderLayout.CENTER);

        // Actions
        btnClear.addActionListener(e -> {
            queryArea.setText("");
            table.setModel(new DefaultTableModel());
            lblSummary.setText("Cleared.");
        });

        btnRun.addActionListener(e -> runQuery());
    }

    private void styleTable(JTable t) {
        t.setRowHeight(26);
        t.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        t.setShowGrid(false);
        t.setIntercellSpacing(new Dimension(0, 0));
        t.setFillsViewportHeight(true);
        t.setSelectionBackground(new Color(219, 234, 254));
        t.setSelectionForeground(new Color(30, 64, 175));
        t.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        t.getTableHeader().setReorderingAllowed(false);
    }

    private void applyHeaderRenderer(JTable t) {
        DefaultTableCellRenderer headerRenderer = new DefaultTableCellRenderer();
        headerRenderer.setOpaque(true);
        headerRenderer.setBackground(new Color(241, 245, 249));
        headerRenderer.setForeground(new Color(30, 64, 175));
        headerRenderer.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 13));
        headerRenderer.setHorizontalAlignment(SwingConstants.LEFT);
        headerRenderer.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));

        for (int i = 0; i < t.getColumnModel().getColumnCount(); i++) {
            t.getColumnModel().getColumn(i).setHeaderRenderer(headerRenderer);
            t.getColumnModel().getColumn(i).setPreferredWidth(140);
        }
    }

    private void runQuery() {
        String sql = queryArea.getText();

        if (!isSafeSelect(sql)) {
            JOptionPane.showMessageDialog(this,
                    "Sadece SELECT/CTE (WITH) sorgularına izin veriliyor.\n" +
                    "Not: ';' ve yorum (--, /* */) yasak. DDL/DML yasak.",
                    "Blocked", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // inner class için effectively-final şartını sağlayalım:
        String tmp = (sql == null ? "" : sql.trim());

        // LIMIT yoksa otomatik limit
        if (!Pattern.compile("\\blimit\\b", Pattern.CASE_INSENSITIVE).matcher(tmp).find()) {
            tmp += " LIMIT 200";
        }

        final String finalSql = tmp;

        btnRun.setEnabled(false);
        lblSummary.setText("Running...");

        SwingWorker<DefaultTableModel, Void> worker = new SwingWorker<>() {
            @Override
            protected DefaultTableModel doInBackground() throws Exception {
                // Projendeki bağlanma şekliyle birebir:
                try (Connection conn = DBConnection.getConnection();
                     Statement st = conn.createStatement()) {

                    st.setMaxRows(200);
                    try (ResultSet rs = st.executeQuery(finalSql)) {
                        return buildTableModel(rs);
                    }
                }
            }

            @Override
            protected void done() {
                try {
                    DefaultTableModel model = get();
                    table.setModel(model);
                    applyHeaderRenderer(table);
                    lblSummary.setText("OK • Rows: " + model.getRowCount() + " • Cols: " + model.getColumnCount());
                } catch (Exception ex) {
                    lblSummary.setText("Error: " + ex.getMessage());
                    JOptionPane.showMessageDialog(AdminSqlQueryPanel.this,
                            ex.getMessage(), "SQL Error", JOptionPane.ERROR_MESSAGE);
                } finally {
                    btnRun.setEnabled(true);
                }
            }
        };

        worker.execute();
    }

    private boolean isSafeSelect(String sql) {
        if (sql == null) return false;
        String q = sql.trim();
        if (q.isEmpty()) return false;

        if (!SAFE_START.matcher(q).find()) return false;

        // multi-statement ve comment engeli
        if (q.contains(";")) return false;
        if (q.contains("--") || q.contains("/*") || q.contains("*/")) return false;

        String lower = q.toLowerCase();
        for (String b : BANNED) {
            if (Pattern.compile("\\b" + Pattern.quote(b) + "\\b").matcher(lower).find()) return false;
        }
        return true;
    }

    private static DefaultTableModel buildTableModel(ResultSet rs) throws Exception {
        ResultSetMetaData meta = rs.getMetaData();
        int colCount = meta.getColumnCount();

        Vector<String> colNames = new Vector<>();
        for (int i = 1; i <= colCount; i++) {
            colNames.add(meta.getColumnLabel(i));
        }

        Vector<Vector<Object>> data = new Vector<>();
        while (rs.next()) {
            Vector<Object> row = new Vector<>();
            for (int i = 1; i <= colCount; i++) {
                row.add(rs.getObject(i));
            }
            data.add(row);
        }

        return new DefaultTableModel(data, colNames) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
    }
}
