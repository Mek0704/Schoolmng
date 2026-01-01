package okulyonetimiapp;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.ActionEvent;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import java.text.ParseException;
import java.text.SimpleDateFormat;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerDateModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.ListSelectionEvent;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

public class AdminExamsPanel extends JPanel {

    private DefaultTableModel tableModel;
    private JTable table;

    private JLabel lblSummary;
    private JTextField txtSearch;

    private JButton btnAdd, btnEdit, btnDelete, btnRefresh;

    // schema
    private boolean schemaChecked = false;

    private final String exTable = "exam";
    private String exPkCol;
    private String exSectionFkCol;
    private String exTitleCol;       // title/name/type
    private String exDateCol;        // exam_date/date
    private String exStartCol;       // start_time/time
    private String exEndCol;         // end_time/finish_time
    private String exMaxCol;         // max_score/total

    // section/course
    private String secPkCol;
    private String secCodeCol;
    private String secCourseFkCol;

    private String crsPkCol;
    private String crsCodeCol;

    public AdminExamsPanel() {
        initUI();
        loadExams(null);
    }

    private void initUI() {
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(0, 2, 6, 2));

        JLabel lblTitle = new JLabel("Exams");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        lblTitle.setForeground(new Color(15, 23, 42));

        lblSummary = new JLabel(" ");
        lblSummary.setHorizontalAlignment(SwingConstants.RIGHT);
        lblSummary.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblSummary.setForeground(new Color(107, 114, 128));

        top.add(lblTitle, BorderLayout.WEST);
        top.add(lblSummary, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        // ✅ End eklendi
        String[] cols = {"exam_id", "Course", "Section", "Title", "Date", "Start", "End", "Max"};
        tableModel = new DefaultTableModel(cols, 0);

        table = new JTable(tableModel) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        styleTable(table);
        hideColumn(0);

        DefaultTableCellRenderer center = new DefaultTableCellRenderer();
        center.setHorizontalAlignment(SwingConstants.CENTER);
        setRenderer("Max", center);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        JPanel wrapper = new DashboardFrame.RoundedPanel(18);
        wrapper.setLayout(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.setBackground(new Color(255, 255, 255, 230));
        wrapper.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);

        JLabel lblTableTitle = new JLabel("Exams List");
        lblTableTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 15));
        lblTableTitle.setForeground(new Color(15, 23, 42));
        header.add(lblTableTitle, BorderLayout.WEST);

        JPanel right = new JPanel();
        right.setOpaque(false);

        txtSearch = new JTextField(18);
        txtSearch.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        txtSearch.setToolTipText("Search: course / section / title / date");
        txtSearch.addActionListener(e -> loadExams(txtSearch.getText()));

        JButton btnSearch = new JButton("Search");
        btnSearch.addActionListener(e -> loadExams(txtSearch.getText()));

        btnAdd = new JButton("Add");
        btnEdit = new JButton("Edit");
        btnDelete = new JButton("Delete");
        btnRefresh = new JButton("Refresh");

        btnAdd.addActionListener(this::onAdd);
        btnEdit.addActionListener(this::onEdit);
        btnDelete.addActionListener(this::onDelete);
        btnRefresh.addActionListener(e -> { txtSearch.setText(""); loadExams(null); });

        btnEdit.setEnabled(false);
        btnDelete.setEnabled(false);

        right.add(txtSearch);
        right.add(btnSearch);
        right.add(btnAdd);
        right.add(btnEdit);
        right.add(btnDelete);
        right.add(btnRefresh);

        header.add(right, BorderLayout.EAST);

        wrapper.add(header, BorderLayout.NORTH);
        wrapper.add(scroll, BorderLayout.CENTER);

        add(wrapper, BorderLayout.CENTER);

        table.getSelectionModel().addListSelectionListener(this::onSelectionChanged);
    }

    private void detectSchemaOnce() {
        if (schemaChecked) return;
        schemaChecked = true;

        try (Connection conn = DBConnection.getConnection()) {
            if (!tableExists(conn, exTable)) return;

            exPkCol        = firstExistingColumn(conn, exTable, "exam_id", "id");
            exSectionFkCol = firstExistingColumn(conn, exTable, "section_id", "sectionId");
            exTitleCol     = firstExistingColumn(conn, exTable, "title", "name", "exam_type", "type");
            exDateCol      = firstExistingColumn(conn, exTable, "exam_date", "date");
            exStartCol     = firstExistingColumn(conn, exTable, "start_time", "time", "start");
            // ✅ end time tespiti eklendi
            exEndCol       = firstExistingColumn(conn, exTable, "end_time", "finish_time", "end", "endTime", "finish");
            exMaxCol       = firstExistingColumn(conn, exTable, "max_score", "max_points", "total_points", "total");

            secPkCol       = firstExistingColumn(conn, "section", "section_id", "id");
            secCodeCol     = firstExistingColumn(conn, "section", "section_code", "code");
            secCourseFkCol = firstExistingColumn(conn, "section", "course_id", "courseId");

            crsPkCol       = firstExistingColumn(conn, "course", "course_id", "id");
            crsCodeCol     = firstExistingColumn(conn, "course", "code", "course_code");
        } catch (SQLException ignored) {}
    }

    private void loadExams(String keyword) {
        detectSchemaOnce();
        tableModel.setRowCount(0);

        if (exPkCol == null || exSectionFkCol == null || secPkCol == null) {
            showError("Exams module cannot run: missing exam PK/section_id.", new IllegalStateException("Schema mismatch"));
            lblSummary.setText("Total: 0");
            return;
        }

        boolean canJoinCourse = (secCourseFkCol != null && crsPkCol != null && crsCodeCol != null);

        String courseSelect = canJoinCourse ? ("c." + crsCodeCol + " AS course_code") : "NULL AS course_code";
        String joinCourse = canJoinCourse
                ? ("LEFT JOIN course c ON sec." + secCourseFkCol + " = c." + crsPkCol + "\n")
                : "";

        String secExpr   = (secCodeCol != null) ? "sec." + secCodeCol : "CAST(sec." + secPkCol + " AS CHAR)";
        String titleExpr = (exTitleCol != null) ? ("ex." + exTitleCol) : "NULL";
        String dateExpr  = (exDateCol != null) ? ("ex." + exDateCol) : "NULL";
        String startExpr = (exStartCol != null) ? ("ex." + exStartCol) : "NULL";
        String endExpr   = (exEndCol != null) ? ("ex." + exEndCol) : "NULL";
        String maxExpr   = (exMaxCol != null) ? ("ex." + exMaxCol) : "NULL";

        String baseSql = """
                SELECT ex.%s AS exam_id,
                       %s,
                       %s AS section_code,
                       %s AS title_text,
                       %s AS date_text,
                       %s AS start_text,
                       %s AS end_text,
                       %s AS max_text
                FROM %s ex
                JOIN section sec ON ex.%s = sec.%s
                %s
                """.formatted(
                exPkCol,
                courseSelect,
                secExpr,
                titleExpr,
                dateExpr,
                startExpr,
                endExpr,
                maxExpr,
                exTable,
                exSectionFkCol, secPkCol,
                joinCourse
        );

        boolean hasKey = keyword != null && !keyword.trim().isEmpty();
        String sql = baseSql;

        if (hasKey) {
            List<String> cond = new ArrayList<>();
            if (canJoinCourse) cond.add("c." + crsCodeCol + " LIKE ?");
            cond.add(secExpr + " LIKE ?");
            if (exTitleCol != null) cond.add("ex." + exTitleCol + " LIKE ?");
            if (exDateCol != null)  cond.add("CAST(ex." + exDateCol + " AS CHAR) LIKE ?");
            sql += "WHERE " + String.join(" OR ", cond) + "\n";
        }

        sql += "ORDER BY exam_id DESC";

        int total = 0;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            if (hasKey) {
                String k = "%" + keyword.trim() + "%";
                int i = 1;
                if (canJoinCourse) ps.setString(i++, k);
                ps.setString(i++, k);
                if (exTitleCol != null) ps.setString(i++, k);
                if (exDateCol != null)  ps.setString(i++, k);
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    total++;

                    String course  = safe(rs.getString("course_code"));
                    String section = safe(rs.getString("section_code"));
                    String title   = safe(rs.getString("title_text"));
                    String date    = safe(rs.getString("date_text"));
                    String start   = safe(rs.getString("start_text"));
                    String end     = safe(rs.getString("end_text"));
                    String max     = safe(rs.getString("max_text"));

                    tableModel.addRow(new Object[]{
                            rs.getInt("exam_id"),
                            course, section, title, date, start, end, max
                    });
                }
            }

        } catch (SQLException e) {
            showError("DB error while loading exams.", e);
        }

        lblSummary.setText("Total: " + total);
        btnEdit.setEnabled(false);
        btnDelete.setEnabled(false);
    }

    private static String safe(String s) {
        if (s == null) return "-";
        s = s.trim();
        return s.isEmpty() ? "-" : s;
    }

    private void onSelectionChanged(ListSelectionEvent e) {
        if (e.getValueIsAdjusting()) return;
        boolean selected = table.getSelectedRow() >= 0;
        btnEdit.setEnabled(selected);
        btnDelete.setEnabled(selected);
    }

    private void onAdd(ActionEvent e) {
        ExamDialog dlg = new ExamDialog(SwingUtilities.getWindowAncestor(this), "Add Exam", null);
        dlg.setVisible(true);
        if (dlg.saved) loadExams(txtSearch.getText());
    }

    private void onEdit(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;

        int examId = (Integer) table.getValueAt(row, 0);
        ExamDialog dlg = new ExamDialog(SwingUtilities.getWindowAncestor(this), "Edit Exam", examId);
        dlg.setVisible(true);
        if (dlg.saved) loadExams(txtSearch.getText());
    }

    private void onDelete(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;

        int examId = (Integer) table.getValueAt(row, 0);
        int ok = JOptionPane.showConfirmDialog(this, "Delete this exam?", "Confirm", JOptionPane.YES_NO_OPTION);
        if (ok != JOptionPane.YES_OPTION) return;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM " + exTable + " WHERE " + exPkCol + "=?")) {
            ps.setInt(1, examId);
            ps.executeUpdate();
            loadExams(txtSearch.getText());
        } catch (SQLException ex) {
            showError("Failed to delete exam.", ex);
        }
    }

    // ===== Dialog =====
    private static class ComboItem {
        final int id; final String name;
        ComboItem(int id, String name) { this.id = id; this.name = name; }
        @Override public String toString() { return name; }
    }

    private class ExamDialog extends JDialog {
        boolean saved = false;
        Integer editId;

        JComboBox<ComboItem> cbSection = new JComboBox<>();
        JTextField txtTitle = new JTextField();

        private final SimpleDateFormat DF = new SimpleDateFormat("yyyy-MM-dd");
        private final SimpleDateFormat TF = new SimpleDateFormat("HH:mm");

        JSpinner spDate  = new JSpinner(new SpinnerDateModel(new Date(), null, null, Calendar.DAY_OF_MONTH));
        JSpinner spStart = new JSpinner(new SpinnerDateModel(new Date(), null, null, Calendar.MINUTE));
        // ✅ End spinner eklendi
        JSpinner spEnd   = new JSpinner(new SpinnerDateModel(new Date(), null, null, Calendar.MINUTE));

        // Max score: 1..100, default 100
        JSpinner spMax = new JSpinner(new SpinnerNumberModel(100, 1, 100, 1));

        ExamDialog(Window owner, String title, Integer editId) {
            super(owner, title, ModalityType.APPLICATION_MODAL);
            this.editId = editId;

            detectSchemaOnce();

            JPanel root = new JPanel(new BorderLayout(0, 10));
            root.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

            JLabel head = new JLabel(editId == null ? "Create Exam" : "Edit Exam");
            head.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 14));
            root.add(head, BorderLayout.NORTH);

            spDate.setEditor(new JSpinner.DateEditor(spDate, "yyyy-MM-dd"));
            spStart.setEditor(new JSpinner.DateEditor(spStart, "HH:mm"));
            spEnd.setEditor(new JSpinner.DateEditor(spEnd, "HH:mm"));

            // ✅ default end = start + 60 dk
            Date startNow = (Date) spStart.getValue();
            spEnd.setValue(addMinutes(startNow, 60));

            JPanel form = new JPanel(new GridBagLayout());
            GridBagConstraints gc = new GridBagConstraints();
            gc.insets = new Insets(6, 6, 6, 6);
            gc.fill = GridBagConstraints.HORIZONTAL;

            int r = 0;
            addRow(form, gc, r++, "Section", cbSection);
            addRow(form, gc, r++, "Title/Type", txtTitle);
            addRow(form, gc, r++, "Date", spDate);
            addRow(form, gc, r++, "Start", spStart);
            addRow(form, gc, r++, "End", spEnd);
            addRow(form, gc, r++, "Max Score (1-100)", spMax);

            loadSectionCombo();

            if (exTitleCol == null) txtTitle.setEnabled(false);
            if (exDateCol == null)  spDate.setEnabled(false);
            if (exStartCol == null) spStart.setEnabled(false);
            if (exEndCol == null)   spEnd.setEnabled(false);
            if (exMaxCol == null)   spMax.setEnabled(false);

            if (editId != null) fillEdit(editId);

            root.add(form, BorderLayout.CENTER);

            JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            JButton btnCancel = new JButton("Cancel");
            JButton btnSave = new JButton("Save");
            btnCancel.addActionListener(e -> dispose());
            btnSave.addActionListener(e -> onSave());
            actions.add(btnCancel);
            actions.add(btnSave);

            root.add(actions, BorderLayout.SOUTH);

            setContentPane(root);
            setSize(660, 360);
            setLocationRelativeTo(owner);
        }

        private Date addMinutes(Date base, int minutes) {
            Calendar cal = Calendar.getInstance();
            cal.setTime(base);
            cal.add(Calendar.MINUTE, minutes);
            return cal.getTime();
        }

        private void addRow(JPanel p, GridBagConstraints gc, int row, String label, JComponent comp) {
            gc.gridy = row;
            gc.gridx = 0; gc.weightx = 0;
            JLabel l = new JLabel(label);
            l.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            p.add(l, gc);

            gc.gridx = 1; gc.weightx = 1;
            comp.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            p.add(comp, gc);
        }

        private void loadSectionCombo() {
            cbSection.removeAllItems();
            if (secPkCol == null) return;

            String secExpr = (secCodeCol != null) ? "sec." + secCodeCol : "CAST(sec." + secPkCol + " AS CHAR)";
            boolean canJoinCourse = (secCourseFkCol != null && crsPkCol != null && crsCodeCol != null);
            String joinCourse = canJoinCourse ? (" LEFT JOIN course c ON sec." + secCourseFkCol + " = c." + crsPkCol + " ") : "";
            String show = canJoinCourse ? ("CONCAT(c." + crsCodeCol + ", ' / ', " + secExpr + ")") : secExpr;

            String sql = "SELECT sec." + secPkCol + ", " + show +
                    " FROM section sec" + joinCourse +
                    " ORDER BY " + secExpr;

            for (ComboItem it : fetchCombo(sql)) cbSection.addItem(it);
        }

        private List<ComboItem> fetchCombo(String sql) {
            List<ComboItem> list = new ArrayList<>();
            try (Connection conn = DBConnection.getConnection();
                 Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery(sql)) {
                while (rs.next()) list.add(new ComboItem(rs.getInt(1), rs.getString(2)));
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(this, "Failed to load dropdown.\n" + ex.getMessage(),
                        "DB Error", JOptionPane.ERROR_MESSAGE);
            }
            return list;
        }

        private void selectComboById(JComboBox<ComboItem> combo, int id) {
            for (int i = 0; i < combo.getItemCount(); i++) {
                ComboItem it = combo.getItemAt(i);
                if (it != null && it.id == id) { combo.setSelectedIndex(i); return; }
            }
        }

        private void fillEdit(int examId) {
            List<String> cols = new ArrayList<>();
            cols.add("ex." + exSectionFkCol + " AS secid");
            if (exTitleCol != null) cols.add("ex." + exTitleCol + " AS ttl");
            if (exDateCol != null)  cols.add("ex." + exDateCol + " AS dt");
            if (exStartCol != null) cols.add("ex." + exStartCol + " AS st");
            if (exEndCol != null)   cols.add("ex." + exEndCol + " AS en");
            if (exMaxCol != null)   cols.add("ex." + exMaxCol + " AS mx");

            String sql = "SELECT " + String.join(", ", cols) + " FROM " + exTable + " ex WHERE ex." + exPkCol + "=?";

            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, examId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) return;

                    selectComboById(cbSection, rs.getInt("secid"));

                    if (exTitleCol != null) txtTitle.setText(rs.getString("ttl"));

                    if (exDateCol != null) {
                        String dt = rs.getString("dt");
                        if (dt != null && !dt.isBlank()) {
                            String cut = dt.trim();
                            if (cut.length() >= 10) cut = cut.substring(0, 10);
                            try { spDate.setValue(DF.parse(cut)); } catch (ParseException ignored) {}
                        }
                    }

                    if (exStartCol != null) {
                        String st = rs.getString("st");
                        if (st != null && !st.isBlank()) {
                            String cut = st.trim();
                            if (cut.length() >= 5) cut = cut.substring(0, 5);
                            try { spStart.setValue(TF.parse(cut)); } catch (ParseException ignored) {}
                        }
                    }

                    if (exEndCol != null) {
                        String en = rs.getString("en");
                        if (en != null && !en.isBlank()) {
                            String cut = en.trim();
                            if (cut.length() >= 5) cut = cut.substring(0, 5);
                            try { spEnd.setValue(TF.parse(cut)); } catch (ParseException ignored) {}
                        } else {
                            // boşsa güvenli default
                            Date stVal = (Date) spStart.getValue();
                            spEnd.setValue(addMinutes(stVal, 60));
                        }
                    }

                    if (exMaxCol != null) {
                        Object mx = rs.getObject("mx");
                        int val = 100;
                        if (mx instanceof Number n) val = n.intValue();
                        if (val < 1) val = 1;
                        if (val > 100) val = 100;
                        spMax.setValue(val);
                    }
                }
            } catch (SQLException ignored) {}
        }

        private void onSave() {
            ComboItem sec = (ComboItem) cbSection.getSelectedItem();
            if (sec == null) { JOptionPane.showMessageDialog(this, "Section is required."); return; }

            String title = txtTitle.getText().trim();
            String date  = DF.format((Date) spDate.getValue());
            String start = TF.format((Date) spStart.getValue());
            String end   = TF.format((Date) spEnd.getValue());
            int max      = (Integer) spMax.getValue();

            if (max < 1 || max > 100) {
                JOptionPane.showMessageDialog(this, "Max Score must be between 1 and 100.");
                return;
            }

            // ✅ end_time varsa: end >= start kontrolü (basit)
            if (exEndCol != null && exStartCol != null) {
                try {
                    Date st = TF.parse(start);
                    Date en = TF.parse(end);
                    if (en.before(st)) {
                        JOptionPane.showMessageDialog(this, "End time cannot be earlier than Start time.");
                        return;
                    }
                } catch (ParseException ignored) {}
            }

            try (Connection conn = DBConnection.getConnection()) {
                if (editId == null) insertRow(conn, sec.id, title, date, start, end, max);
                else updateRow(conn, editId, sec.id, title, date, start, end, max);
            } catch (SQLException ex) {
                showError("Failed to save exam.", ex);
                return;
            }

            saved = true;
            dispose();
        }

        private void insertRow(Connection conn, int sectionId, String title, String date, String start, String end, int max) throws SQLException {
            List<String> cols = new ArrayList<>();
            List<Object> vals = new ArrayList<>();

            cols.add(exSectionFkCol); vals.add(sectionId);
            if (exTitleCol != null) { cols.add(exTitleCol); vals.add(title.isEmpty() ? null : title); }
            if (exDateCol != null)  { cols.add(exDateCol);  vals.add(date); }
            if (exStartCol != null) { cols.add(exStartCol); vals.add(start); }
            if (exEndCol != null)   { cols.add(exEndCol);   vals.add(end); }   // ✅ kritik
            if (exMaxCol != null)   { cols.add(exMaxCol);   vals.add(max); }

            String sql = "INSERT INTO " + exTable + " (" + String.join(", ", cols) + ") VALUES (" + buildPlaceholders(cols.size()) + ")";

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                for (int i = 0; i < vals.size(); i++) ps.setObject(i + 1, vals.get(i));
                ps.executeUpdate();
            }
        }

        private void updateRow(Connection conn, int examId, int sectionId, String title, String date, String start, String end, int max) throws SQLException {
            List<String> sets = new ArrayList<>();
            List<Object> vals = new ArrayList<>();

            sets.add(exSectionFkCol + "=?"); vals.add(sectionId);
            if (exTitleCol != null) { sets.add(exTitleCol + "=?"); vals.add(title.isEmpty() ? null : title); }
            if (exDateCol != null)  { sets.add(exDateCol + "=?");  vals.add(date); }
            if (exStartCol != null) { sets.add(exStartCol + "=?"); vals.add(start); }
            if (exEndCol != null)   { sets.add(exEndCol + "=?");   vals.add(end); } // ✅ kritik
            if (exMaxCol != null)   { sets.add(exMaxCol + "=?");   vals.add(max); }

            String sql = "UPDATE " + exTable + " SET " + String.join(", ", sets) + " WHERE " + exPkCol + "=?";

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                int i = 1;
                for (Object v : vals) ps.setObject(i++, v);
                ps.setInt(i, examId);
                ps.executeUpdate();
            }
        }
    }

    private static String buildPlaceholders(int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) {
            if (i > 0) sb.append(", ");
            sb.append("?");
        }
        return sb.toString();
    }

    // helpers
    private boolean tableExists(Connection conn, String table) throws SQLException {
        DatabaseMetaData md = conn.getMetaData();
        try (ResultSet rs = md.getTables(conn.getCatalog(), null, table, new String[]{"TABLE"})) { if (rs.next()) return true; }
        try (ResultSet rs = md.getTables(conn.getCatalog(), null, table.toUpperCase(), new String[]{"TABLE"})) { if (rs.next()) return true; }
        try (ResultSet rs = md.getTables(conn.getCatalog(), null, table.toLowerCase(), new String[]{"TABLE"})) { return rs.next(); }
    }

    private boolean hasColumn(Connection conn, String table, String column) throws SQLException {
        DatabaseMetaData md = conn.getMetaData();
        try (ResultSet rs = md.getColumns(conn.getCatalog(), null, table, column)) { if (rs.next()) return true; }
        try (ResultSet rs = md.getColumns(conn.getCatalog(), null, table.toUpperCase(), column)) { if (rs.next()) return true; }
        try (ResultSet rs = md.getColumns(conn.getCatalog(), null, table.toLowerCase(), column)) { return rs.next(); }
    }

    private String firstExistingColumn(Connection conn, String table, String... candidates) throws SQLException {
        for (String c : candidates) if (hasColumn(conn, table, c)) return c;
        return null;
    }

    private void styleTable(JTable t) {
        t.setRowHeight(26);
        t.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        t.setShowGrid(false);
        t.setIntercellSpacing(new Dimension(0, 0));
        t.setFillsViewportHeight(true);
        t.setSelectionBackground(new Color(219, 234, 254));
        t.setSelectionForeground(new Color(30, 64, 175));

        DefaultTableCellRenderer header = new DefaultTableCellRenderer();
        header.setOpaque(true);
        header.setBackground(new Color(241, 245, 249));
        header.setForeground(new Color(30, 64, 175));
        header.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 13));
        header.setHorizontalAlignment(SwingConstants.LEFT);
        header.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));

        for (int i = 0; i < t.getColumnModel().getColumnCount(); i++) {
            t.getColumnModel().getColumn(i).setHeaderRenderer(header);
        }
        t.getTableHeader().setReorderingAllowed(false);
    }

    private void hideColumn(int viewIndex) {
        var col = table.getColumnModel().getColumn(viewIndex);
        col.setMinWidth(0);
        col.setMaxWidth(0);
        col.setPreferredWidth(0);
    }

    private void setRenderer(String colName, DefaultTableCellRenderer r) {
        int idx = table.getColumnModel().getColumnIndex(colName);
        table.getColumnModel().getColumn(idx).setCellRenderer(r);
    }

    private void showError(String msg, Exception e) {
        e.printStackTrace();
        JOptionPane.showMessageDialog(this, msg + "\n" + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
    }
}