package okulyonetimiapp;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.sql.*;
import javax.swing.*;
import javax.swing.event.ListSelectionEvent;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

public class AdminProgramsPanel extends JPanel {

    private DefaultTableModel tableModel;
    private JTable table;

    private JLabel lblSummary;
    private JTextField txtSearch;

    private JButton btnAdd, btnEdit, btnDelete, btnRefresh;

    // ---- schema flags (runtime) ----
    private boolean schemaChecked = false;
    private String programLangCol = null;     // "language" or "lang" (or null)
    private String depFacultyCol = null;      // "faculty_name" or "faculty" (or null)
    private String depCodeCol = null;         // "code" or (null)

    public AdminProgramsPanel() {
        initUI();
        loadPrograms(null);
    }

    private void detectSchemaOnce() {
        if (schemaChecked) return;
        schemaChecked = true; // avoid re-entrant loop

        try (Connection conn = DBConnection.getConnection()) {
            programLangCol = firstExistingColumn(conn, "program",
                    "language", "lang", "program_language");
            depFacultyCol = firstExistingColumn(conn, "department",
                    "faculty_name", "faculty");
            depCodeCol = firstExistingColumn(conn, "department",
                    "code", "dept_code");
        } catch (SQLException ignored) {
            // fallback: keep nulls, code will not reference missing columns
        }
    }

    private String firstExistingColumn(Connection conn, String table, String... candidates) throws SQLException {
        for (String c : candidates) {
            if (hasColumn(conn, table, c)) return c;
        }
        return null;
    }

    // MySQL/MariaDB: INFORMATION_SCHEMA check
    private boolean hasColumn(Connection conn, String table, String column) throws SQLException {
        String sql = """
                SELECT 1
                FROM INFORMATION_SCHEMA.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE()
                  AND TABLE_NAME = ?
                  AND COLUMN_NAME = ?
                LIMIT 1
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, table);
            ps.setString(2, column);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private void initUI() {
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(0, 2, 6, 2));

        JLabel lblTitle = new JLabel("Programs");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        lblTitle.setForeground(new Color(15, 23, 42));

        lblSummary = new JLabel(" ");
        lblSummary.setHorizontalAlignment(SwingConstants.RIGHT);
        lblSummary.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblSummary.setForeground(new Color(107, 114, 128));

        top.add(lblTitle, BorderLayout.WEST);
        top.add(lblSummary, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        String[] cols = {"program_id", "Program", "Degree", "Lang", "Department", "Faculty", "ECTS", "Students", "Courses"};
        tableModel = new DefaultTableModel(cols, 0);

        table = new JTable(tableModel) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        styleTable(table);
        hideColumn(0);

        DefaultTableCellRenderer center = new DefaultTableCellRenderer();
        center.setHorizontalAlignment(SwingConstants.CENTER);
        setRenderer("ECTS", center);
        setRenderer("Students", center);
        setRenderer("Courses", center);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        JPanel wrapper = new DashboardFrame.RoundedPanel(18);
        wrapper.setLayout(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.setBackground(new Color(255, 255, 255, 230));
        wrapper.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);

        JLabel lblTableTitle = new JLabel("Programs List");
        lblTableTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 15));
        lblTableTitle.setForeground(new Color(15, 23, 42));
        header.add(lblTableTitle, BorderLayout.WEST);

        JPanel right = new JPanel();
        right.setOpaque(false);

        txtSearch = new JTextField(18);
        txtSearch.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        txtSearch.setToolTipText("Search: program / department");
        txtSearch.addActionListener(e -> loadPrograms(txtSearch.getText()));

        JButton btnSearch = new JButton("Search");
        btnSearch.addActionListener(e -> loadPrograms(txtSearch.getText()));

        btnAdd = new JButton("Add");
        btnEdit = new JButton("Edit");
        btnDelete = new JButton("Delete");
        btnRefresh = new JButton("Refresh");

        btnAdd.addActionListener(this::onAdd);
        btnEdit.addActionListener(this::onEdit);
        btnDelete.addActionListener(this::onDelete);
        btnRefresh.addActionListener(e -> { txtSearch.setText(""); loadPrograms(null); });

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

    private void loadPrograms(String keyword) {
        detectSchemaOnce();
        tableModel.setRowCount(0);

        String langSelect = (programLangCol != null)
                ? "p." + programLangCol + " AS program_lang"
                : "NULL AS program_lang";

        String facultySelect = (depFacultyCol != null)
                ? "d." + depFacultyCol + " AS faculty_name"
                : "NULL AS faculty_name";

        String orderDep = (depCodeCol != null) ? ("d." + depCodeCol) : "d.name";

        String baseSql = """
                SELECT p.program_id,
                       p.name AS program_name,
                       p.degree_type,
                       %s,
                       p.ects_total,
                       d.name AS department_name,
                       %s,
                       COUNT(DISTINCT s.student_id) AS student_count,
                       COUNT(DISTINCT pc.course_id) AS course_count
                FROM program p
                LEFT JOIN department d      ON p.department_id = d.department_id
                LEFT JOIN student s         ON s.program_id    = p.program_id
                LEFT JOIN program_course pc ON pc.program_id   = p.program_id
                """.formatted(langSelect, facultySelect);

        boolean hasKey = keyword != null && !keyword.trim().isEmpty();

        // GROUP BY: only real columns (avoid missing col)
        String groupBy = """
                GROUP BY p.program_id, p.name, p.degree_type, p.ects_total, d.name
                """;
        if (programLangCol != null) groupBy += ", p." + programLangCol + "\n";
        if (depFacultyCol != null) groupBy += ", d." + depFacultyCol + "\n";

        String sql = hasKey
                ? baseSql + """
                    WHERE p.name LIKE ?
                       OR d.name LIKE ?
                    """ + groupBy + """
                    ORDER BY %s, p.name
                    """.formatted(orderDep)
                : baseSql + groupBy + """
                    ORDER BY %s, p.name
                    """.formatted(orderDep);

        int totalPrograms = 0;
        int totalStudents = 0;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            if (hasKey) {
                String k = "%" + keyword.trim() + "%";
                ps.setString(1, k);
                ps.setString(2, k);
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    totalPrograms++;
                    int studentCount = rs.getInt("student_count");
                    totalStudents += studentCount;

                    Object ectsObj = rs.getObject("ects_total");
                    Object ects = (ectsObj == null) ? "-" : rs.getInt("ects_total");

                    String lang = rs.getString("program_lang");
                    if (lang == null || lang.isBlank()) lang = "-";

                    String faculty = rs.getString("faculty_name");
                    if (faculty == null || faculty.isBlank()) faculty = "-";

                    tableModel.addRow(new Object[]{
                            rs.getInt("program_id"),
                            rs.getString("program_name"),
                            rs.getString("degree_type"),
                            lang,
                            rs.getString("department_name"),
                            faculty,
                            ects,
                            studentCount,
                            rs.getInt("course_count")
                    });
                }
            }

        } catch (SQLException e) {
            showError("DB error while loading programs.", e);
        }

        lblSummary.setText("Total Programs: " + totalPrograms + "   •   Total Students: " + totalStudents);
        btnEdit.setEnabled(false);
        btnDelete.setEnabled(false);
    }

    private void onSelectionChanged(ListSelectionEvent e) {
        if (e.getValueIsAdjusting()) return;
        boolean selected = table.getSelectedRow() >= 0;
        btnEdit.setEnabled(selected);
        btnDelete.setEnabled(selected);
    }

    private void onAdd(ActionEvent e) {
        ProgramDialog dlg = new ProgramDialog(SwingUtilities.getWindowAncestor(this), "Add Program", null);
        dlg.setVisible(true);
        if (dlg.saved) loadPrograms(txtSearch.getText());
    }

    private void onEdit(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;

        ProgramRow data = readRow(row);
        ProgramDialog dlg = new ProgramDialog(SwingUtilities.getWindowAncestor(this), "Edit Program", data);
        dlg.setVisible(true);
        if (dlg.saved) loadPrograms(txtSearch.getText());
    }

    private void onDelete(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;

        ProgramRow data = readRow(row);

        int students = count("SELECT COUNT(*) FROM student WHERE program_id = ?", data.programId);
        int courses  = count("SELECT COUNT(*) FROM program_course WHERE program_id = ?", data.programId);

        if (students > 0 || courses > 0) {
            JOptionPane.showMessageDialog(this,
                    "Cannot delete this program.\nStudents: " + students + " | Program Courses: " + courses,
                    "Blocked", JOptionPane.WARNING_MESSAGE);
            return;
        }

        int ok = JOptionPane.showConfirmDialog(this, "Delete program '" + data.programName + "' ?", "Confirm",
                JOptionPane.YES_NO_OPTION);
        if (ok != JOptionPane.YES_OPTION) return;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM program WHERE program_id = ?")) {
            ps.setInt(1, data.programId);
            ps.executeUpdate();
            loadPrograms(txtSearch.getText());
        } catch (SQLException ex) {
            showError("Failed to delete program.", ex);
        }
    }

    private int count(String sql, int id) {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) { if (rs.next()) return rs.getInt(1); }
        } catch (SQLException ignored) {}
        return 0;
    }

    private ProgramRow readRow(int viewRow) {
        ProgramRow r = new ProgramRow();
        r.programId = (Integer) table.getValueAt(viewRow, 0);
        r.programName = String.valueOf(table.getValueAt(viewRow, 1));
        return r;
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

    private static class ProgramRow {
        int programId;
        String programName;
    }

    private static class ComboItem {
        final int id;
        final String name;
        ComboItem(int id, String name) { this.id = id; this.name = name; }
        @Override public String toString() { return name; }
    }

    private class ProgramDialog extends JDialog {
        boolean saved = false;
        ProgramRow edit;

        JTextField txtName = new JTextField();
        JTextField txtDegree = new JTextField();
        JTextField txtLang = new JTextField();
        JTextField txtEcts = new JTextField();
        JComboBox<ComboItem> cbDepartment = new JComboBox<>();

        ProgramDialog(Window owner, String title, ProgramRow edit) {
            super(owner, title, ModalityType.APPLICATION_MODAL);
            this.edit = edit;

            detectSchemaOnce();

            JPanel root = new JPanel(new BorderLayout(0, 10));
            root.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

            JLabel head = new JLabel(edit == null ? "Create Program" : "Edit Program");
            head.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 14));
            root.add(head, BorderLayout.NORTH);

            JPanel form = new JPanel(new GridBagLayout());
            GridBagConstraints gc = new GridBagConstraints();
            gc.insets = new Insets(6, 6, 6, 6);
            gc.fill = GridBagConstraints.HORIZONTAL;

            int r = 0;
            addRow(form, gc, r++, "Program Name", txtName);
            addRow(form, gc, r++, "Degree Type", txtDegree);
            addRow(form, gc, r++, "Language", txtLang);
            addRow(form, gc, r++, "ECTS Total", txtEcts);
            addRow(form, gc, r++, "Department", cbDepartment);

            loadDepartmentsCombo();

            // language column missing? disable input (but still shows in UI)
            if (programLangCol == null) {
                txtLang.setEnabled(false);
                txtLang.setToolTipText("DB'de program.language veya program.lang kolonu yok. '-' gösterilecek.");
            }

            if (edit != null) fillEdit(edit.programId);

            root.add(form, BorderLayout.CENTER);

            JPanel actions = new JPanel();
            JButton btnCancel = new JButton("Cancel");
            JButton btnSave = new JButton("Save");
            btnCancel.addActionListener(e -> dispose());
            btnSave.addActionListener(e -> onSave());
            actions.add(btnCancel);
            actions.add(btnSave);

            root.add(actions, BorderLayout.SOUTH);

            setContentPane(root);
            setSize(520, 360);
            setLocationRelativeTo(owner);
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

        private void loadDepartmentsCombo() {
            cbDepartment.removeAllItems();
            String sql = "SELECT department_id, name FROM department ORDER BY name";
            try (Connection conn = DBConnection.getConnection();
                 Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery(sql)) {
                while (rs.next()) {
                    cbDepartment.addItem(new ComboItem(rs.getInt("department_id"), rs.getString("name")));
                }
            } catch (SQLException ignored) {}
        }

        private void fillEdit(int programId) {
            String langPart = (programLangCol != null) ? (", " + programLangCol + " AS program_lang") : "";
            String sql = "SELECT name, degree_type, ects_total, department_id" + langPart + " FROM program WHERE program_id = ?";

            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, programId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        txtName.setText(rs.getString("name"));
                        txtDegree.setText(rs.getString("degree_type"));

                        if (programLangCol != null) {
                            String lang = rs.getString("program_lang");
                            txtLang.setText(lang == null ? "" : lang);
                        } else {
                            txtLang.setText("");
                        }

                        Object ectsObj = rs.getObject("ects_total");
                        txtEcts.setText(ectsObj == null ? "" : String.valueOf(rs.getInt("ects_total")));

                        selectComboById(cbDepartment, rs.getInt("department_id"));
                    }
                }
            } catch (SQLException ignored) {}
        }

        private void selectComboById(JComboBox<ComboItem> combo, int id) {
            for (int i = 0; i < combo.getItemCount(); i++) {
                ComboItem it = combo.getItemAt(i);
                if (it != null && it.id == id) { combo.setSelectedIndex(i); return; }
            }
        }

        private void onSave() {
            String name = txtName.getText().trim();
            if (name.isEmpty() || cbDepartment.getSelectedItem() == null) {
                JOptionPane.showMessageDialog(this, "Program Name and Department are required.");
                return;
            }

            String degree = txtDegree.getText().trim();
            String lang = txtLang.getText().trim();

            Integer ects = null;
            if (!txtEcts.getText().trim().isEmpty()) {
                try { ects = Integer.parseInt(txtEcts.getText().trim()); }
                catch (Exception ex) { JOptionPane.showMessageDialog(this, "ECTS must be a number."); return; }
            }

            ComboItem dep = (ComboItem) cbDepartment.getSelectedItem();

            try (Connection conn = DBConnection.getConnection()) {
                if (edit == null) {
                    if (programLangCol != null) {
                        String ins = "INSERT INTO program (name, degree_type, " + programLangCol + ", ects_total, department_id) VALUES (?, ?, ?, ?, ?)";
                        try (PreparedStatement ps = conn.prepareStatement(ins)) {
                            ps.setString(1, name);
                            ps.setString(2, degree.isEmpty() ? null : degree);
                            ps.setString(3, lang.isEmpty() ? null : lang);
                            if (ects == null) ps.setNull(4, Types.INTEGER); else ps.setInt(4, ects);
                            ps.setInt(5, dep.id);
                            ps.executeUpdate();
                        }
                    } else {
                        String ins = "INSERT INTO program (name, degree_type, ects_total, department_id) VALUES (?, ?, ?, ?)";
                        try (PreparedStatement ps = conn.prepareStatement(ins)) {
                            ps.setString(1, name);
                            ps.setString(2, degree.isEmpty() ? null : degree);
                            if (ects == null) ps.setNull(3, Types.INTEGER); else ps.setInt(3, ects);
                            ps.setInt(4, dep.id);
                            ps.executeUpdate();
                        }
                    }
                } else {
                    if (programLangCol != null) {
                        String upd = "UPDATE program SET name=?, degree_type=?, " + programLangCol + "=?, ects_total=?, department_id=? WHERE program_id=?";
                        try (PreparedStatement ps = conn.prepareStatement(upd)) {
                            ps.setString(1, name);
                            ps.setString(2, degree.isEmpty() ? null : degree);
                            ps.setString(3, lang.isEmpty() ? null : lang);
                            if (ects == null) ps.setNull(4, Types.INTEGER); else ps.setInt(4, ects);
                            ps.setInt(5, dep.id);
                            ps.setInt(6, edit.programId);
                            ps.executeUpdate();
                        }
                    } else {
                        String upd = "UPDATE program SET name=?, degree_type=?, ects_total=?, department_id=? WHERE program_id=?";
                        try (PreparedStatement ps = conn.prepareStatement(upd)) {
                            ps.setString(1, name);
                            ps.setString(2, degree.isEmpty() ? null : degree);
                            if (ects == null) ps.setNull(3, Types.INTEGER); else ps.setInt(3, ects);
                            ps.setInt(4, dep.id);
                            ps.setInt(5, edit.programId);
                            ps.executeUpdate();
                        }
                    }
                }
            } catch (SQLException ex) {
                showError("Failed to save program.", ex);
                return;
            }

            saved = true;
            dispose();
        }
    }
}
