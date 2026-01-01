package okulyonetimiapp;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.event.ListSelectionEvent;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

public class AdminEnrollmentsPanel extends JPanel {

    private DefaultTableModel tableModel;
    private JTable table;

    private JLabel lblSummary;
    private JTextField txtSearch;

    private JButton btnAdd, btnEdit, btnDelete, btnRefresh;

    // --- schema detection ---
    private boolean schemaChecked = false;

    private String enrTable = "enrollment";
    private String enrPkCol;
    private String enrStudentFkCol;
    private String enrSectionFkCol;
    private String enrStatusCol;
    private String enrCreatedCol;

    private String stuPkCol;
    private String stuNoCol;
    private String stuFirstCol;
    private String stuLastCol;
    private String stuNameCol; // if single name column exists

    private String secPkCol;
    private String secCodeCol;
    private String secCourseFkCol;
    private String secTermFkCol;

    private String crsPkCol;
    private String crsCodeCol;
    private String crsNameTrCol;
    private String crsNameEnCol;
    private String crsNameCol;

    private String trmPkCol;
    private String trmYearCol;
    private String trmNameCol;

    public AdminEnrollmentsPanel() {
        initUI();
        loadEnrollments(null);
    }

    private void initUI() {
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(0, 2, 6, 2));

        JLabel lblTitle = new JLabel("Enrollments");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        lblTitle.setForeground(new Color(15, 23, 42));

        lblSummary = new JLabel(" ");
        lblSummary.setHorizontalAlignment(SwingConstants.RIGHT);
        lblSummary.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblSummary.setForeground(new Color(107, 114, 128));

        top.add(lblTitle, BorderLayout.WEST);
        top.add(lblSummary, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        String[] cols = {
                "enrollment_id",
                "Student No", "Student",
                "Course", "Course Name",
                "Section", "Term",
                "Status", "Enrolled At"
        };
        tableModel = new DefaultTableModel(cols, 0);

        table = new JTable(tableModel) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        styleTable(table);
        hideColumn(0);

        DefaultTableCellRenderer center = new DefaultTableCellRenderer();
        center.setHorizontalAlignment(SwingConstants.CENTER);
        setRenderer("Status", center);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        JPanel wrapper = new DashboardFrame.RoundedPanel(18);
        wrapper.setLayout(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.setBackground(new Color(255, 255, 255, 230));
        wrapper.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);

        JLabel lblTableTitle = new JLabel("Enrollments List");
        lblTableTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 15));
        lblTableTitle.setForeground(new Color(15, 23, 42));
        header.add(lblTableTitle, BorderLayout.WEST);

        JPanel right = new JPanel();
        right.setOpaque(false);

        txtSearch = new JTextField(18);
        txtSearch.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        txtSearch.setToolTipText("Search: student no/name, course, section, term");
        txtSearch.addActionListener(e -> loadEnrollments(txtSearch.getText()));

        JButton btnSearch = new JButton("Search");
        btnSearch.addActionListener(e -> loadEnrollments(txtSearch.getText()));

        btnAdd = new JButton("Add");
        btnEdit = new JButton("Edit");
        btnDelete = new JButton("Delete");
        btnRefresh = new JButton("Refresh");

        btnAdd.addActionListener(this::onAdd);
        btnEdit.addActionListener(this::onEdit);
        btnDelete.addActionListener(this::onDelete);
        btnRefresh.addActionListener(e -> { txtSearch.setText(""); loadEnrollments(null); });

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
            if (!tableExists(conn, enrTable)) {
                // keep nulls; load will show error
                return;
            }

            enrPkCol        = firstExistingColumn(conn, enrTable, "enrollment_id", "id");
            enrStudentFkCol = firstExistingColumn(conn, enrTable, "student_id", "studentId");
            enrSectionFkCol = firstExistingColumn(conn, enrTable, "section_id", "sectionId");
            enrStatusCol    = firstExistingColumn(conn, enrTable, "status");
            enrCreatedCol   = firstExistingColumn(conn, enrTable, "created_at", "enrolled_at", "createdAt");

            // student
            stuPkCol    = firstExistingColumn(conn, "student", "student_id", "id");
            stuNoCol    = firstExistingColumn(conn, "student", "student_no", "student_number", "no", "school_no");
            stuFirstCol = firstExistingColumn(conn, "student", "first_name", "firstname", "name_first");
            stuLastCol  = firstExistingColumn(conn, "student", "last_name", "lastname", "name_last");
            stuNameCol  = firstExistingColumn(conn, "student", "name", "full_name");

            // section
            secPkCol       = firstExistingColumn(conn, "section", "section_id", "id");
            secCodeCol     = firstExistingColumn(conn, "section", "section_code", "code");
            secCourseFkCol = firstExistingColumn(conn, "section", "course_id", "courseId");
            secTermFkCol   = firstExistingColumn(conn, "section", "term_id", "termId");

            // course
            crsPkCol     = firstExistingColumn(conn, "course", "course_id", "id");
            crsCodeCol   = firstExistingColumn(conn, "course", "code", "course_code");
            crsNameEnCol = firstExistingColumn(conn, "course", "name_en");
            crsNameTrCol = firstExistingColumn(conn, "course", "name_tr");
            crsNameCol   = firstExistingColumn(conn, "course", "name");

            // term
            trmPkCol   = firstExistingColumn(conn, "term", "term_id", "id");
            trmYearCol = firstExistingColumn(conn, "term", "year");
            trmNameCol = firstExistingColumn(conn, "term", "term_name", "name");
        } catch (SQLException ignored) {}
    }

    private void loadEnrollments(String keyword) {
        detectSchemaOnce();
        tableModel.setRowCount(0);

        // hard requirements
        if (enrPkCol == null || enrStudentFkCol == null || enrSectionFkCol == null || stuPkCol == null || secPkCol == null) {
            showError("Enrollment module cannot run: missing required columns (enrollment.student_id / enrollment.section_id / PKs).",
                    new IllegalStateException("Schema mismatch"));
            lblSummary.setText("Total: 0");
            return;
        }

        String studentNameExpr = buildStudentNameExpr("s");
        String courseNameExpr  = buildCourseNameExpr("c");

        boolean canJoinCourse = (secCourseFkCol != null && crsPkCol != null);
        boolean canJoinTerm   = (secTermFkCol != null && trmPkCol != null && trmYearCol != null && trmNameCol != null);

        String selectCourse = canJoinCourse
                ? ("c." + crsCodeCol + " AS course_code, " + courseNameExpr + " AS course_name,")
                : "NULL AS course_code, NULL AS course_name,";

        String selectTerm = canJoinTerm
                ? ("CONCAT(trm." + trmYearCol + ", ' ', trm." + trmNameCol + ") AS term_name,")
                : "NULL AS term_name,";

        String joinCourse = canJoinCourse
                ? ("LEFT JOIN course c ON sec." + secCourseFkCol + " = c." + crsPkCol + "\n")
                : "";

        String joinTerm = canJoinTerm
                ? ("LEFT JOIN term trm ON sec." + secTermFkCol + " = trm." + trmPkCol + "\n")
                : "";

        String statusSelect = (enrStatusCol != null) ? ("enr." + enrStatusCol + " AS status,") : "NULL AS status,";
        String createdSelect = (enrCreatedCol != null) ? ("enr." + enrCreatedCol + " AS enrolled_at") : "NULL AS enrolled_at";

        String baseSql = """
                SELECT enr.%s AS enrollment_id,
                       %s AS student_no,
                       %s AS student_name,
                       %s
                       sec.%s AS section_code,
                       %s
                       %s
                       %s
                FROM %s enr
                JOIN student s ON enr.%s = s.%s
                JOIN section sec ON enr.%s = sec.%s
                %s
                %s
                """.formatted(
                enrPkCol,
                (stuNoCol != null ? "s." + stuNoCol : "NULL"),
                studentNameExpr,
                selectCourse,
                secCodeCol != null ? secCodeCol : secPkCol,
                selectTerm,
                statusSelect,
                createdSelect,
                // tables + joins
                enrTable,
                enrStudentFkCol, stuPkCol,
                enrSectionFkCol, secPkCol,
                joinCourse,
                joinTerm
        );

        boolean hasKey = keyword != null && !keyword.trim().isEmpty();
        String where = "";
        if (hasKey) {
            // build flexible search
            List<String> cond = new ArrayList<>();

            if (stuNoCol != null) cond.add("s." + stuNoCol + " LIKE ?");
            cond.add(studentNameExpr + " LIKE ?");

            if (secCodeCol != null) cond.add("sec." + secCodeCol + " LIKE ?");

            if (canJoinCourse && crsCodeCol != null) cond.add("c." + crsCodeCol + " LIKE ?");
            if (canJoinCourse) cond.add(courseNameExpr + " LIKE ?");

            if (canJoinTerm) cond.add("CONCAT(trm." + trmYearCol + ", ' ', trm." + trmNameCol + ") LIKE ?");

            where = "WHERE " + String.join(" OR ", cond) + "\n";
        }

        String sql = baseSql + where + "ORDER BY enrollment_id DESC";

        int total = 0;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            if (hasKey) {
                String k = "%" + keyword.trim() + "%";
                int idx = 1;

                if (stuNoCol != null) ps.setString(idx++, k);
                ps.setString(idx++, k); // student name

                if (secCodeCol != null) ps.setString(idx++, k);

                if (canJoinCourse && crsCodeCol != null) ps.setString(idx++, k);
                if (canJoinCourse) ps.setString(idx++, k); // course name
                if (canJoinTerm) ps.setString(idx++, k);
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    total++;

                    String status = rs.getString("status");
                    if (status == null || status.isBlank()) status = "-";

                    String enrolledAt = rs.getString("enrolled_at");
                    if (enrolledAt == null || enrolledAt.isBlank()) enrolledAt = "-";

                    String courseCode = rs.getString("course_code");
                    String courseName = rs.getString("course_name");
                    if (courseCode == null || courseCode.isBlank()) courseCode = "-";
                    if (courseName == null || courseName.isBlank()) courseName = "-";

                    String termName = rs.getString("term_name");
                    if (termName == null || termName.isBlank()) termName = "-";

                    tableModel.addRow(new Object[]{
                            rs.getInt("enrollment_id"),
                            safe(rs.getString("student_no")),
                            safe(rs.getString("student_name")),
                            courseCode,
                            courseName,
                            safe(rs.getString("section_code")),
                            termName,
                            status,
                            enrolledAt
                    });
                }
            }

        } catch (SQLException e) {
            showError("DB error while loading enrollments.", e);
        }

        lblSummary.setText("Total: " + total);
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
        EnrollmentDialog dlg = new EnrollmentDialog(SwingUtilities.getWindowAncestor(this), "Add Enrollment", null);
        dlg.setVisible(true);
        if (dlg.saved) loadEnrollments(txtSearch.getText());
    }

    private void onEdit(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;
        int enrollmentId = (Integer) table.getValueAt(row, 0);

        EnrollmentDialog dlg = new EnrollmentDialog(SwingUtilities.getWindowAncestor(this), "Edit Enrollment", enrollmentId);
        dlg.setVisible(true);
        if (dlg.saved) loadEnrollments(txtSearch.getText());
    }

    private void onDelete(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;
        int enrollmentId = (Integer) table.getValueAt(row, 0);

        int ok = JOptionPane.showConfirmDialog(this, "Delete this enrollment?", "Confirm", JOptionPane.YES_NO_OPTION);
        if (ok != JOptionPane.YES_OPTION) return;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM " + enrTable + " WHERE " + enrPkCol + " = ?")) {
            ps.setInt(1, enrollmentId);
            ps.executeUpdate();
            loadEnrollments(txtSearch.getText());
        } catch (SQLException ex) {
            showError("Failed to delete enrollment.", ex);
        }
    }

    // ===== Enrollment Dialog =====
    private static class ComboItem {
        final int id; final String name;
        ComboItem(int id, String name) { this.id = id; this.name = name; }
        @Override public String toString() { return name; }
    }

    private class EnrollmentDialog extends JDialog {
        boolean saved = false;
        Integer editEnrollmentId;

        JComboBox<ComboItem> cbStudent = new JComboBox<>();
        JComboBox<ComboItem> cbSection = new JComboBox<>();
        JTextField txtStatus = new JTextField();

        EnrollmentDialog(Window owner, String title, Integer editEnrollmentId) {
            super(owner, title, ModalityType.APPLICATION_MODAL);
            this.editEnrollmentId = editEnrollmentId;

            detectSchemaOnce();

            JPanel root = new JPanel(new BorderLayout(0, 10));
            root.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

            JLabel head = new JLabel(editEnrollmentId == null ? "Create Enrollment" : "Edit Enrollment");
            head.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 14));
            root.add(head, BorderLayout.NORTH);

            JPanel form = new JPanel(new GridBagLayout());
            GridBagConstraints gc = new GridBagConstraints();
            gc.insets = new Insets(6, 6, 6, 6);
            gc.fill = GridBagConstraints.HORIZONTAL;

            int r = 0;
            addRow(form, gc, r++, "Student", cbStudent);
            addRow(form, gc, r++, "Section", cbSection);
            addRow(form, gc, r++, "Status", txtStatus);

            loadCombos();

            if (enrStatusCol == null) {
                txtStatus.setEnabled(false);
                txtStatus.setToolTipText("DB'de enrollment.status kolonu yok. Bu alan kaydedilmeyecek.");
            }

            if (editEnrollmentId != null) fillEdit(editEnrollmentId);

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
            setSize(560, 280);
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

        private void loadCombos() {
            cbStudent.removeAllItems();
            cbSection.removeAllItems();

            // Student list
            if (stuPkCol != null) {
                String nameExpr = buildStudentNameExpr("s");
                String sql = "SELECT s." + stuPkCol + ", " +
                        (stuNoCol != null ? "CONCAT(s." + stuNoCol + ", ' - ', " + nameExpr + ")" : nameExpr) +
                        " FROM student s ORDER BY " + (stuNoCol != null ? "s." + stuNoCol : nameExpr);

                for (ComboItem it : fetchCombo(sql)) cbStudent.addItem(it);
            }

            // Section list (show course+section if possible)
            if (secPkCol != null) {
                String labelExpr = (secCodeCol != null) ? ("sec." + secCodeCol) : ("sec." + secPkCol);

                boolean canJoinCourse = (secCourseFkCol != null && crsPkCol != null && crsCodeCol != null);
                String joinCourse = canJoinCourse ? (" LEFT JOIN course c ON sec." + secCourseFkCol + " = c." + crsPkCol + " ") : "";
                String show = canJoinCourse ? ("CONCAT(c." + crsCodeCol + ", ' / ', " + labelExpr + ")") : labelExpr;

                String sql = "SELECT sec." + secPkCol + ", " + show +
                        " FROM section sec" + joinCourse +
                        " ORDER BY " + labelExpr;

                for (ComboItem it : fetchCombo(sql)) cbSection.addItem(it);
            }
        }

        private List<ComboItem> fetchCombo(String sql) {
            List<ComboItem> list = new ArrayList<>();
            try (Connection conn = DBConnection.getConnection();
                 Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery(sql)) {
                while (rs.next()) list.add(new ComboItem(rs.getInt(1), rs.getString(2)));
            } catch (SQLException ignored) {}
            return list;
        }

        private void selectComboById(JComboBox<ComboItem> combo, int id) {
            for (int i = 0; i < combo.getItemCount(); i++) {
                ComboItem it = combo.getItemAt(i);
                if (it != null && it.id == id) { combo.setSelectedIndex(i); return; }
            }
        }

        private void fillEdit(int enrollmentId) {
            String statusPart = (enrStatusCol != null) ? (", " + enrStatusCol + " AS st") : "";
            String sql = "SELECT " + enrStudentFkCol + " AS sid, " + enrSectionFkCol + " AS secid" + statusPart +
                    " FROM " + enrTable + " WHERE " + enrPkCol + " = ?";

            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, enrollmentId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        selectComboById(cbStudent, rs.getInt("sid"));
                        selectComboById(cbSection, rs.getInt("secid"));
                        if (enrStatusCol != null) txtStatus.setText(rs.getString("st"));
                    }
                }
            } catch (SQLException ignored) {}
        }

        private void onSave() {
            if (cbStudent.getSelectedItem() == null || cbSection.getSelectedItem() == null) {
                JOptionPane.showMessageDialog(this, "Student and Section are required.");
                return;
            }

            ComboItem stu = (ComboItem) cbStudent.getSelectedItem();
            ComboItem sec = (ComboItem) cbSection.getSelectedItem();
            String status = txtStatus.getText().trim();

            try (Connection conn = DBConnection.getConnection()) {
                if (editEnrollmentId == null) {
                    if (enrStatusCol != null) {
                        String ins = "INSERT INTO " + enrTable + " (" + enrStudentFkCol + ", " + enrSectionFkCol + ", " + enrStatusCol + ") VALUES (?, ?, ?)";
                        try (PreparedStatement ps = conn.prepareStatement(ins)) {
                            ps.setInt(1, stu.id);
                            ps.setInt(2, sec.id);
                            ps.setString(3, status.isEmpty() ? null : status);
                            ps.executeUpdate();
                        }
                    } else {
                        String ins = "INSERT INTO " + enrTable + " (" + enrStudentFkCol + ", " + enrSectionFkCol + ") VALUES (?, ?)";
                        try (PreparedStatement ps = conn.prepareStatement(ins)) {
                            ps.setInt(1, stu.id);
                            ps.setInt(2, sec.id);
                            ps.executeUpdate();
                        }
                    }
                } else {
                    if (enrStatusCol != null) {
                        String upd = "UPDATE " + enrTable + " SET " + enrStudentFkCol + "=?, " + enrSectionFkCol + "=?, " + enrStatusCol + "=? WHERE " + enrPkCol + "=?";
                        try (PreparedStatement ps = conn.prepareStatement(upd)) {
                            ps.setInt(1, stu.id);
                            ps.setInt(2, sec.id);
                            ps.setString(3, status.isEmpty() ? null : status);
                            ps.setInt(4, editEnrollmentId);
                            ps.executeUpdate();
                        }
                    } else {
                        String upd = "UPDATE " + enrTable + " SET " + enrStudentFkCol + "=?, " + enrSectionFkCol + "=? WHERE " + enrPkCol + "=?";
                        try (PreparedStatement ps = conn.prepareStatement(upd)) {
                            ps.setInt(1, stu.id);
                            ps.setInt(2, sec.id);
                            ps.setInt(3, editEnrollmentId);
                            ps.executeUpdate();
                        }
                    }
                }
            } catch (SQLException ex) {
                showError("Failed to save enrollment.", ex);
                return;
            }

            saved = true;
            dispose();
        }
    }

    // ===== helpers =====
    private String buildStudentNameExpr(String alias) {
        if (stuFirstCol != null && stuLastCol != null) {
            return "CONCAT(" + alias + "." + stuFirstCol + ", ' ', " + alias + "." + stuLastCol + ")";
        }
        if (stuNameCol != null) return alias + "." + stuNameCol;
        if (stuFirstCol != null) return alias + "." + stuFirstCol;
        if (stuLastCol != null) return alias + "." + stuLastCol;
        return "CAST(" + alias + "." + stuPkCol + " AS CHAR)";
    }

    private String buildCourseNameExpr(String alias) {
        List<String> parts = new ArrayList<>();
        if (crsNameEnCol != null) parts.add(alias + "." + crsNameEnCol);
        if (crsNameTrCol != null) parts.add(alias + "." + crsNameTrCol);
        if (crsNameCol != null) parts.add(alias + "." + crsNameCol);

        if (parts.isEmpty()) return "NULL";
        if (parts.size() == 1) return parts.get(0);
        return "COALESCE(" + String.join(", ", parts) + ")";
    }

    private boolean tableExists(Connection conn, String table) throws SQLException {
        DatabaseMetaData md = conn.getMetaData();
        try (ResultSet rs = md.getTables(conn.getCatalog(), null, table, new String[]{"TABLE"})) {
            if (rs.next()) return true;
        }
        try (ResultSet rs = md.getTables(conn.getCatalog(), null, table.toUpperCase(), new String[]{"TABLE"})) {
            if (rs.next()) return true;
        }
        try (ResultSet rs = md.getTables(conn.getCatalog(), null, table.toLowerCase(), new String[]{"TABLE"})) {
            return rs.next();
        }
    }

    private boolean hasColumn(Connection conn, String table, String column) throws SQLException {
        DatabaseMetaData md = conn.getMetaData();
        try (ResultSet rs = md.getColumns(conn.getCatalog(), null, table, column)) {
            if (rs.next()) return true;
        }
        try (ResultSet rs = md.getColumns(conn.getCatalog(), null, table.toUpperCase(), column)) {
            if (rs.next()) return true;
        }
        try (ResultSet rs = md.getColumns(conn.getCatalog(), null, table.toLowerCase(), column)) {
            return rs.next();
        }
    }

    private String firstExistingColumn(Connection conn, String table, String... candidates) throws SQLException {
        for (String c : candidates) {
            if (hasColumn(conn, table, c)) return c;
        }
        return null;
    }

    private String safe(String s) {
        return (s == null || s.isBlank()) ? "-" : s;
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
