package okulyonetimiapp;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.sql.*;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import javax.swing.*;
import javax.swing.event.ListSelectionEvent;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

public class AdminAttendancePanel extends JPanel {

    private DefaultTableModel tableModel;
    private JTable table;

    private JLabel lblSummary;
    private JTextField txtSearch;

    private JButton btnAdd, btnEdit, btnDelete, btnRefresh;

    // schema
    private boolean schemaChecked = false;

    private final String attTable = "attendance";
    private String attPkCol;
    private String attEnrollmentFkCol; // optional
    private String attStudentFkCol;    // optional
    private String attSectionFkCol;    // optional
    private String attDateCol;         // required
    private String attStatusCol;       // optional (present/absent etc)
    private String attPresentCol;      // optional (boolean 1/0)

    // enrollment (if attendance uses enrollment_id)
    private final String enrTable = "enrollment";
    private String enrPkCol;
    private String enrStudentFkCol;
    private String enrSectionFkCol;

    // student
    private String stuPkCol;
    private String stuNoCol;
    private String stuFirstCol;
    private String stuLastCol;
    private String stuNameCol;

    // section
    private String secPkCol;
    private String secCodeCol;
    private String secCourseFkCol;

    // course
    private String crsPkCol;
    private String crsCodeCol;

    public AdminAttendancePanel() {
        initUI();
        loadAttendance(null);
    }

    // ================= UI =================
    private void initUI() {
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));

        // Üst bar (Teachers ile aynı stil)
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(0, 2, 6, 2));

        JLabel lblTitle = new JLabel("Attendance");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        lblTitle.setForeground(new Color(15, 23, 42));

        JLabel lblHint = new JLabel("Admin • Manage attendance records");
        lblHint.setHorizontalAlignment(SwingConstants.RIGHT);
        lblHint.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblHint.setForeground(new Color(107, 114, 128));

        top.add(lblTitle, BorderLayout.WEST);
        top.add(lblHint, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        // Table
        String[] cols = {"attendance_id", "Date", "Student No", "Student", "Course", "Section", "Status"};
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

        // Kart wrapper
        JPanel wrapper = new DashboardFrame.RoundedPanel(18);
        wrapper.setLayout(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.setBackground(new Color(255, 255, 255, 230));
        wrapper.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        // Header: sol (title+summary) sağ (search+actions)
        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);

        JLabel lblTableTitle = new JLabel("Attendance Records");
        lblTableTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 15));
        lblTableTitle.setForeground(new Color(15, 23, 42));

        lblSummary = new JLabel(" ");
        lblSummary.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblSummary.setForeground(new Color(107, 114, 128));

        JPanel left = new JPanel(new BorderLayout());
        left.setOpaque(false);
        left.add(lblTableTitle, BorderLayout.NORTH);
        left.add(lblSummary, BorderLayout.SOUTH);

        header.add(left, BorderLayout.WEST);

        JPanel right = new JPanel();
        right.setOpaque(false);

        txtSearch = new JTextField(18);
        txtSearch.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        txtSearch.setToolTipText("Search: student / course / section / date");
        txtSearch.addActionListener(e -> loadAttendance(txtSearch.getText()));

        JButton btnSearch = new JButton("Search");
        btnSearch.addActionListener(e -> loadAttendance(txtSearch.getText()));

        btnAdd = new JButton("Add");
        btnEdit = new JButton("Edit");
        btnDelete = new JButton("Delete");
        btnRefresh = new JButton("Refresh");

        btnAdd.addActionListener(this::onAdd);
        btnEdit.addActionListener(this::onEdit);
        btnDelete.addActionListener(this::onDelete);
        btnRefresh.addActionListener(e -> { txtSearch.setText(""); loadAttendance(null); });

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

    // ================= SCHEMA DETECTION =================
    private void detectSchemaOnce() {
        if (schemaChecked) return;
        schemaChecked = true;

        try (Connection conn = DBConnection.getConnection()) {
            if (!tableExists(conn, attTable)) return;

            attPkCol           = firstExistingColumn(conn, attTable, "attendance_id", "id");
            attEnrollmentFkCol = firstExistingColumn(conn, attTable, "enrollment_id", "enrollmentId");
            attStudentFkCol    = firstExistingColumn(conn, attTable, "student_id", "studentId");
            attSectionFkCol    = firstExistingColumn(conn, attTable, "section_id", "sectionId");
            attDateCol         = firstExistingColumn(conn, attTable, "attendance_date", "date", "att_date");
            attStatusCol       = firstExistingColumn(conn, attTable, "status");
            attPresentCol      = firstExistingColumn(conn, attTable, "is_present", "present");

            // enrollment
            enrPkCol        = firstExistingColumn(conn, enrTable, "enrollment_id", "id");
            enrStudentFkCol = firstExistingColumn(conn, enrTable, "student_id", "studentId");
            enrSectionFkCol = firstExistingColumn(conn, enrTable, "section_id", "sectionId");

            // student
            stuPkCol    = firstExistingColumn(conn, "student", "student_id", "id");
            stuNoCol    = firstExistingColumn(conn, "student", "student_no", "student_number", "no", "school_no");
            stuFirstCol = firstExistingColumn(conn, "student", "first_name", "firstname");
            stuLastCol  = firstExistingColumn(conn, "student", "last_name", "lastname");
            stuNameCol  = firstExistingColumn(conn, "student", "name", "full_name");

            // section
            secPkCol       = firstExistingColumn(conn, "section", "section_id", "id");
            secCodeCol     = firstExistingColumn(conn, "section", "section_code", "code");
            secCourseFkCol = firstExistingColumn(conn, "section", "course_id", "courseId");

            // course
            crsPkCol   = firstExistingColumn(conn, "course", "course_id", "id");
            crsCodeCol = firstExistingColumn(conn, "course", "code", "course_code");
        } catch (SQLException ignored) {}
    }

    // ================= LOAD =================
    private void loadAttendance(String keyword) {
        detectSchemaOnce();
        tableModel.setRowCount(0);

        if (attPkCol == null || attDateCol == null) {
            showError("Attendance module cannot run: missing attendance PK or date column.",
                    new IllegalStateException("Schema mismatch"));
            lblSummary.setText("Total: 0");
            return;
        }

        boolean usesEnrollment = (attEnrollmentFkCol != null && enrPkCol != null && enrStudentFkCol != null && enrSectionFkCol != null);
        boolean usesDirect     = (!usesEnrollment && attStudentFkCol != null && attSectionFkCol != null);

        if (!usesEnrollment && !usesDirect) {
            showError("Attendance module cannot run: attendance must have enrollment_id OR (student_id + section_id).",
                    new IllegalStateException("Schema mismatch"));
            lblSummary.setText("Total: 0");
            return;
        }

        String studentNameExpr = buildStudentNameExpr("s");
        String sectionCodeExpr = (secCodeCol != null) ? "sec." + secCodeCol : "CAST(sec." + secPkCol + " AS CHAR)";
        boolean canJoinCourse = (secCourseFkCol != null && crsPkCol != null && crsCodeCol != null);

        String courseSelect = canJoinCourse ? ("c." + crsCodeCol + " AS course_code") : "NULL AS course_code";
        String joinCourse = canJoinCourse ? ("LEFT JOIN course c ON sec." + secCourseFkCol + " = c." + crsPkCol + "\n") : "";

        String statusExpr;
        if (attStatusCol != null) statusExpr = "a." + attStatusCol;
        else if (attPresentCol != null) statusExpr = "CASE WHEN a." + attPresentCol + " = 1 THEN 'present' ELSE 'absent' END";
        else statusExpr = "NULL";

        String joinCore;
        if (usesEnrollment) {
            joinCore = """
                    JOIN enrollment enr ON a.%s = enr.%s
                    JOIN student s ON enr.%s = s.%s
                    JOIN section sec ON enr.%s = sec.%s
                    """.formatted(attEnrollmentFkCol, enrPkCol, enrStudentFkCol, stuPkCol, enrSectionFkCol, secPkCol);
        } else {
            joinCore = """
                    JOIN student s ON a.%s = s.%s
                    JOIN section sec ON a.%s = sec.%s
                    """.formatted(attStudentFkCol, stuPkCol, attSectionFkCol, secPkCol);
        }

        String baseSql = """
                SELECT a.%s AS attendance_id,
                       a.%s AS att_date,
                       %s AS student_no,
                       %s AS student_name,
                       %s,
                       %s AS section_code,
                       %s AS status_text
                FROM %s a
                %s
                %s
                """.formatted(
                attPkCol,
                attDateCol,
                (stuNoCol != null ? "s." + stuNoCol : "NULL"),
                studentNameExpr,
                courseSelect,
                sectionCodeExpr,
                statusExpr,
                attTable,
                joinCore,
                joinCourse
        );

        boolean hasKey = keyword != null && !keyword.trim().isEmpty();
        String sql = baseSql;

        if (hasKey) {
            List<String> cond = new ArrayList<>();
            cond.add("CAST(a." + attDateCol + " AS CHAR) LIKE ?");
            if (stuNoCol != null) cond.add("s." + stuNoCol + " LIKE ?");
            cond.add(studentNameExpr + " LIKE ?");
            if (canJoinCourse) cond.add("c." + crsCodeCol + " LIKE ?");
            cond.add(sectionCodeExpr + " LIKE ?");
            sql += "WHERE " + String.join(" OR ", cond) + "\n";
        }

        sql += "ORDER BY a." + attDateCol + " DESC, attendance_id DESC";

        int total = 0;
        int presentCount = 0;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            if (hasKey) {
                String k = "%" + keyword.trim() + "%";
                int i = 1;
                ps.setString(i++, k);
                if (stuNoCol != null) ps.setString(i++, k);
                ps.setString(i++, k);
                if (canJoinCourse) ps.setString(i++, k);
                ps.setString(i++, k);
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    total++;

                    String date = safe(rs.getString("att_date"));
                    String stNo = safe(rs.getString("student_no"));
                    String stName = safe(rs.getString("student_name"));
                    String course = safe(rs.getString("course_code"));
                    String sec = safe(rs.getString("section_code"));
                    String status = safe(rs.getString("status_text"));

                    if ("present".equalsIgnoreCase(status)) presentCount++;

                    tableModel.addRow(new Object[]{
                            rs.getInt("attendance_id"),
                            date,
                            stNo,
                            stName,
                            course,
                            sec,
                            status
                    });
                }
            }

        } catch (SQLException e) {
            showError("DB error while loading attendance.", e);
        }

        lblSummary.setText(String.format("Total: %d   •   Present: %d", total, presentCount));
        btnEdit.setEnabled(false);
        btnDelete.setEnabled(false);
    }

    private static String safe(String s) {
        if (s == null) return "-";
        s = s.trim();
        return s.isEmpty() ? "-" : s;
    }

    // ================= SELECTION =================
    private void onSelectionChanged(ListSelectionEvent e) {
        if (e.getValueIsAdjusting()) return;
        boolean selected = table.getSelectedRow() >= 0;
        btnEdit.setEnabled(selected);
        btnDelete.setEnabled(selected);
    }

    // ================= ACTIONS =================
    private void onAdd(ActionEvent e) {
        AttendanceDialog dlg = new AttendanceDialog(SwingUtilities.getWindowAncestor(this), "Add Attendance", null);
        dlg.setVisible(true);
        if (dlg.saved) loadAttendance(txtSearch.getText());
    }

    private void onEdit(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;
        int attId = (Integer) table.getValueAt(row, 0);

        AttendanceDialog dlg = new AttendanceDialog(SwingUtilities.getWindowAncestor(this), "Edit Attendance", attId);
        dlg.setVisible(true);
        if (dlg.saved) loadAttendance(txtSearch.getText());
    }

    private void onDelete(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;
        int attId = (Integer) table.getValueAt(row, 0);

        int ok = JOptionPane.showConfirmDialog(this, "Delete this attendance record?", "Confirm", JOptionPane.YES_NO_OPTION);
        if (ok != JOptionPane.YES_OPTION) return;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM " + attTable + " WHERE " + attPkCol + "=?")) {
            ps.setInt(1, attId);
            ps.executeUpdate();
            loadAttendance(txtSearch.getText());
        } catch (SQLException ex) {
            showError("Failed to delete attendance.", ex);
        }
    }

    // ================= DIALOG =================
    private static class ComboItem {
        final int id;
        final String name;
        ComboItem(int id, String name) { this.id = id; this.name = name; }
        @Override public String toString() { return name; }
    }

    private class AttendanceDialog extends JDialog {
        boolean saved = false;
        Integer editId;

        // A) attendance has enrollment_id
        JComboBox<ComboItem> cbEnrollment = new JComboBox<>();
        JTextField txtEnrollFilter = new JTextField(18);
        JButton btnReloadEnrollment = new JButton("Reload");

        // B) attendance has student_id + section_id
        JComboBox<ComboItem> cbStudent = new JComboBox<>();
        JComboBox<ComboItem> cbSection = new JComboBox<>();

        // Date + Status
        private static final SimpleDateFormat DF = new SimpleDateFormat("yyyy-MM-dd");
        JSpinner spDate = new JSpinner(new SpinnerDateModel(new Date(), null, null, java.util.Calendar.DAY_OF_MONTH));
        JComboBox<String> cbStatus = new JComboBox<>(new String[]{"present", "absent", "late", "excused"});

        AttendanceDialog(Window owner, String title, Integer editId) {
            super(owner, title, ModalityType.APPLICATION_MODAL);
            this.editId = editId;

            detectSchemaOnce();

            boolean usesEnrollment = (attEnrollmentFkCol != null && enrPkCol != null && enrStudentFkCol != null && enrSectionFkCol != null);
            boolean usesDirect     = (!usesEnrollment && attStudentFkCol != null && attSectionFkCol != null);

            JPanel root = new JPanel(new BorderLayout(0, 12));
            root.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

            JLabel head = new JLabel(editId == null ? "Create Attendance" : "Edit Attendance");
            head.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 14));
            root.add(head, BorderLayout.NORTH);

            // Form panel
            JPanel form = new JPanel(new GridBagLayout());
            GridBagConstraints gc = new GridBagConstraints();
            gc.insets = new Insets(6, 6, 6, 6);
            gc.fill = GridBagConstraints.HORIZONTAL;
            gc.weightx = 1;

            int r = 0;

            if (!usesEnrollment && !usesDirect) {
                JOptionPane.showMessageDialog(this,
                        "Attendance table schema is not supported.\nNeed enrollment_id OR (student_id + section_id).",
                        "Schema Error", JOptionPane.ERROR_MESSAGE);
            }

            // Enrollment UI (better UX)
            if (usesEnrollment) {
                JPanel enrollRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
                enrollRow.setOpaque(false);
                txtEnrollFilter.setToolTipText("Filter enrollment list (student / section / course)");
                JButton btnFilter = new JButton("Filter");

                btnFilter.addActionListener(ev -> loadEnrollmentCombo(txtEnrollFilter.getText()));
                btnReloadEnrollment.addActionListener(ev -> {
                    txtEnrollFilter.setText("");
                    loadEnrollmentCombo(null);
                });

                enrollRow.add(txtEnrollFilter);
                enrollRow.add(btnFilter);
                enrollRow.add(btnReloadEnrollment);

                addRow(form, gc, r++, "Enrollment Tools", enrollRow);

                // widen combo
                cbEnrollment.setPrototypeDisplayValue(new ComboItem(0, "202500123 - Name Surname / SEC01 / CENG101"));
                addRow(form, gc, r++, "Enrollment", cbEnrollment);

                loadEnrollmentCombo(null);

            } else if (usesDirect) {
                cbStudent.setPrototypeDisplayValue(new ComboItem(0, "202500123 - Name Surname"));
                cbSection.setPrototypeDisplayValue(new ComboItem(0, "CENG101 / SEC01"));

                addRow(form, gc, r++, "Student", cbStudent);
                addRow(form, gc, r++, "Section", cbSection);

                loadStudentCombo();
                loadSectionCombo();
            }

            // Date spinner
            JSpinner.DateEditor ed = new JSpinner.DateEditor(spDate, "yyyy-MM-dd");
            spDate.setEditor(ed);
            addRow(form, gc, r++, "Date", spDate);

            addRow(form, gc, r++, "Status", cbStatus);

            if (attDateCol == null) {
                spDate.setEnabled(false);
                spDate.setToolTipText("DB'de date kolonu bulunamadı.");
            }
            if (attStatusCol == null && attPresentCol == null) {
                cbStatus.setEnabled(false);
                cbStatus.setToolTipText("DB'de status/present kolonu yok. Bu alan kaydedilmeyecek.");
            }

            if (editId != null) fillEdit(editId, usesEnrollment, usesDirect);

            root.add(form, BorderLayout.CENTER);

            JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            JButton btnCancel = new JButton("Cancel");
            JButton btnSave = new JButton("Save");

            btnCancel.addActionListener(ev -> dispose());
            btnSave.addActionListener(ev -> onSave(usesEnrollment, usesDirect));

            actions.add(btnCancel);
            actions.add(btnSave);

            root.add(actions, BorderLayout.SOUTH);

            setContentPane(root);
            setSize(720, usesEnrollment ? 340 : 320);
            setLocationRelativeTo(owner);

            // Eğer enrollment hiç dolmazsa kullanıcıya açık mesaj:
            if (usesEnrollment && cbEnrollment.getItemCount() == 0) {
                JOptionPane.showMessageDialog(this,
                        "Enrollment list is empty.\n" +
                        "Possible causes:\n" +
                        " - enrollment / student / section tables are empty\n" +
                        " - schema column names mismatch\n" +
                        " - foreign keys do not match\n\n" +
                        "Check your DB data and column names.",
                        "No Enrollment Found", JOptionPane.WARNING_MESSAGE);
            }
        }

        private void addRow(JPanel p, GridBagConstraints gc, int row, String label, JComponent comp) {
            gc.gridy = row;

            gc.gridx = 0;
            gc.weightx = 0;
            JLabel l = new JLabel(label);
            l.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            p.add(l, gc);

            gc.gridx = 1;
            gc.weightx = 1;
            comp.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            p.add(comp, gc);
        }

        // FIX: Enrollment combobox SQL düzgün
        private void loadEnrollmentCombo(String filter) {
            cbEnrollment.removeAllItems();

            if (enrPkCol == null || enrStudentFkCol == null || enrSectionFkCol == null || stuPkCol == null || secPkCol == null) {
                return;
            }

            String studentNameExpr = buildStudentNameExpr("s");
            String secExpr = (secCodeCol != null) ? "sec." + secCodeCol : "CAST(sec." + secPkCol + " AS CHAR)";

            // >>>> KRİTİK FIX: CONCAT içindeki tırnaklar düzgün <<<<
            String labelExpr;
            if (stuNoCol != null) {
                labelExpr = "CONCAT(s." + stuNoCol + ", ' - ', " + studentNameExpr + ", ' / ', " + secExpr + ")";
            } else {
                labelExpr = "CONCAT(" + studentNameExpr + ", ' / ', " + secExpr + ")";
            }

            boolean canJoinCourse = (secCourseFkCol != null && crsPkCol != null && crsCodeCol != null);
            String joinCourse = canJoinCourse ? (" LEFT JOIN course c ON sec." + secCourseFkCol + " = c." + crsPkCol + " ") : "";
            String showExpr = canJoinCourse ? ("CONCAT(" + labelExpr + ", ' / ', c." + crsCodeCol + ")") : labelExpr;

            String base = "SELECT enr." + enrPkCol + ", " + showExpr +
                    " FROM enrollment enr" +
                    " JOIN student s ON enr." + enrStudentFkCol + " = s." + stuPkCol +
                    " JOIN section sec ON enr." + enrSectionFkCol + " = sec." + secPkCol +
                    joinCourse;

            // optional filter (client typed)
            boolean hasFilter = filter != null && !filter.trim().isEmpty();
            String sql = base;
            if (hasFilter) {
                String f = filter.trim().replace("'", ""); // basit injection kırpması
                List<String> like = new ArrayList<>();
                if (stuNoCol != null) like.add("s." + stuNoCol + " LIKE '%" + f + "%'");
                like.add(studentNameExpr + " LIKE '%" + f + "%'");
                like.add(secExpr + " LIKE '%" + f + "%'");
                if (canJoinCourse) like.add("c." + crsCodeCol + " LIKE '%" + f + "%'");
                sql += " WHERE (" + String.join(" OR ", like) + ")";
            }

            sql += " ORDER BY enr." + enrPkCol + " DESC";

            // HATA SESSİZCE YUTULMASIN: en azından dialog içinde göster
            try (Connection conn = DBConnection.getConnection();
                 Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery(sql)) {
                while (rs.next()) {
                    cbEnrollment.addItem(new ComboItem(rs.getInt(1), rs.getString(2)));
                }
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(this,
                        "Failed to load enrollment list.\n" + ex.getMessage(),
                        "DB Error", JOptionPane.ERROR_MESSAGE);
            }
        }

        private void loadStudentCombo() {
            cbStudent.removeAllItems();
            if (stuPkCol == null) return;

            String nameExpr = buildStudentNameExpr("s");
            String sql = "SELECT s." + stuPkCol + ", " +
                    (stuNoCol != null ? "CONCAT(s." + stuNoCol + ", ' - ', " + nameExpr + ")" : nameExpr) +
                    " FROM student s ORDER BY " + (stuNoCol != null ? "s." + stuNoCol : nameExpr);

            for (ComboItem it : fetchCombo(sql)) cbStudent.addItem(it);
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
                // En azından burada da görünür olsun (eskiden sessizdi)
                JOptionPane.showMessageDialog(this,
                        "Failed to load dropdown list.\n" + ex.getMessage(),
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

        private void fillEdit(int id, boolean usesEnrollment, boolean usesDirect) {
            String statusPart = "";
            if (attStatusCol != null) statusPart = ", a." + attStatusCol + " AS st";
            else if (attPresentCol != null) statusPart = ", a." + attPresentCol + " AS pres";

            String linkPart;
            if (usesEnrollment) linkPart = "a." + attEnrollmentFkCol + " AS link_id";
            else linkPart = "a." + attStudentFkCol + " AS sid, a." + attSectionFkCol + " AS secid";

            String sql = "SELECT " + linkPart + ", a." + attDateCol + " AS dt" + statusPart +
                    " FROM " + attTable + " a WHERE a." + attPkCol + "=?";

            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String dt = rs.getString("dt");
                        if (dt != null && !dt.isBlank()) {
                            // DB datetime gelebilir; ilk 10 karakteri alıp parse etmeye çalış
                            String cut = dt.trim();
                            if (cut.length() >= 10) cut = cut.substring(0, 10);
                            try {
                                Date d = DF.parse(cut);
                                spDate.setValue(d);
                            } catch (ParseException ignored) {}
                        }

                        if (usesEnrollment) {
                            selectComboById(cbEnrollment, rs.getInt("link_id"));
                        } else if (usesDirect) {
                            selectComboById(cbStudent, rs.getInt("sid"));
                            selectComboById(cbSection, rs.getInt("secid"));
                        }

                        if (attStatusCol != null) {
                            String st = rs.getString("st");
                            if (st != null) cbStatus.setSelectedItem(st);
                        } else if (attPresentCol != null) {
                            int p = rs.getInt("pres");
                            cbStatus.setSelectedItem(p == 1 ? "present" : "absent");
                        }
                    }
                }
            } catch (SQLException ignored) {}
        }

        private void onSave(boolean usesEnrollment, boolean usesDirect) {
            if (attDateCol != null && spDate.getValue() == null) {
                JOptionPane.showMessageDialog(this, "Date is required.");
                return;
            }

            Integer linkEnrollmentId = null;
            Integer sid = null;
            Integer secid = null;

            if (usesEnrollment) {
                ComboItem it = (ComboItem) cbEnrollment.getSelectedItem();
                if (it == null) { JOptionPane.showMessageDialog(this, "Enrollment is required."); return; }
                linkEnrollmentId = it.id;
            } else if (usesDirect) {
                ComboItem s = (ComboItem) cbStudent.getSelectedItem();
                ComboItem sec = (ComboItem) cbSection.getSelectedItem();
                if (s == null || sec == null) { JOptionPane.showMessageDialog(this, "Student and Section are required."); return; }
                sid = s.id;
                secid = sec.id;
            }

            String status = (String) cbStatus.getSelectedItem();

            String dateStr = DF.format((Date) spDate.getValue());

            try (Connection conn = DBConnection.getConnection()) {
                if (editId == null) {
                    insertRow(conn, usesEnrollment, usesDirect, linkEnrollmentId, sid, secid, dateStr, status);
                } else {
                    updateRow(conn, usesEnrollment, usesDirect, linkEnrollmentId, sid, secid, dateStr, status);
                }
            } catch (SQLException ex) {
                showError("Failed to save attendance.", ex);
                return;
            }

            saved = true;
            dispose();
        }

        private void insertRow(Connection conn, boolean usesEnrollment, boolean usesDirect,
                               Integer enrId, Integer sid, Integer secid, String date, String status) throws SQLException {

            List<String> cols = new ArrayList<>();
            List<Object> vals = new ArrayList<>();

            if (usesEnrollment) { cols.add(attEnrollmentFkCol); vals.add(enrId); }
            else { cols.add(attStudentFkCol); vals.add(sid); cols.add(attSectionFkCol); vals.add(secid); }

            if (attDateCol != null) { cols.add(attDateCol); vals.add(date); }

            if (attStatusCol != null) { cols.add(attStatusCol); vals.add(status); }
            else if (attPresentCol != null) { cols.add(attPresentCol); vals.add("present".equalsIgnoreCase(status) ? 1 : 0); }

            String placeholders = String.join(", ", cols.stream().map(x -> "?").toList());
            String sql = "INSERT INTO " + attTable + " (" + String.join(", ", cols) + ") VALUES (" + placeholders + ")";

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                for (int i = 0; i < vals.size(); i++) ps.setObject(i + 1, vals.get(i));
                ps.executeUpdate();
            }
        }

        private void updateRow(Connection conn, boolean usesEnrollment, boolean usesDirect,
                               Integer enrId, Integer sid, Integer secid, String date, String status) throws SQLException {

            List<String> sets = new ArrayList<>();
            List<Object> vals = new ArrayList<>();

            if (usesEnrollment) { sets.add(attEnrollmentFkCol + "=?"); vals.add(enrId); }
            else { sets.add(attStudentFkCol + "=?"); vals.add(sid); sets.add(attSectionFkCol + "=?"); vals.add(secid); }

            if (attDateCol != null) { sets.add(attDateCol + "=?"); vals.add(date); }

            if (attStatusCol != null) { sets.add(attStatusCol + "=?"); vals.add(status); }
            else if (attPresentCol != null) { sets.add(attPresentCol + "=?"); vals.add("present".equalsIgnoreCase(status) ? 1 : 0); }

            String sql = "UPDATE " + attTable + " SET " + String.join(", ", sets) + " WHERE " + attPkCol + "=?";

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                int i = 1;
                for (Object v : vals) ps.setObject(i++, v);
                ps.setInt(i, editId);
                ps.executeUpdate();
            }
        }
    }

    // ================= HELPERS =================
    private String buildStudentNameExpr(String alias) {
        if (stuFirstCol != null && stuLastCol != null)
            return "CONCAT(" + alias + "." + stuFirstCol + ", ' ', " + alias + "." + stuLastCol + ")";
        if (stuNameCol != null) return alias + "." + stuNameCol;
        if (stuFirstCol != null) return alias + "." + stuFirstCol;
        if (stuLastCol != null) return alias + "." + stuLastCol;
        return "CAST(" + alias + "." + stuPkCol + " AS CHAR)";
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
