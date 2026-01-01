package okulyonetimiapp;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.sql.*;
import java.util.HashSet;
import java.util.Set;

public class TeacherProfilePanel extends JPanel {

    private final UserSession session;

    // UI labels (read-only)
    private JLabel lblNameValue;
    private JLabel lblTitleValue;
    private JLabel lblStaffNoValue;
    private JLabel lblDepartmentValue;
    private JLabel lblOfficeValue;

    private JLabel lblUsernameValue;
    private JLabel lblEmailValue;
    private JLabel lblCreatedAtValue;
    private JLabel lblLastLoginValue;

    private JButton btnRefresh;

    // Simple card holder
    private static class Card {
        final JPanel wrapper; // BorderLayout
        final JPanel body;    // GridBagLayout

        Card(JPanel wrapper, JPanel body) {
            this.wrapper = wrapper;
            this.body = body;
        }
    }

    public TeacherProfilePanel(UserSession session) {
        this.session = session;
        setOpaque(false);
        setLayout(new BorderLayout(0, 12));
        setBorder(new EmptyBorder(12, 14, 12, 14));

        initUI();
        loadProfile();
    }

    private void initUI() {
        // Header
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);

        JLabel lblTitle = new JLabel("Teacher Profile");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 22));

        btnRefresh = new JButton("Refresh");
        btnRefresh.setFocusPainted(false);
        btnRefresh.addActionListener(e -> loadProfile());

        header.add(lblTitle, BorderLayout.WEST);
        header.add(btnRefresh, BorderLayout.EAST);

        // Content container
        JPanel content = new JPanel(new GridLayout(1, 2, 14, 0));
        content.setOpaque(false);

        // Teacher Card
        Card teacherCard = createCard("Teacher Information");

        lblNameValue       = new JLabel("-");
        lblTitleValue      = new JLabel("-");
        lblStaffNoValue    = new JLabel("-");
        lblDepartmentValue = new JLabel("-");
        lblOfficeValue     = new JLabel("-");

        GridBagConstraints gbc = baseGbc();
        addRow(teacherCard.body, gbc, 0, "Full Name", lblNameValue);
        addRow(teacherCard.body, gbc, 1, "Title", lblTitleValue);
        addRow(teacherCard.body, gbc, 2, "Staff No", lblStaffNoValue);
        addRow(teacherCard.body, gbc, 3, "Department", lblDepartmentValue);
        addRow(teacherCard.body, gbc, 4, "Office", lblOfficeValue);

        // Account Card
        Card accountCard = createCard("Account Information");

        lblUsernameValue  = new JLabel("-");
        lblEmailValue     = new JLabel("-");
        lblCreatedAtValue = new JLabel("-");
        lblLastLoginValue = new JLabel("-");

        GridBagConstraints gbc2 = baseGbc();
        addRow(accountCard.body, gbc2, 0, "Username", lblUsernameValue);
        addRow(accountCard.body, gbc2, 1, "Email", lblEmailValue);
        addRow(accountCard.body, gbc2, 2, "Created At", lblCreatedAtValue);
        addRow(accountCard.body, gbc2, 3, "Last Login", lblLastLoginValue);

        content.add(teacherCard.wrapper);
        content.add(accountCard.wrapper);

        add(header, BorderLayout.NORTH);
        add(content, BorderLayout.CENTER);
    }

    private Card createCard(String title) {
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(true);
        wrapper.setBackground(Color.WHITE);
        wrapper.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(230, 230, 230)),
                new EmptyBorder(12, 12, 12, 12)
        ));

        // Title area (always top)
        JLabel t = new JLabel(title);
        t.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 14));
        t.setForeground(new Color(40, 40, 40));

        JPanel titlePanel = new JPanel(new BorderLayout());
        titlePanel.setOpaque(false);
        titlePanel.setBorder(new EmptyBorder(0, 0, 10, 0));
        titlePanel.add(t, BorderLayout.WEST);

        // Body area
        JPanel body = new JPanel(new GridBagLayout());
        body.setOpaque(false);

        wrapper.add(titlePanel, BorderLayout.NORTH);
        wrapper.add(body, BorderLayout.CENTER);

        return new Card(wrapper, body);
    }

    private GridBagConstraints baseGbc() {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.anchor = GridBagConstraints.NORTHWEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.insets = new Insets(6, 0, 6, 0);
        return gbc;
    }

    private void addRow(JPanel parent, GridBagConstraints gbc, int row, String label, JLabel value) {
        JLabel lbl = new JLabel(label);
        lbl.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lbl.setForeground(new Color(100, 100, 100));

        value.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 13));
        value.setForeground(new Color(30, 30, 30));

        JPanel rowPanel = new JPanel(new BorderLayout(8, 0));
        rowPanel.setOpaque(false);
        rowPanel.add(lbl, BorderLayout.WEST);
        rowPanel.add(value, BorderLayout.CENTER);

        gbc.gridy = row;
        parent.add(rowPanel, gbc);

        // Push content up (so rows don't float weirdly)
        if (row == 99) { // unused; placeholder
            gbc.weighty = 1.0;
        }
    }

    private void loadProfile() {
        int userId = session.getUserId();

        String deptCodeCol = null;
        String deptNameCol = null;

        String officeCodeCol = null;
        String officeBuildingCol = null;
        String officeNameCol = null;

        try (Connection conn = DBConnection.getConnection()) {

            if (tableExists(conn, "department")) {
                deptCodeCol = firstExistingColumn(conn, "department",
                        new String[]{"code", "dept_code", "department_code"});
                deptNameCol = firstExistingColumn(conn, "department",
                        new String[]{"name_en", "name", "name_tr", "dept_name", "department_name"});
            }

            if (tableExists(conn, "classroom")) {
                officeCodeCol = firstExistingColumn(conn, "classroom",
                        new String[]{"room_code", "code", "room_no", "room_number", "room", "classroom_code"});
                officeBuildingCol = firstExistingColumn(conn, "classroom",
                        new String[]{"building", "building_name", "block", "campus", "location"});
                officeNameCol = firstExistingColumn(conn, "classroom",
                        new String[]{"name", "classroom_name", "title"});
            }

            StringBuilder sql = new StringBuilder();
            sql.append("SELECT ")
               .append(" t.staff_no, t.first_name, t.last_name, t.title, ")
               .append(" u.username, u.email, u.created_at, u.last_login_at, ")
               .append(" t.office_room_id AS office_id ");

            if (deptCodeCol != null) sql.append(", d.").append(deptCodeCol).append(" AS dept_code ");
            if (deptNameCol != null) sql.append(", d.").append(deptNameCol).append(" AS dept_name ");

            if (officeCodeCol != null) sql.append(", c.").append(officeCodeCol).append(" AS office_code ");
            if (officeBuildingCol != null) sql.append(", c.").append(officeBuildingCol).append(" AS office_building ");
            if (officeNameCol != null) sql.append(", c.").append(officeNameCol).append(" AS office_name ");

            sql.append(" FROM teacher t ")
               .append(" JOIN users u ON u.user_id = t.user_id ");

            if (tableExists(conn, "department")) {
                sql.append(" LEFT JOIN department d ON d.department_id = t.department_id ");
            }

            if (tableExists(conn, "classroom")) {
                sql.append(" LEFT JOIN classroom c ON c.classroom_id = t.office_room_id ");
            }

            sql.append(" WHERE t.user_id = ? ");

            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                ps.setInt(1, userId);

                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        JOptionPane.showMessageDialog(this,
                                "Teacher profile not found for user_id=" + userId,
                                "Profile",
                                JOptionPane.WARNING_MESSAGE);
                        return;
                    }

                    String staffNo = nvl(rs.getString("staff_no"));
                    String first   = nvl(rs.getString("first_name"));
                    String last    = nvl(rs.getString("last_name"));
                    String title   = nvl(rs.getString("title"));

                    String username  = nvl(rs.getString("username"));
                    String email     = nvl(rs.getString("email"));
                    String createdAt = nvl(rs.getString("created_at"));
                    String lastLogin = nvl(rs.getString("last_login_at"));

                    String deptText = "-";
                    if (hasColumn(rs, "dept_code") || hasColumn(rs, "dept_name")) {
                        String dc = hasColumn(rs, "dept_code") ? nvl(rs.getString("dept_code")) : "-";
                        String dn = hasColumn(rs, "dept_name") ? nvl(rs.getString("dept_name")) : "-";

                        if (!dc.equals("-") && !dn.equals("-")) deptText = dc + " - " + dn;
                        else if (!dn.equals("-")) deptText = dn;
                        else if (!dc.equals("-")) deptText = dc;
                    }

                    String officeText = "-";
                    String officeId = nvl(rs.getString("office_id"));

                    String ob = hasColumn(rs, "office_building") ? nvl(rs.getString("office_building")) : "-";
                    String oc = hasColumn(rs, "office_code") ? nvl(rs.getString("office_code")) : "-";
                    String on = hasColumn(rs, "office_name") ? nvl(rs.getString("office_name")) : "-";

                    boolean anyOfficeField =
                            (!ob.equals("-")) || (!oc.equals("-")) || (!on.equals("-"));

                    if (anyOfficeField) {
                        StringBuilder sb = new StringBuilder();
                        if (!ob.equals("-")) sb.append(ob);
                        if (!oc.equals("-")) {
                            if (sb.length() > 0) sb.append(" / ");
                            sb.append(oc);
                        }
                        if (!on.equals("-")) {
                            if (sb.length() > 0) sb.append(" - ");
                            sb.append(on);
                        }
                        officeText = sb.toString();
                    } else {
                        if (!officeId.equals("-")) officeText = "Room ID: " + officeId;
                    }

                    lblNameValue.setText(first + " " + last);
                    lblTitleValue.setText(title);
                    lblStaffNoValue.setText(staffNo);
                    lblDepartmentValue.setText(deptText);
                    lblOfficeValue.setText(officeText);

                    lblUsernameValue.setText(username);
                    lblEmailValue.setText(email);
                    lblCreatedAtValue.setText(createdAt);
                    lblLastLoginValue.setText(lastLogin);
                }
            }

        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this,
                    "Database error while loading profile:\n" + ex.getMessage(),
                    "DB Error",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    // ---------- DB Helpers ----------

    private boolean tableExists(Connection conn, String tableName) {
        try {
            DatabaseMetaData meta = conn.getMetaData();
            try (ResultSet rs = meta.getTables(conn.getCatalog(), null, "%", new String[]{"TABLE"})) {
                while (rs.next()) {
                    String t = rs.getString("TABLE_NAME");
                    if (t != null && t.equalsIgnoreCase(tableName)) return true;
                }
            }
        } catch (SQLException ignored) { }
        return false;
    }

    private String firstExistingColumn(Connection conn, String tableName, String[] candidates) {
        Set<String> cols = getColumnsLower(conn, tableName);
        for (String c : candidates) {
            if (cols.contains(c.toLowerCase())) return c;
        }
        return null;
    }

    private Set<String> getColumnsLower(Connection conn, String tableName) {
        Set<String> set = new HashSet<>();
        try {
            DatabaseMetaData meta = conn.getMetaData();
            try (ResultSet rs = meta.getColumns(conn.getCatalog(), null, tableName, "%")) {
                while (rs.next()) {
                    String col = rs.getString("COLUMN_NAME");
                    if (col != null) set.add(col.toLowerCase());
                }
            }
            if (set.isEmpty()) {
                try (ResultSet rs = meta.getColumns(conn.getCatalog(), null, tableName.toUpperCase(), "%")) {
                    while (rs.next()) {
                        String col = rs.getString("COLUMN_NAME");
                        if (col != null) set.add(col.toLowerCase());
                    }
                }
            }
        } catch (SQLException ignored) { }
        return set;
    }

    private boolean hasColumn(ResultSet rs, String colLabel) {
        try {
            rs.findColumn(colLabel);
            return true;
        } catch (SQLException e) {
            return false;
        }
    }

    private String nvl(String s) {
        return (s == null || s.trim().isEmpty()) ? "-" : s.trim();
    }
}