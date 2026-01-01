package okulyonetimiapp;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.event.ListSelectionEvent;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

public class AdminTeachersPanel extends JPanel {

    private DefaultTableModel tableModel;
    private JTable table;

    private JLabel lblSummary;
    private JTextField txtSearch;

    private JButton btnAdd;
    private JButton btnEdit;
    private JButton btnToggleActive;
    private JButton btnRefresh;

    public AdminTeachersPanel() {
        initUI();
        loadTeachers(null);
    }

    // ================= UI =================
    private void initUI() {
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));

        // Üst başlık bar
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(0, 2, 6, 2));

        JLabel lblTitle = new JLabel("Teachers");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        lblTitle.setForeground(new Color(15, 23, 42));

        JLabel lblHint = new JLabel("Admin • Manage teacher records");
        lblHint.setHorizontalAlignment(SwingConstants.RIGHT);
        lblHint.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblHint.setForeground(new Color(107, 114, 128));

        top.add(lblTitle, BorderLayout.WEST);
        top.add(lblHint, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        // Tablo modeli (ilk iki kolon hidden id)
        String[] cols = {
                "teacher_id", "user_id",
                "Staff No", "Name", "Title", "Department", "Office", "Phone", "Email", "Username", "Active"
        };
        tableModel = new DefaultTableModel(cols, 0);

        table = new JTable(tableModel) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        styleTable(table);

        // Hidden kolonlar: teacher_id, user_id
        hideColumn(table, 0);
        hideColumn(table, 1);

        // Ortala: Active
        DefaultTableCellRenderer center = new DefaultTableCellRenderer();
        center.setHorizontalAlignment(SwingConstants.CENTER);
        setCenterRenderer("Active", center);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        // Beyaz kart görünümü
        JPanel wrapper = new DashboardFrame.RoundedPanel(18);
        wrapper.setLayout(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.setBackground(new Color(255, 255, 255, 230));
        wrapper.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        // Header: başlık + summary + search + aksiyonlar
        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);

        JLabel lblTableTitle = new JLabel("Teachers List");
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
        txtSearch.setToolTipText("Search: staff no / name / username");
        txtSearch.addActionListener(e -> loadTeachers(txtSearch.getText()));

        JButton btnSearch = new JButton("Search");
        btnSearch.addActionListener(e -> loadTeachers(txtSearch.getText()));

        btnAdd = new JButton("Add");
        btnEdit = new JButton("Edit");
        btnToggleActive = new JButton("Deactivate");
        btnRefresh = new JButton("Refresh");

        btnAdd.addActionListener(this::onAdd);
        btnEdit.addActionListener(this::onEdit);
        btnToggleActive.addActionListener(this::onToggleActive);
        btnRefresh.addActionListener(e -> {
            txtSearch.setText("");
            loadTeachers(null);
        });

        btnEdit.setEnabled(false);
        btnToggleActive.setEnabled(false);

        rightHeader.add(txtSearch);
        rightHeader.add(btnSearch);
        rightHeader.add(btnAdd);
        rightHeader.add(btnEdit);
        rightHeader.add(btnToggleActive);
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
        var col = table.getColumnModel().getColumn(viewIndex);
        col.setMinWidth(0);
        col.setMaxWidth(0);
        col.setPreferredWidth(0);
    }

    private void setCenterRenderer(String colName, DefaultTableCellRenderer renderer) {
        int viewIndex = table.getColumnModel().getColumnIndex(colName);
        table.getColumnModel().getColumn(viewIndex).setCellRenderer(renderer);
    }

    // ================= LOAD =================
    private void loadTeachers(String keyword) {
        tableModel.setRowCount(0);

        String baseSql = """
                SELECT t.teacher_id,
                       t.user_id,
                       t.staff_no,
                       CONCAT(t.first_name, ' ', t.last_name) AS full_name,
                       t.title,
                       d.name AS department_name,
                       cl.building,
                       cl.code AS office_code,
                       t.phone_ext,
                       COALESCE(u.email, t.email) AS email,
                       u.username,
                       u.is_active
                FROM teacher t
                LEFT JOIN department d ON t.department_id = d.department_id
                LEFT JOIN classroom  cl ON t.office_room_id = cl.classroom_id
                LEFT JOIN users u ON t.user_id = u.user_id
                """;

        boolean hasKey = keyword != null && !keyword.trim().isEmpty();
        String sql = hasKey
                ? baseSql + """
                    WHERE t.staff_no LIKE ?
                       OR CONCAT(t.first_name, ' ', t.last_name) LIKE ?
                       OR u.username LIKE ?
                    ORDER BY t.teacher_id DESC
                    """
                : baseSql + " ORDER BY t.teacher_id DESC";

        int total = 0;
        int activeUsers = 0;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            if (hasKey) {
                String k = "%" + keyword.trim() + "%";
                ps.setString(1, k);
                ps.setString(2, k);
                ps.setString(3, k);
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    total++;
                    boolean isActive = rs.getInt("is_active") == 1;
                    if (isActive) activeUsers++;

                    String office = "-";
                    String building = rs.getString("building");
                    String code = rs.getString("office_code");
                    if (building != null && code != null) office = building + " / " + code;
                    else if (code != null) office = code;

                    tableModel.addRow(new Object[]{
                            rs.getInt("teacher_id"),
                            rs.getInt("user_id"),
                            rs.getString("staff_no"),
                            rs.getString("full_name"),
                            rs.getString("title"),
                            rs.getString("department_name"),
                            office,
                            rs.getString("phone_ext"),
                            rs.getString("email"),
                            rs.getString("username"),
                            isActive ? "Yes" : "No"
                    });
                }
            }

        } catch (SQLException e) {
            showError("DB error while loading teachers.", e);
        }

        lblSummary.setText(String.format("Total: %d   •   Active Users: %d", total, activeUsers));

        btnEdit.setEnabled(false);
        btnToggleActive.setEnabled(false);
        btnToggleActive.setText("Deactivate");
    }

    // ================= SELECTION =================
    private void onSelectionChanged(ListSelectionEvent e) {
        if (e.getValueIsAdjusting()) return;

        int row = table.getSelectedRow();
        boolean selected = row >= 0;

        btnEdit.setEnabled(selected);
        btnToggleActive.setEnabled(selected);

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
        TeacherDialog dialog = new TeacherDialog(
                SwingUtilities.getWindowAncestor(this),
                "Add Teacher",
                true,
                null
        );
        dialog.setVisible(true);

        if (dialog.isSaved()) {
            loadTeachers(txtSearch.getText());
        }
    }

    private void onEdit(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;

        TeacherRow data = readSelectedRow(row);

        TeacherDialog dialog = new TeacherDialog(
                SwingUtilities.getWindowAncestor(this),
                "Edit Teacher",
                false,
                data
        );
        dialog.setVisible(true);

        if (dialog.isSaved()) {
            loadTeachers(txtSearch.getText());
        }
    }

    private void onToggleActive(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;

        TeacherRow data = readSelectedRow(row);
        boolean isActive = "Yes".equalsIgnoreCase(data.active);

        String action = isActive ? "deactivate" : "activate";
        int ok = JOptionPane.showConfirmDialog(
                this,
                "Are you sure you want to " + action + " this teacher user?",
                "Confirm",
                JOptionPane.YES_NO_OPTION
        );
        if (ok != JOptionPane.YES_OPTION) return;

        toggleUserActive(data.userId, isActive);
        loadTeachers(txtSearch.getText());
    }

    // ================= DB OPS =================
    private void toggleUserActive(int userId, boolean currentlyActive) {
        String sqlUser = "UPDATE users SET is_active = ? WHERE user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sqlUser)) {
            ps.setInt(1, currentlyActive ? 0 : 1);
            ps.setInt(2, userId);
            ps.executeUpdate();
        } catch (SQLException ex) {
            showError("Failed to toggle active status.", ex);
        }
    }

    private void createTeacherWithUser(
            String username, String tempPassword, String email,
            String staffNo, String firstName, String lastName,
            String title, int departmentId, Integer officeRoomId, String phoneExt
    ) {
        // NOT: users tablon farklıysa burayı uyarlarsın.
        String sqlUser = """
                INSERT INTO users (username, password_hash, email, role, is_active, created_at)
                VALUES (?, ?, ?, 'Teacher', 1, NOW())
                """;

        String sqlTeacher = """
                INSERT INTO teacher (user_id, staff_no, first_name, last_name, title,
                                     department_id, office_room_id, phone_ext, email)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);

            int newUserId;

            try (PreparedStatement ps = conn.prepareStatement(sqlUser, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, username);
                ps.setString(2, tempPassword); // ödev için düz (normalde hash)
                if (email == null) ps.setNull(3, Types.VARCHAR);
                else ps.setString(3, email);

                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) throw new SQLException("User ID not generated.");
                    newUserId = keys.getInt(1);
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(sqlTeacher)) {
                ps.setInt(1, newUserId);
                ps.setString(2, staffNo);
                ps.setString(3, firstName);
                ps.setString(4, lastName);
                ps.setString(5, title);
                ps.setInt(6, departmentId);

                if (officeRoomId == null) ps.setNull(7, Types.INTEGER);
                else ps.setInt(7, officeRoomId);

                if (phoneExt == null) ps.setNull(8, Types.VARCHAR);
                else ps.setString(8, phoneExt);

                if (email == null) ps.setNull(9, Types.VARCHAR);
                else ps.setString(9, email);

                ps.executeUpdate();
            }

            conn.commit();

        } catch (SQLException ex) {
            showError("Failed to create teacher.", ex);
        }
    }

    private void updateTeacherProfile(
            int teacherId, int userId,
            String staffNo, String firstName, String lastName,
            String title, int departmentId, Integer officeRoomId, String phoneExt, String email
    ) {
        String sqlTeacher = """
                UPDATE teacher
                SET staff_no = ?,
                    first_name = ?,
                    last_name  = ?,
                    title = ?,
                    department_id = ?,
                    office_room_id = ?,
                    phone_ext = ?,
                    email = ?
                WHERE teacher_id = ?
                """;

        String sqlUser = "UPDATE users SET email = ? WHERE user_id = ?";

        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);

            try (PreparedStatement ps = conn.prepareStatement(sqlTeacher)) {
                ps.setString(1, staffNo);
                ps.setString(2, firstName);
                ps.setString(3, lastName);
                ps.setString(4, title);
                ps.setInt(5, departmentId);

                if (officeRoomId == null) ps.setNull(6, Types.INTEGER);
                else ps.setInt(6, officeRoomId);

                if (phoneExt == null) ps.setNull(7, Types.VARCHAR);
                else ps.setString(7, phoneExt);

                if (email == null) ps.setNull(8, Types.VARCHAR);
                else ps.setString(8, email);

                ps.setInt(9, teacherId);
                ps.executeUpdate();
            }

            try (PreparedStatement ps = conn.prepareStatement(sqlUser)) {
                if (email == null) ps.setNull(1, Types.VARCHAR);
                else ps.setString(1, email);
                ps.setInt(2, userId);
                ps.executeUpdate();
            }

            conn.commit();

        } catch (SQLException ex) {
            showError("Failed to update teacher.", ex);
        }
    }

    // ================= UTIL =================
    private String getValue(int viewRow, String columnName) {
        int viewIndex = table.getColumnModel().getColumnIndex(columnName);
        Object val = table.getValueAt(viewRow, viewIndex);
        return val == null ? "" : val.toString();
    }

    private int getHiddenInt(int viewRow, int hiddenViewIndex) {
        Object val = table.getValueAt(viewRow, hiddenViewIndex);
        if (val instanceof Integer) return (Integer) val;
        return Integer.parseInt(String.valueOf(val));
    }

    private TeacherRow readSelectedRow(int viewRow) {
        TeacherRow r = new TeacherRow();
        r.teacherId = getHiddenInt(viewRow, 0);
        r.userId = getHiddenInt(viewRow, 1);
        r.staffNo = getValue(viewRow, "Staff No");
        r.fullName = getValue(viewRow, "Name");
        r.title = getValue(viewRow, "Title");
        r.department = getValue(viewRow, "Department");
        r.office = getValue(viewRow, "Office");
        r.phone = getValue(viewRow, "Phone");
        r.email = getValue(viewRow, "Email");
        r.username = getValue(viewRow, "Username");
        r.active = getValue(viewRow, "Active");
        return r;
    }

    private void showError(String msg, Exception e) {
        e.printStackTrace();
        JOptionPane.showMessageDialog(
                this,
                msg + "\n" + e.getMessage(),
                "Error",
                JOptionPane.ERROR_MESSAGE
        );
    }

    // ================= INNER TYPES =================
    private static class TeacherRow {
        int teacherId;
        int userId;
        String staffNo;
        String fullName;
        String title;
        String department;
        String office;
        String phone;
        String email;
        String username;
        String active;
    }

    private static class ComboItem {
        final int id;
        final String name;

        ComboItem(int id, String name) {
            this.id = id;
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    // ================= DIALOG =================
    private class TeacherDialog extends JDialog {
        private final boolean addMode;
        private boolean saved = false;
        private final TeacherRow editData;

        private JTextField txtUsername;
        private JPasswordField txtPassword;
        private JTextField txtEmail;

        private JTextField txtStaffNo;
        private JTextField txtFirstName;
        private JTextField txtLastName;
        private JTextField txtTitle;
        private JTextField txtPhone;

        private JComboBox<ComboItem> cbDepartment;
        private JComboBox<ComboItem> cbOfficeRoom; // classroom

        TeacherDialog(java.awt.Window owner, String title, boolean addMode, TeacherRow editData) {
            super(owner, title, ModalityType.APPLICATION_MODAL);
            this.addMode = addMode;
            this.editData = editData;

            buildUI();
            loadCombos();

            if (!addMode && editData != null) {
                fillEdit(editData);
            }

            setSize(520, addMode ? 520 : 470);
            setLocationRelativeTo(owner);
        }

        boolean isSaved() { return saved; }

        private void buildUI() {
            JPanel root = new JPanel(new BorderLayout(0, 12));
            root.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

            JLabel lbl = new JLabel(addMode ? "Create new teacher (User + Teacher)" : "Edit teacher profile");
            lbl.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 14));
            root.add(lbl, BorderLayout.NORTH);

            JPanel form = new JPanel(new GridBagLayout());
            GridBagConstraints gc = new GridBagConstraints();
            gc.insets = new Insets(6, 6, 6, 6);
            gc.fill = GridBagConstraints.HORIZONTAL;
            gc.weightx = 1;

            int r = 0;

            txtUsername = new JTextField();
            txtPassword = new JPasswordField();
            txtEmail = new JTextField();

            if (addMode) {
                addRow(form, gc, r++, "Username", txtUsername);
                addRow(form, gc, r++, "Temp Password", txtPassword);
                addRow(form, gc, r++, "Email", txtEmail);
            } else {
                addRow(form, gc, r++, "Username (read-only)", txtUsername);
                txtUsername.setEnabled(false);
                addRow(form, gc, r++, "Email", txtEmail);
            }

            txtStaffNo = new JTextField();
            txtFirstName = new JTextField();
            txtLastName = new JTextField();
            txtTitle = new JTextField();
            txtPhone = new JTextField();

            cbDepartment = new JComboBox<>();
            cbOfficeRoom = new JComboBox<>();

            addRow(form, gc, r++, "Staff No", txtStaffNo);
            addRow(form, gc, r++, "First Name", txtFirstName);
            addRow(form, gc, r++, "Last Name", txtLastName);
            addRow(form, gc, r++, "Title", txtTitle);
            addRow(form, gc, r++, "Department", cbDepartment);
            addRow(form, gc, r++, "Office Room", cbOfficeRoom);
            addRow(form, gc, r++, "Phone Ext", txtPhone);

            root.add(form, BorderLayout.CENTER);

            JPanel actions = new JPanel();
            JButton btnCancel = new JButton("Cancel");
            JButton btnSave = new JButton("Save");
            btnSave.setCursor(new Cursor(Cursor.HAND_CURSOR));
            btnCancel.addActionListener(e -> dispose());
            btnSave.addActionListener(this::onSave);

            actions.add(btnCancel);
            actions.add(btnSave);

            root.add(actions, BorderLayout.SOUTH);
            setContentPane(root);
        }

        private void addRow(JPanel panel, GridBagConstraints gc, int row, String label, JComponent comp) {
            gc.gridy = row;

            gc.gridx = 0;
            gc.weightx = 0;
            JLabel l = new JLabel(label);
            l.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            panel.add(l, gc);

            gc.gridx = 1;
            gc.weightx = 1;
            comp.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            panel.add(comp, gc);
        }

        private void loadCombos() {
            cbDepartment.removeAllItems();
            cbOfficeRoom.removeAllItems();

            for (ComboItem d : fetchDepartments()) cbDepartment.addItem(d);
            for (ComboItem c : fetchClassrooms()) cbOfficeRoom.addItem(c);
        }

        private void fillEdit(TeacherRow d) {
            txtUsername.setText(d.username);

            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement("""
                         SELECT t.staff_no, t.first_name, t.last_name, t.title,
                                t.department_id, t.office_room_id, t.phone_ext,
                                COALESCE(u.email, t.email) AS email
                         FROM teacher t
                         LEFT JOIN users u ON t.user_id = u.user_id
                         WHERE t.teacher_id = ?
                         """)) {

                ps.setInt(1, d.teacherId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        txtStaffNo.setText(rs.getString("staff_no"));
                        txtFirstName.setText(rs.getString("first_name"));
                        txtLastName.setText(rs.getString("last_name"));
                        txtTitle.setText(rs.getString("title"));
                        txtPhone.setText(rs.getString("phone_ext"));
                        txtEmail.setText(rs.getString("email"));

                        selectComboById(cbDepartment, rs.getInt("department_id"));

                        int officeId = rs.getInt("office_room_id");
                        if (rs.wasNull()) {
                            cbOfficeRoom.setSelectedIndex(-1);
                        } else {
                            selectComboById(cbOfficeRoom, officeId);
                        }
                    }
                }
            } catch (SQLException ex) {
                showError("Failed to load teacher detail.", ex);
            }
        }

        private void selectComboById(JComboBox<ComboItem> combo, int id) {
            for (int i = 0; i < combo.getItemCount(); i++) {
                ComboItem it = combo.getItemAt(i);
                if (it != null && it.id == id) {
                    combo.setSelectedIndex(i);
                    return;
                }
            }
        }

        private void onSave(ActionEvent e) {
            if (addMode) {
                if (txtUsername.getText().trim().isEmpty()) {
                    JOptionPane.showMessageDialog(this, "Username is required.");
                    return;
                }
                if (txtPassword.getPassword().length == 0) {
                    JOptionPane.showMessageDialog(this, "Temp password is required.");
                    return;
                }
            }

            if (txtStaffNo.getText().trim().isEmpty()) {
                JOptionPane.showMessageDialog(this, "Staff No is required.");
                return;
            }
            if (txtFirstName.getText().trim().isEmpty() || txtLastName.getText().trim().isEmpty()) {
                JOptionPane.showMessageDialog(this, "First/Last name is required.");
                return;
            }
            if (cbDepartment.getSelectedItem() == null) {
                JOptionPane.showMessageDialog(this, "Department is required.");
                return;
            }

            ComboItem dep = (ComboItem) cbDepartment.getSelectedItem();
            ComboItem office = (ComboItem) cbOfficeRoom.getSelectedItem(); // optional
            Integer officeId = (office == null) ? null : office.id;

            String email = txtEmail.getText().trim().isEmpty() ? null : txtEmail.getText().trim();
            String phone = txtPhone.getText().trim().isEmpty() ? null : txtPhone.getText().trim();

            if (addMode) {
                String username = txtUsername.getText().trim();
                String password = new String(txtPassword.getPassword());
                createTeacherWithUser(
                        username, password, email,
                        txtStaffNo.getText().trim(),
                        txtFirstName.getText().trim(),
                        txtLastName.getText().trim(),
                        txtTitle.getText().trim(),
                        dep.id, officeId, phone
                );
            } else {
                updateTeacherProfile(
                        editData.teacherId,
                        editData.userId,
                        txtStaffNo.getText().trim(),
                        txtFirstName.getText().trim(),
                        txtLastName.getText().trim(),
                        txtTitle.getText().trim(),
                        dep.id, officeId, phone, email
                );
            }

            saved = true;
            dispose();
        }
    }

    private List<ComboItem> fetchDepartments() {
        List<ComboItem> list = new ArrayList<>();
        String sql = "SELECT department_id, name FROM department ORDER BY name";
        try (Connection conn = DBConnection.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new ComboItem(rs.getInt("department_id"), rs.getString("name")));
            }
        } catch (SQLException e) {
            showError("Failed to load departments.", e);
        }
        return list;
    }

    private List<ComboItem> fetchClassrooms() {
        List<ComboItem> list = new ArrayList<>();
        // Office listesi için classroom kullanıyoruz (building/code)
        String sql = "SELECT classroom_id, building, code FROM classroom ORDER BY building, code";
        try (Connection conn = DBConnection.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                int id = rs.getInt("classroom_id");
                String building = rs.getString("building");
                String code = rs.getString("code");
                String name = (building != null ? building + " / " : "") + (code != null ? code : ("Room#" + id));
                list.add(new ComboItem(id, name));
            }
        } catch (SQLException e) {
            // classroom yoksa bile panel çökmeyip sadece boş kalsın
            // (istersen burada mesaj da gösteririz)
        }
        return list;
    }
}
