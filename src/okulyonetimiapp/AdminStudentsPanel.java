package okulyonetimiapp;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.sql.*;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.event.ListSelectionEvent;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

public class AdminStudentsPanel extends JPanel {

    private DefaultTableModel tableModel;
    private JTable table;

    private JLabel lblSummary;
    private JTextField txtSearch;

    private JButton btnAdd;
    private JButton btnEdit;
    private JButton btnToggleActive;
    private JButton btnRefresh;

    public AdminStudentsPanel() {
        initUI();
        loadStudents(null);
    }

    // ================= UI =================
    private void initUI() {
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));

        // Üst bar: başlık + hint
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(0, 2, 6, 2));

        JLabel lblTitle = new JLabel("Students");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        lblTitle.setForeground(new Color(15, 23, 42));

        JLabel lblHint = new JLabel("Admin • Manage student records");
        lblHint.setHorizontalAlignment(SwingConstants.RIGHT);
        lblHint.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblHint.setForeground(new Color(107, 114, 128));

        top.add(lblTitle, BorderLayout.WEST);
        top.add(lblHint, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        // Tablo modeli (ilk iki kolon hidden id)
        String[] cols = {
                "student_id", "user_id",
                "Student No", "Name", "Department", "Program",
                "Class", "Registration Year", "Status", "Username", "Active"
        };
        tableModel = new DefaultTableModel(cols, 0);

        table = new JTable(tableModel) {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        };
        styleTable(table);

        // Hidden kolonlar: student_id, user_id
        hideColumn(table, 0);
        hideColumn(table, 1);

        // Sayısal kolonları ortala
        DefaultTableCellRenderer center = new DefaultTableCellRenderer();
        center.setHorizontalAlignment(SwingConstants.CENTER);
        setCenterRenderer("Class", center);
        setCenterRenderer("Registration Year", center);
        setCenterRenderer("Active", center);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        // Beyaz kart (wrapper)
        JPanel wrapper = new DashboardFrame.RoundedPanel(18);
        wrapper.setLayout(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.setBackground(new Color(255, 255, 255, 230));
        wrapper.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        // Wrapper header: "Students List" + toolbar + search
        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);

        JLabel lblTableTitle = new JLabel("Students List");
        lblTableTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 15));
        lblTableTitle.setForeground(new Color(15, 23, 42));

        lblSummary = new JLabel(" ");
        lblSummary.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblSummary.setForeground(new Color(107, 114, 128));
        lblSummary.setHorizontalAlignment(SwingConstants.LEFT);

        JPanel leftHeader = new JPanel(new BorderLayout());
        leftHeader.setOpaque(false);
        leftHeader.add(lblTableTitle, BorderLayout.NORTH);
        leftHeader.add(lblSummary, BorderLayout.SOUTH);

        header.add(leftHeader, BorderLayout.WEST);

        // Sağ tarafta: search + butonlar
        JPanel rightHeader = new JPanel();
        rightHeader.setOpaque(false);

        txtSearch = new JTextField(18);
        txtSearch.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        txtSearch.setToolTipText("Search: student no / name / username");
        txtSearch.addActionListener(e -> loadStudents(txtSearch.getText()));

        JButton btnSearch = new JButton("Search");
        btnSearch.addActionListener(e -> loadStudents(txtSearch.getText()));

        btnAdd = new JButton("Add");
        btnEdit = new JButton("Edit");
        btnToggleActive = new JButton("Deactivate");
        btnRefresh = new JButton("Refresh");

        btnAdd.addActionListener(this::onAdd);
        btnEdit.addActionListener(this::onEdit);
        btnToggleActive.addActionListener(this::onToggleActive);
        btnRefresh.addActionListener(e -> {
            txtSearch.setText("");
            loadStudents(null);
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

        // Seçim değişince butonları güncelle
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

    // ================= DATA LOAD =================
    private void loadStudents(String keyword) {
        tableModel.setRowCount(0);

        String baseSql = """
                SELECT s.student_id,
                       s.user_id,
                       s.student_no,
                       CONCAT(s.first_name, ' ', s.last_name) AS full_name,
                       d.name AS department_name,
                       p.name AS program_name,
                       s.class_level,
                       s.registration_year,
                       s.status,
                       u.username,
                       u.is_active
                FROM student s
                LEFT JOIN department d ON s.department_id = d.department_id
                LEFT JOIN program p    ON s.program_id    = p.program_id
                LEFT JOIN users u      ON s.user_id       = u.user_id
                """;

        boolean hasKey = keyword != null && !keyword.trim().isEmpty();
        String sql = hasKey
                ? baseSql + """
                    WHERE s.student_no LIKE ?
                       OR CONCAT(s.first_name, ' ', s.last_name) LIKE ?
                       OR u.username LIKE ?
                    ORDER BY s.student_id DESC
                    """
                : baseSql + " ORDER BY s.student_id DESC";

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

                    tableModel.addRow(new Object[]{
                            rs.getInt("student_id"),
                            rs.getInt("user_id"),
                            rs.getString("student_no"),
                            rs.getString("full_name"),
                            rs.getString("department_name"),
                            rs.getString("program_name"),
                            rs.getInt("class_level"),
                            rs.getInt("registration_year"),
                            rs.getString("status"),
                            rs.getString("username"),
                            isActive ? "Yes" : "No"
                    });
                }
            }

        } catch (SQLException e) {
            showError("DB error while loading students.", e);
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
        StudentDialog dialog = new StudentDialog(
                SwingUtilities.getWindowAncestor(this),
                "Add Student",
                true,
                null
        );
        dialog.setVisible(true);

        if (dialog.isSaved()) {
            loadStudents(txtSearch.getText());
        }
    }

    private void onEdit(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;

        StudentRow data = readSelectedRow(row);

        StudentDialog dialog = new StudentDialog(
                SwingUtilities.getWindowAncestor(this),
                "Edit Student",
                false,
                data
        );
        dialog.setVisible(true);

        if (dialog.isSaved()) {
            loadStudents(txtSearch.getText());
        }
    }

    private void onToggleActive(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;

        StudentRow data = readSelectedRow(row);
        boolean isActive = "Yes".equalsIgnoreCase(data.active);

        String action = isActive ? "deactivate" : "activate";
        int ok = JOptionPane.showConfirmDialog(
                this,
                "Are you sure you want to " + action + " this student user?",
                "Confirm",
                JOptionPane.YES_NO_OPTION
        );
        if (ok != JOptionPane.YES_OPTION) return;

        toggleUserActive(data.userId, isActive);
        loadStudents(txtSearch.getText());
    }

    // ================= DB OPS =================
    private void toggleUserActive(int userId, boolean currentlyActive) {
        String sqlUser = "UPDATE users SET is_active = ? WHERE user_id = ?";

        String sqlStudentToSuspended = """
                UPDATE student
                SET status = 'suspended'
                WHERE user_id = ? AND status = 'active'
                """;
        String sqlStudentToActive = """
                UPDATE student
                SET status = 'active'
                WHERE user_id = ? AND status = 'suspended'
                """;

        Connection conn = null;
        try {
            conn = DBConnection.getConnection();
            conn.setAutoCommit(false);

            try (PreparedStatement ps = conn.prepareStatement(sqlUser)) {
                ps.setInt(1, currentlyActive ? 0 : 1);
                ps.setInt(2, userId);
                ps.executeUpdate();
            }

            if (currentlyActive) {
                try (PreparedStatement ps = conn.prepareStatement(sqlStudentToSuspended)) {
                    ps.setInt(1, userId);
                    ps.executeUpdate();
                }
            } else {
                try (PreparedStatement ps = conn.prepareStatement(sqlStudentToActive)) {
                    ps.setInt(1, userId);
                    ps.executeUpdate();
                }
            }

            conn.commit();
        } catch (SQLException ex) {
            safeRollback(conn);
            showError("Failed to toggle active status.", ex);
        } finally {
            safeClose(conn);
        }
    }

    // ================= UTIL =================
    private String getValue(int viewRow, String columnName) {
        int viewIndex = table.getColumnModel().getColumnIndex(columnName);
        Object val = table.getValueAt(viewRow, viewIndex);
        return val == null ? "" : val.toString();
    }

    private int getHiddenInt(int viewRow, int hiddenModelIndex) {
        Object val = table.getValueAt(viewRow, hiddenModelIndex);
        if (val instanceof Integer) return (Integer) val;
        return Integer.parseInt(String.valueOf(val));
    }

    private StudentRow readSelectedRow(int viewRow) {
        StudentRow r = new StudentRow();
        r.studentId = getHiddenInt(viewRow, 0);
        r.userId = getHiddenInt(viewRow, 1);
        r.studentNo = getValue(viewRow, "Student No");
        r.fullName = getValue(viewRow, "Name");
        r.department = getValue(viewRow, "Department");
        r.program = getValue(viewRow, "Program");
        r.classLevel = getValue(viewRow, "Class");
        r.registrationYear = getValue(viewRow, "Registration Year");
        r.status = getValue(viewRow, "Status");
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

    private void safeRollback(Connection c) {
        if (c == null) return;
        try { c.rollback(); } catch (SQLException ignore) {}
    }

    private void safeClose(Connection c) {
        if (c == null) return;
        try { c.close(); } catch (SQLException ignore) {}
    }

    // ================= INNER TYPES =================
    private static class StudentRow {
        int studentId;
        int userId;
        String studentNo;
        String fullName;
        String department;
        String program;
        String classLevel;
        String registrationYear;
        String status;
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
        public String toString() { return name; }
    }

    // ================= DIALOG =================
    private class StudentDialog extends JDialog {
        private final boolean addMode;
        private boolean saved = false;

        private JTextField txtUsername;
        private JPasswordField txtPassword;
        private JTextField txtEmail;

        private JTextField txtStudentNo;
        private JTextField txtFirstName;
        private JTextField txtLastName;

        private JComboBox<ComboItem> cbDepartment;
        private JComboBox<ComboItem> cbProgram;
        private JComboBox<Integer> cbClassLevel;

        private JSpinner spRegYear;
        private JComboBox<String> cbStatus;

        private final StudentRow editData;

        StudentDialog(Window owner, String title, boolean addMode, StudentRow editData) {
            super(owner, title, ModalityType.APPLICATION_MODAL);
            this.addMode = addMode;
            this.editData = editData;

            buildUI();
            loadCombos();

            if (!addMode && editData != null) {
                fillEdit(editData);
            }

            pack();
            setResizable(false);
            setLocationRelativeTo(owner);
        }

        boolean isSaved() { return saved; }

        private void buildUI() {
            JPanel root = new JPanel(new BorderLayout(0, 12));
            root.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

            JLabel title = new JLabel(addMode ? "Create new student (User + Student)" : "Edit student profile");
            title.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 14));
            root.add(title, BorderLayout.NORTH);

            JPanel content = new JPanel();
            content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
            content.setOpaque(false);

            // ---- Account Section ----
            txtUsername = new JTextField(22);
            txtPassword = new JPasswordField(22);
            txtEmail = new JTextField(22);

            if (addMode) {
                JPanel acc = createSectionPanel("Account Information");
                addFormRow(acc, "Username", txtUsername);
                addFormRow(acc, "Temp Password", txtPassword);
                addFormRow(acc, "Email", txtEmail); // ✅ zorunlu
                content.add(acc);
                content.add(Box.createVerticalStrut(10));
            } else {
                JPanel acc = createSectionPanel("Account Information");
                txtUsername.setEnabled(false);
                addFormRow(acc, "Username (read-only)", txtUsername);
                addFormRow(acc, "Email", txtEmail); // ✅ zorunlu
                content.add(acc);
                content.add(Box.createVerticalStrut(10));
            }

            // ---- Student Section ----
            txtStudentNo = new JTextField(22);
            txtFirstName = new JTextField(22);
            txtLastName = new JTextField(22);

            cbDepartment = new JComboBox<>();
            cbProgram = new JComboBox<>();
            cbClassLevel = new JComboBox<>(new Integer[]{1, 2, 3, 4});

            int currentYear = Year.now().getValue();
            spRegYear = new JSpinner(new SpinnerNumberModel(currentYear, 1990, currentYear + 1, 1));

            // Spinner editor kolon ayarı (Java 8 uyumlu)
            if (spRegYear.getEditor() instanceof JSpinner.NumberEditor) {
                JSpinner.NumberEditor ne = (JSpinner.NumberEditor) spRegYear.getEditor();
                ne.getTextField().setColumns(6);
            }

            cbStatus = new JComboBox<>(new String[]{"active", "suspended", "graduated"});

            JPanel stu = createSectionPanel("Student Profile");
            addFormRow(stu, "Student No", txtStudentNo);
            addFormRow(stu, "First Name", txtFirstName);
            addFormRow(stu, "Last Name", txtLastName);
            addFormRow(stu, "Department", cbDepartment);
            addFormRow(stu, "Program", cbProgram);
            addFormRow(stu, "Class Level", cbClassLevel);

            JPanel yearWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            yearWrap.setOpaque(false);
            yearWrap.add(spRegYear);
            addFormRow(stu, "Registration Year", yearWrap);

            addFormRow(stu, "Status", cbStatus);

            content.add(stu);
            root.add(content, BorderLayout.CENTER);

            // ---- Actions ----
            JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
            JButton btnCancel = new JButton("Cancel");
            JButton btnSave = new JButton("Save");
            btnSave.setCursor(new Cursor(Cursor.HAND_CURSOR));

            btnCancel.addActionListener(ev -> dispose());
            btnSave.addActionListener(this::onSave);

            actions.add(btnCancel);
            actions.add(btnSave);

            root.add(actions, BorderLayout.SOUTH);
            setContentPane(root);
        }

        private JPanel createSectionPanel(String title) {
            JPanel p = new JPanel(new GridBagLayout());
            p.setOpaque(false);
            p.setBorder(BorderFactory.createTitledBorder(
                    BorderFactory.createLineBorder(new Color(226, 232, 240)),
                    title
            ));
            return p;
        }

        private void addFormRow(JPanel panel, String label, JComponent comp) {
            GridBagConstraints gc = new GridBagConstraints();
            gc.insets = new Insets(6, 10, 6, 10);
            gc.fill = GridBagConstraints.HORIZONTAL;

            int row = panel.getComponentCount() / 2;

            // label
            gc.gridx = 0;
            gc.gridy = row;
            gc.weightx = 0;
            gc.anchor = GridBagConstraints.LINE_END;
            JLabel l = new JLabel(label);
            l.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            panel.add(l, gc);

            // component
            gc.gridx = 1;
            gc.gridy = row;
            gc.weightx = 1;
            gc.anchor = GridBagConstraints.LINE_START;

            // JPanel gibi containerlara force size vermeyelim
            if (!(comp instanceof JPanel)) {
                comp.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            }

            if (comp instanceof JComboBox) {
                comp.setPreferredSize(new Dimension(260, 26));
            } else if (comp instanceof JTextField || comp instanceof JPasswordField) {
                comp.setPreferredSize(new Dimension(260, 26));
            }

            panel.add(comp, gc);
        }

        private void loadCombos() {
            cbDepartment.removeAllItems();
            cbProgram.removeAllItems();

            for (ComboItem d : fetchDepartments()) cbDepartment.addItem(d);
            for (ComboItem p : fetchPrograms()) cbProgram.addItem(p);
        }

        private void fillEdit(StudentRow d) {
            txtUsername.setText(d.username);

            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement("""
                         SELECT s.student_no, s.first_name, s.last_name,
                                s.department_id, s.program_id,
                                s.class_level, s.registration_year, s.status,
                                u.email
                         FROM student s
                         LEFT JOIN users u ON s.user_id = u.user_id
                         WHERE s.student_id = ?
                         """)) {

                ps.setInt(1, d.studentId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        txtStudentNo.setText(rs.getString("student_no"));
                        txtFirstName.setText(rs.getString("first_name"));
                        txtLastName.setText(rs.getString("last_name"));

                        String mail = rs.getString("email");
                        txtEmail.setText(mail == null ? "" : mail);

                        Integer depId = getNullableInt(rs, "department_id");
                        Integer progId = getNullableInt(rs, "program_id");
                        if (depId != null) selectComboById(cbDepartment, depId);
                        if (progId != null) selectComboById(cbProgram, progId);

                        cbClassLevel.setSelectedItem(rs.getInt("class_level"));
                        spRegYear.setValue(rs.getInt("registration_year"));
                        cbStatus.setSelectedItem(rs.getString("status"));
                    }
                }
            } catch (SQLException ex) {
                showError("Failed to load student detail.", ex);
            }
        }

        private Integer getNullableInt(ResultSet rs, String col) throws SQLException {
            int v = rs.getInt(col);
            return rs.wasNull() ? null : v;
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

            // ✅ EMAIL ZORUNLU
            String emailText = txtEmail.getText().trim();
            if (emailText.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Email is required.");
                return;
            }

            if (txtStudentNo.getText().trim().isEmpty()) {
                JOptionPane.showMessageDialog(this, "Student No is required.");
                return;
            }
            if (txtFirstName.getText().trim().isEmpty() || txtLastName.getText().trim().isEmpty()) {
                JOptionPane.showMessageDialog(this, "First/Last name is required.");
                return;
            }
            if (cbDepartment.getSelectedItem() == null || cbProgram.getSelectedItem() == null) {
                JOptionPane.showMessageDialog(this, "Department and Program are required.");
                return;
            }

            ComboItem dep = (ComboItem) cbDepartment.getSelectedItem();
            ComboItem prog = (ComboItem) cbProgram.getSelectedItem();

            int classLevel = (Integer) cbClassLevel.getSelectedItem();
            int regYear = (Integer) spRegYear.getValue();
            String status = (String) cbStatus.getSelectedItem();

            if (addMode) {
                String username = txtUsername.getText().trim();
                String password = new String(txtPassword.getPassword());

                createStudentWithUser(
                        username, password, emailText,
                        txtStudentNo.getText().trim(),
                        txtFirstName.getText().trim(),
                        txtLastName.getText().trim(),
                        dep.id, prog.id, classLevel, regYear, status
                );
            } else {
                updateStudentProfile(
                        editData.studentId,
                        editData.userId,
                        emailText,
                        txtStudentNo.getText().trim(),
                        txtFirstName.getText().trim(),
                        txtLastName.getText().trim(),
                        dep.id, prog.id, classLevel, regYear, status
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

    private List<ComboItem> fetchPrograms() {
        List<ComboItem> list = new ArrayList<>();
        String sql = "SELECT program_id, name FROM program ORDER BY name";
        try (Connection conn = DBConnection.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new ComboItem(rs.getInt("program_id"), rs.getString("name")));
            }
        } catch (SQLException e) {
            showError("Failed to load programs.", e);
        }
        return list;
    }

    private void createStudentWithUser(
            String username, String tempPassword, String email,
            String studentNo, String firstName, String lastName,
            int departmentId, int programId, int classLevel, int regYear, String status
    ) {
        String sqlUser = """
                INSERT INTO users (username, password_hash, email, role, is_active, created_at)
                VALUES (?, ?, ?, 'Student', 1, NOW())
                """;

        String sqlStudent = """
                INSERT INTO student (user_id, student_no, first_name, last_name,
                                     department_id, program_id, class_level, registration_year, status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        Connection conn = null;
        try {
            conn = DBConnection.getConnection();
            conn.setAutoCommit(false);

            int newUserId;

            try (PreparedStatement ps = conn.prepareStatement(sqlUser, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, username);
                ps.setString(2, tempPassword);
                ps.setString(3, email); // ✅ zorunlu (NULL yok)

                ps.executeUpdate();

                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) throw new SQLException("User ID not generated.");
                    newUserId = keys.getInt(1);
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(sqlStudent)) {
                ps.setInt(1, newUserId);
                ps.setString(2, studentNo);
                ps.setString(3, firstName);
                ps.setString(4, lastName);
                ps.setInt(5, departmentId);
                ps.setInt(6, programId);
                ps.setInt(7, classLevel);
                ps.setInt(8, regYear);
                ps.setString(9, status);
                ps.executeUpdate();
            }

            conn.commit();
        } catch (SQLException e) {
            safeRollback(conn);
            showError("Failed to create student.", e);
        } finally {
            safeClose(conn);
        }
    }

    private void updateStudentProfile(
            int studentId, int userId, String email,
            String studentNo, String firstName, String lastName,
            int departmentId, int programId, int classLevel, int regYear, String status
    ) {
        String sqlStudent = """
                UPDATE student
                SET student_no = ?,
                    first_name = ?,
                    last_name  = ?,
                    department_id = ?,
                    program_id    = ?,
                    class_level   = ?,
                    registration_year = ?,
                    status = ?
                WHERE student_id = ?
                """;

        String sqlUser = "UPDATE users SET email = ? WHERE user_id = ?";

        Connection conn = null;
        try {
            conn = DBConnection.getConnection();
            conn.setAutoCommit(false);

            try (PreparedStatement ps = conn.prepareStatement(sqlStudent)) {
                ps.setString(1, studentNo);
                ps.setString(2, firstName);
                ps.setString(3, lastName);
                ps.setInt(4, departmentId);
                ps.setInt(5, programId);
                ps.setInt(6, classLevel);
                ps.setInt(7, regYear);
                ps.setString(8, status);
                ps.setInt(9, studentId);
                ps.executeUpdate();
            }

            try (PreparedStatement ps = conn.prepareStatement(sqlUser)) {
                ps.setString(1, email); // ✅ zorunlu (NULL yok)
                ps.setInt(2, userId);
                ps.executeUpdate();
            }

            conn.commit();
        } catch (SQLException e) {
            safeRollback(conn);
            showError("Failed to update student.", e);
        } finally {
            safeClose(conn);
        }
    }
}
