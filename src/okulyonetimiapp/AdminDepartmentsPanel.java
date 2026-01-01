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
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.ListSelectionEvent;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;

public class AdminDepartmentsPanel extends JPanel {

    private DefaultTableModel tableModel;
    private JTable table;

    private JLabel lblSummary;
    private JTextField txtSearch;

    private JButton btnAdd, btnEdit, btnDelete, btnRefresh;

    public AdminDepartmentsPanel() {
        initUI();
        loadDepartments(null);
    }

    // ================= UI =================
    private void initUI() {
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(0, 2, 6, 2));

        JLabel lblTitle = new JLabel("Departments");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        lblTitle.setForeground(new Color(15, 23, 42));

        JLabel lblHint = new JLabel("Admin • Manage department records");
        lblHint.setHorizontalAlignment(SwingConstants.RIGHT);
        lblHint.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblHint.setForeground(new Color(107, 114, 128));

        top.add(lblTitle, BorderLayout.WEST);
        top.add(lblHint, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        String[] cols = {"department_id", "Code", "Name"};
        tableModel = new DefaultTableModel(cols, 0);

        table = new JTable(tableModel) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        styleTable(table);
        hideColumn(table, 0);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        JPanel wrapper = new DashboardFrame.RoundedPanel(18);
        wrapper.setLayout(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.setBackground(new Color(255, 255, 255, 230));
        wrapper.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);

        JLabel lblTableTitle = new JLabel("Departments List");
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
        txtSearch.setToolTipText("Search: code / name");
        txtSearch.addActionListener(e -> loadDepartments(txtSearch.getText()));

        JButton btnSearch = new JButton("Search");
        btnSearch.addActionListener(e -> loadDepartments(txtSearch.getText()));

        btnAdd = new JButton("Add");
        btnEdit = new JButton("Edit");
        btnDelete = new JButton("Delete");
        btnRefresh = new JButton("Refresh");

        btnAdd.addActionListener(this::onAdd);
        btnEdit.addActionListener(this::onEdit);
        btnDelete.addActionListener(this::onDelete);
        btnRefresh.addActionListener(e -> { txtSearch.setText(""); loadDepartments(null); });

        btnEdit.setEnabled(false);
        btnDelete.setEnabled(false);

        rightHeader.add(txtSearch);
        rightHeader.add(btnSearch);
        rightHeader.add(btnAdd);
        rightHeader.add(btnEdit);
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

    // ================= LOAD =================
    private void loadDepartments(String keyword) {
        tableModel.setRowCount(0);

        String baseSql = """
                SELECT department_id, code, name
                FROM department
                """;

        boolean hasKey = keyword != null && !keyword.trim().isEmpty();
        String sql = hasKey
                ? baseSql + """
                    WHERE code LIKE ?
                       OR name LIKE ?
                    ORDER BY code
                    """
                : baseSql + " ORDER BY code";

        int total = 0;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            if (hasKey) {
                String k = "%" + keyword.trim() + "%";
                ps.setString(1, k);
                ps.setString(2, k);
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    total++;
                    tableModel.addRow(new Object[]{
                            rs.getInt("department_id"),
                            rs.getString("code"),
                            rs.getString("name")
                    });
                }
            }
        } catch (SQLException e) {
            showError("DB error while loading departments.", e);
        }

        lblSummary.setText("Total: " + total);

        btnEdit.setEnabled(false);
        btnDelete.setEnabled(false);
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
        DepartmentDialog dlg = new DepartmentDialog(SwingUtilities.getWindowAncestor(this), "Add Department", null);
        dlg.setVisible(true);
        if (dlg.saved) loadDepartments(txtSearch.getText());
    }

    private void onEdit(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;

        int departmentId = (Integer) table.getValueAt(row, 0);
        DepartmentDialog dlg = new DepartmentDialog(SwingUtilities.getWindowAncestor(this), "Edit Department", departmentId);
        dlg.setVisible(true);
        if (dlg.saved) loadDepartments(txtSearch.getText());
    }

    private void onDelete(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;

        int departmentId = (Integer) table.getValueAt(row, 0);

        int courseCount = count("SELECT COUNT(*) FROM course WHERE department_id = ?", departmentId);
        if (courseCount > 0) {
            JOptionPane.showMessageDialog(this,
                    "Cannot delete this department.\nCourses linked: " + courseCount,
                    "Blocked",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        int ok = JOptionPane.showConfirmDialog(this, "Delete this department?", "Confirm", JOptionPane.YES_NO_OPTION);
        if (ok != JOptionPane.YES_OPTION) return;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM department WHERE department_id = ?")) {
            ps.setInt(1, departmentId);
            ps.executeUpdate();
            loadDepartments(txtSearch.getText());
        } catch (SQLException ex) {
            showError("Failed to delete department.", ex);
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

    private void showError(String msg, Exception e) {
        e.printStackTrace();
        JOptionPane.showMessageDialog(this, msg + "\n" + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
    }

    // ================= DIALOG =================
    private class DepartmentDialog extends JDialog {
        boolean saved = false;
        Integer editDepartmentId;

        JTextField txtCode = new JTextField();
        JTextField txtName = new JTextField();

        DepartmentDialog(Window owner, String title, Integer editDepartmentId) {
            super(owner, title, ModalityType.APPLICATION_MODAL);
            this.editDepartmentId = editDepartmentId;

            buildUI();

            if (editDepartmentId != null) fillEdit(editDepartmentId);

            setSize(480, 220);
            setLocationRelativeTo(owner);
        }

        private void buildUI() {
            JPanel root = new JPanel(new BorderLayout(0, 12));
            root.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

            JLabel head = new JLabel(editDepartmentId == null ? "Create Department" : "Edit Department");
            head.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 14));
            root.add(head, BorderLayout.NORTH);

            JPanel form = new JPanel(new GridBagLayout());
            GridBagConstraints gc = new GridBagConstraints();
            gc.insets = new Insets(6, 6, 6, 6);
            gc.fill = GridBagConstraints.HORIZONTAL;

            int r = 0;
            addRow(form, gc, r++, "Code", txtCode);
            addRow(form, gc, r++, "Name", txtName);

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
            p.add(comp, gc);
        }

        private void fillEdit(int departmentId) {
            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement("SELECT code, name FROM department WHERE department_id = ?")) {
                ps.setInt(1, departmentId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        txtCode.setText(rs.getString("code"));
                        txtName.setText(rs.getString("name"));
                    }
                }
            } catch (SQLException ex) {
                showError("Failed to load department.", ex);
            }
        }

        private void onSave(ActionEvent e) {
            String code = txtCode.getText().trim();
            String name = txtName.getText().trim();

            if (code.isEmpty()) { JOptionPane.showMessageDialog(this, "Code is required."); return; }
            if (name.isEmpty()) { JOptionPane.showMessageDialog(this, "Name is required."); return; }

            try (Connection conn = DBConnection.getConnection()) {
                if (editDepartmentId == null) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO department (code, name) VALUES (?, ?)")) {
                        ps.setString(1, code);
                        ps.setString(2, name);
                        ps.executeUpdate();
                    }
                } else {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE department SET code=?, name=? WHERE department_id=?")) {
                        ps.setString(1, code);
                        ps.setString(2, name);
                        ps.setInt(3, editDepartmentId);
                        ps.executeUpdate();
                    }
                }
            } catch (SQLException ex) {
                showError("Failed to save department.", ex);
                return;
            }

            saved = true;
            dispose();
        }
    }
}
