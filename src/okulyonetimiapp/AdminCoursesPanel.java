package okulyonetimiapp;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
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
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.ListSelectionEvent;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;

public class AdminCoursesPanel extends JPanel {

    private DefaultTableModel tableModel;
    private JTable table;

    private JLabel lblSummary;
    private JTextField txtSearch;

    private JButton btnAdd, btnEdit, btnToggleActive, btnDelete, btnRefresh;

    public AdminCoursesPanel() {
        initUI();
        loadCourses(null);
    }

    // ================= UI =================
    private void initUI() {
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(0, 2, 6, 2));

        JLabel lblTitle = new JLabel("Courses");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        lblTitle.setForeground(new Color(15, 23, 42));

        JLabel lblHint = new JLabel("Admin • Manage course catalog");
        lblHint.setHorizontalAlignment(SwingConstants.RIGHT);
        lblHint.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblHint.setForeground(new Color(107, 114, 128));

        top.add(lblTitle, BorderLayout.WEST);
        top.add(lblHint, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        String[] cols = {
                "course_id", "department_id",
                "Dept", "Code", "Name", "Credit", "ECTS", "Th", "Lab", "Active"
        };
        tableModel = new DefaultTableModel(cols, 0);

        table = new JTable(tableModel) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        styleTable(table);
        hideColumn(table, 0);
        hideColumn(table, 1);

        DefaultTableCellRenderer center = new DefaultTableCellRenderer();
        center.setHorizontalAlignment(SwingConstants.CENTER);
        setCenterRenderer("Credit", center);
        setCenterRenderer("ECTS", center);
        setCenterRenderer("Th", center);
        setCenterRenderer("Lab", center);
        setCenterRenderer("Active", center);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        JPanel wrapper = new DashboardFrame.RoundedPanel(18);
        wrapper.setLayout(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.setBackground(new Color(255, 255, 255, 230));
        wrapper.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);

        JLabel lblTableTitle = new JLabel("Courses List");
        lblTableTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 15));
        lblTableTitle.setForeground(new Color(15, 23, 42));

        lblSummary = new JLabel(" ");
        lblSummary.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblSummary.setForeground(new Color(107, 114, 128));

        JPanel leftHeader = new JPanel(new BorderLayout());
        leftHeader.setOpaque(false);
        leftHeader.add(lblTableTitle, BorderLayout.NORTH);
        leftHeader.add(lblSummary, BorderLayout.SOUTH);

        header.add(leftHeader, BorderLayout.WEST);

        JPanel rightHeader = new JPanel();
        rightHeader.setOpaque(false);

        txtSearch = new JTextField(18);
        txtSearch.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        txtSearch.setToolTipText("Search: code/name/department");
        txtSearch.addActionListener(e -> loadCourses(txtSearch.getText()));

        JButton btnSearch = new JButton("Search");
        btnSearch.addActionListener(e -> loadCourses(txtSearch.getText()));

        btnAdd = new JButton("Add");
        btnEdit = new JButton("Edit");
        btnToggleActive = new JButton("Deactivate");
        btnDelete = new JButton("Delete");
        btnRefresh = new JButton("Refresh");

        btnAdd.addActionListener(this::onAdd);
        btnEdit.addActionListener(this::onEdit);
        btnToggleActive.addActionListener(this::onToggleActive);
        btnDelete.addActionListener(this::onDelete);
        btnRefresh.addActionListener(e -> { txtSearch.setText(""); loadCourses(null); });

        btnEdit.setEnabled(false);
        btnToggleActive.setEnabled(false);
        btnDelete.setEnabled(false);

        rightHeader.add(txtSearch);
        rightHeader.add(btnSearch);
        rightHeader.add(btnAdd);
        rightHeader.add(btnEdit);
        rightHeader.add(btnToggleActive);
        rightHeader.add(btnDelete);
        rightHeader.add(btnRefresh);

        header.add(rightHeader, BorderLayout.EAST);

        wrapper.add(header, BorderLayout.NORTH);
        wrapper.add(scroll, BorderLayout.CENTER);
        add(wrapper, BorderLayout.CENTER);

        table.getSelectionModel().addListSelectionListener(this::onSelectionChanged);
    }

    private void styleTable(JTable table) {
        table.setRowHeight(26);
        table.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setFillsViewportHeight(true);
        table.setSelectionBackground(new Color(219, 234, 254));
        table.setSelectionForeground(new Color(30, 64, 175));

        DefaultTableCellRenderer headerRenderer = new DefaultTableCellRenderer();
        headerRenderer.setOpaque(true);
        headerRenderer.setBackground(new Color(241, 245, 249));
        headerRenderer.setForeground(new Color(30, 64, 175));
        headerRenderer.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 13));
        headerRenderer.setHorizontalAlignment(SwingConstants.LEFT);
        headerRenderer.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));

        for (int i = 0; i < table.getColumnModel().getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setHeaderRenderer(headerRenderer);
        }
        table.getTableHeader().setReorderingAllowed(false);
    }

    private void hideColumn(JTable table, int viewIndex) {
        TableColumn col = table.getColumnModel().getColumn(viewIndex);
        col.setMinWidth(0);
        col.setMaxWidth(0);
        col.setPreferredWidth(0);
    }

    private void setCenterRenderer(String colName, DefaultTableCellRenderer renderer) {
        int viewIndex = table.getColumnModel().getColumnIndex(colName);
        table.getColumnModel().getColumn(viewIndex).setCellRenderer(renderer);
    }

    // ================= LOAD =================
    private void loadCourses(String keyword) {
        tableModel.setRowCount(0);

        String baseSql = """
                SELECT c.course_id,
                       c.department_id,
                       CONCAT(d.code, ' - ', d.name) AS dep_text,
                       c.code,
                       COALESCE(c.name_en, c.name_tr) AS course_name,
                       c.credit,
                       c.ects,
                       c.theoretical_hours,
                       c.lab_hours,
                       c.is_active
                FROM course c
                LEFT JOIN department d ON c.department_id = d.department_id
                """;

        boolean hasKey = keyword != null && !keyword.trim().isEmpty();
        String sql = hasKey
                ? baseSql + """
                    WHERE c.code LIKE ?
                       OR c.name_tr LIKE ?
                       OR c.name_en LIKE ?
                       OR d.code LIKE ?
                       OR d.name LIKE ?
                    ORDER BY c.code
                    """
                : baseSql + " ORDER BY c.code";

        int total = 0;
        int active = 0;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            if (hasKey) {
                String k = "%" + keyword.trim() + "%";
                ps.setString(1, k);
                ps.setString(2, k);
                ps.setString(3, k);
                ps.setString(4, k);
                ps.setString(5, k);
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    total++;
                    boolean isActive = rs.getInt("is_active") == 1;
                    if (isActive) active++;

                    tableModel.addRow(new Object[]{
                            rs.getInt("course_id"),
                            rs.getInt("department_id"),
                            rs.getString("dep_text"),
                            rs.getString("code"),
                            rs.getString("course_name"),
                            rs.getInt("credit"),
                            rs.getInt("ects"),
                            rs.getInt("theoretical_hours"),
                            rs.getInt("lab_hours"),
                            isActive ? "Yes" : "No"
                    });
                }
            }

        } catch (SQLException e) {
            showError("DB error while loading courses.", e);
        }

        lblSummary.setText(String.format("Total: %d   •   Active: %d", total, active));

        btnEdit.setEnabled(false);
        btnToggleActive.setEnabled(false);
        btnDelete.setEnabled(false);
        btnToggleActive.setText("Deactivate");
    }

    // ================= SELECTION =================
    private void onSelectionChanged(ListSelectionEvent e) {
        if (e.getValueIsAdjusting()) return;
        int row = table.getSelectedRow();
        boolean selected = row >= 0;

        btnEdit.setEnabled(selected);
        btnToggleActive.setEnabled(selected);
        btnDelete.setEnabled(selected);

        if (!selected) {
            btnToggleActive.setText("Deactivate");
            return;
        }

        String activeText = getValue(row, "Active");
        boolean isActive = "Yes".equalsIgnoreCase(activeText);
        btnToggleActive.setText(isActive ? "Deactivate" : "Activate");
    }

    // ================= ACTIONS =================
    private void onAdd(ActionEvent e) {
        CourseDialog dlg = new CourseDialog(SwingUtilities.getWindowAncestor(this), "Add Course", null);
        dlg.setVisible(true);
        if (dlg.saved) loadCourses(txtSearch.getText());
    }

    private void onEdit(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;

        int courseId = (Integer) table.getValueAt(row, 0);
        CourseDialog dlg = new CourseDialog(SwingUtilities.getWindowAncestor(this), "Edit Course", courseId);
        dlg.setVisible(true);
        if (dlg.saved) loadCourses(txtSearch.getText());
    }

    private void onToggleActive(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;

        int courseId = (Integer) table.getValueAt(row, 0);
        boolean currentlyActive = "Yes".equalsIgnoreCase(getValue(row, "Active"));

        String action = currentlyActive ? "deactivate" : "activate";
        int ok = JOptionPane.showConfirmDialog(
                this,
                "Are you sure you want to " + action + " this course?",
                "Confirm",
                JOptionPane.YES_NO_OPTION
        );
        if (ok != JOptionPane.YES_OPTION) return;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE course SET is_active = ? WHERE course_id = ?")) {
            ps.setInt(1, currentlyActive ? 0 : 1);
            ps.setInt(2, courseId);
            ps.executeUpdate();
            loadCourses(txtSearch.getText());
        } catch (SQLException ex) {
            showError("Failed to toggle course active status.", ex);
        }
    }

    private void onDelete(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;

        int courseId = (Integer) table.getValueAt(row, 0);

        int sections = count("SELECT COUNT(*) FROM section WHERE course_id = ?", courseId);
        if (sections > 0) {
            JOptionPane.showMessageDialog(this,
                    "Cannot delete this course.\nSections linked: " + sections,
                    "Blocked",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        int ok = JOptionPane.showConfirmDialog(this, "Delete this course?", "Confirm", JOptionPane.YES_NO_OPTION);
        if (ok != JOptionPane.YES_OPTION) return;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM course WHERE course_id = ?")) {
            ps.setInt(1, courseId);
            ps.executeUpdate();
            loadCourses(txtSearch.getText());
        } catch (SQLException ex) {
            showError("Failed to delete course.", ex);
        }
    }

    // ================= UTIL =================
    private String getValue(int viewRow, String columnName) {
        int viewIndex = table.getColumnModel().getColumnIndex(columnName);
        Object val = table.getValueAt(viewRow, viewIndex);
        return val == null ? "" : val.toString();
    }

    private int count(String sql, int id) {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) { if (rs.next()) return rs.getInt(1); }
        } catch (SQLException ignored) {}
        return 0;
    }

    private void showError(String msg, Exception e) {
        e.printStackTrace();
        JOptionPane.showMessageDialog(this, msg + "\n" + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
    }

    // ================= DIALOG =================
    private static class ComboItem {
        final int id; final String name;
        ComboItem(int id, String name) { this.id = id; this.name = name; }
        @Override public String toString() { return name; }
    }

    private class CourseDialog extends JDialog {
        boolean saved = false;
        Integer editCourseId;

        JComboBox<ComboItem> cbDepartment = new JComboBox<>();
        JTextField txtCode = new JTextField();
        JTextField txtNameTr = new JTextField();
        JTextField txtNameEn = new JTextField();

        JSpinner spCredit = new JSpinner(new SpinnerNumberModel(3, 0, 30, 1));
        JSpinner spEcts = new JSpinner(new SpinnerNumberModel(5, 0, 60, 1));
        JSpinner spTh = new JSpinner(new SpinnerNumberModel(3, 0, 30, 1));
        JSpinner spLab = new JSpinner(new SpinnerNumberModel(0, 0, 30, 1));
        JComboBox<String> cbActive = new JComboBox<>(new String[]{"Yes", "No"});

        CourseDialog(Window owner, String title, Integer editCourseId) {
            super(owner, title, ModalityType.APPLICATION_MODAL);
            this.editCourseId = editCourseId;

            buildUI();
            loadDepartments();

            if (editCourseId != null) fillEdit(editCourseId);

            setSize(620, 420);
            setLocationRelativeTo(owner);
        }

        private void buildUI() {
            JPanel root = new JPanel(new BorderLayout(0, 12));
            root.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

            JLabel head = new JLabel(editCourseId == null ? "Create Course" : "Edit Course");
            head.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 14));
            root.add(head, BorderLayout.NORTH);

            JPanel form = new JPanel(new GridBagLayout());
            GridBagConstraints gc = new GridBagConstraints();
            gc.insets = new Insets(6, 6, 6, 6);
            gc.fill = GridBagConstraints.HORIZONTAL;

            int r = 0;
            addRow(form, gc, r++, "Department", cbDepartment);
            addRow(form, gc, r++, "Code", txtCode);
            addRow(form, gc, r++, "Name (TR)", txtNameTr);
            addRow(form, gc, r++, "Name (EN)", txtNameEn);
            addRow(form, gc, r++, "Credit", spCredit);
            addRow(form, gc, r++, "ECTS", spEcts);
            addRow(form, gc, r++, "Theoretical Hours", spTh);
            addRow(form, gc, r++, "Lab Hours", spLab);
            addRow(form, gc, r++, "Active", cbActive);

            root.add(form, BorderLayout.CENTER);

            JPanel actions = new JPanel();
            JButton btnCancel = new JButton("Cancel");
            JButton btnSave = new JButton("Save");
            btnCancel.addActionListener(e -> dispose());
            btnSave.addActionListener(this::onSave);
            actions.add(btnCancel);
            actions.add(btnSave);

            root.add(actions, BorderLayout.SOUTH);
            setContentPane(root);
        }

        private void addRow(JPanel p, GridBagConstraints gc, int row, String label, JComponent comp) {
            gc.gridy = row;

            gc.gridx = 0; gc.weightx = 0;
            JLabel l = new JLabel(label);
            l.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            p.add(l, gc);

            gc.gridx = 1; gc.weightx = 1;
            comp.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            if (comp instanceof JTextField tf) tf.setPreferredSize(new Dimension(360, 28));
            p.add(comp, gc);
        }

        private void loadDepartments() {
            cbDepartment.removeAllItems();
            String sql = "SELECT department_id, CONCAT(code, ' - ', name) AS dep FROM department ORDER BY code";
            try (Connection conn = DBConnection.getConnection();
                 Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery(sql)) {
                while (rs.next()) {
                    cbDepartment.addItem(new ComboItem(rs.getInt(1), rs.getString(2)));
                }
            } catch (SQLException ex) {
                showError("Failed to load departments.", ex);
            }
        }

        private void selectComboById(JComboBox<ComboItem> combo, int id) {
            for (int i = 0; i < combo.getItemCount(); i++) {
                ComboItem it = combo.getItemAt(i);
                if (it != null && it.id == id) { combo.setSelectedIndex(i); return; }
            }
        }

        private void fillEdit(int courseId) {
            String sql = """
                    SELECT department_id, code, name_tr, name_en, credit, ects, theoretical_hours, lab_hours, is_active
                    FROM course
                    WHERE course_id = ?
                    """;
            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, courseId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        selectComboById(cbDepartment, rs.getInt("department_id"));
                        txtCode.setText(rs.getString("code"));
                        txtNameTr.setText(rs.getString("name_tr"));
                        txtNameEn.setText(rs.getString("name_en"));
                        spCredit.setValue(rs.getInt("credit"));
                        spEcts.setValue(rs.getInt("ects"));
                        spTh.setValue(rs.getInt("theoretical_hours"));
                        spLab.setValue(rs.getInt("lab_hours"));
                        cbActive.setSelectedItem(rs.getInt("is_active") == 1 ? "Yes" : "No");
                    }
                }
            } catch (SQLException ex) {
                showError("Failed to load course.", ex);
            }
        }

        private void onSave(ActionEvent e) {
            if (cbDepartment.getSelectedItem() == null) { JOptionPane.showMessageDialog(this, "Department is required."); return; }
            if (txtCode.getText().trim().isEmpty()) { JOptionPane.showMessageDialog(this, "Code is required."); return; }
            if (txtNameTr.getText().trim().isEmpty() && txtNameEn.getText().trim().isEmpty()) {
                JOptionPane.showMessageDialog(this, "At least one of Name(TR) or Name(EN) is required.");
                return;
            }

            ComboItem dep = (ComboItem) cbDepartment.getSelectedItem();

            String code = txtCode.getText().trim();
            String nameTr = txtNameTr.getText().trim().isEmpty() ? null : txtNameTr.getText().trim();
            String nameEn = txtNameEn.getText().trim().isEmpty() ? null : txtNameEn.getText().trim();

            int credit = ((Number) spCredit.getValue()).intValue();
            int ects = ((Number) spEcts.getValue()).intValue();
            int th = ((Number) spTh.getValue()).intValue();
            int lab = ((Number) spLab.getValue()).intValue();

            int isActive = "Yes".equalsIgnoreCase(String.valueOf(cbActive.getSelectedItem())) ? 1 : 0;

            try (Connection conn = DBConnection.getConnection()) {
                if (editCourseId == null) {
                    String ins = """
                            INSERT INTO course (department_id, code, name_tr, name_en, credit, ects, theoretical_hours, lab_hours, is_active)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                            """;
                    try (PreparedStatement ps = conn.prepareStatement(ins)) {
                        ps.setInt(1, dep.id);
                        ps.setString(2, code);
                        if (nameTr == null) ps.setNull(3, Types.VARCHAR); else ps.setString(3, nameTr);
                        if (nameEn == null) ps.setNull(4, Types.VARCHAR); else ps.setString(4, nameEn);
                        ps.setInt(5, credit);
                        ps.setInt(6, ects);
                        ps.setInt(7, th);
                        ps.setInt(8, lab);
                        ps.setInt(9, isActive);
                        ps.executeUpdate();
                    }
                } else {
                    String upd = """
                            UPDATE course
                            SET department_id=?, code=?, name_tr=?, name_en=?, credit=?, ects=?, theoretical_hours=?, lab_hours=?, is_active=?
                            WHERE course_id=?
                            """;
                    try (PreparedStatement ps = conn.prepareStatement(upd)) {
                        ps.setInt(1, dep.id);
                        ps.setString(2, code);
                        if (nameTr == null) ps.setNull(3, Types.VARCHAR); else ps.setString(3, nameTr);
                        if (nameEn == null) ps.setNull(4, Types.VARCHAR); else ps.setString(4, nameEn);
                        ps.setInt(5, credit);
                        ps.setInt(6, ects);
                        ps.setInt(7, th);
                        ps.setInt(8, lab);
                        ps.setInt(9, isActive);
                        ps.setInt(10, editCourseId);
                        ps.executeUpdate();
                    }
                }
            } catch (SQLException ex) {
                showError("Failed to save course.", ex);
                return;
            }

            saved = true;
            dispose();
        }
    }
}