package okulyonetimiapp;

import javax.swing.*;
import javax.swing.event.ListSelectionEvent;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.Color;
import java.awt.event.ActionEvent;

import java.sql.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class AdminAnnouncementsPanel extends JPanel {

    private DefaultTableModel tableModel;
    private JTable table;

    private JLabel lblSummary;
    private JTextField txtSearch;

    private JButton btnAdd, btnEdit, btnDelete, btnRefresh;

    private static final String T_ANN = "announcement";
    private static final String T_USR = "users"; // sende farklıysa değiştir

    // En temiz yol: login olan admin'in user_id'sini buraya taşı
    private final Integer currentUserId;

    public AdminAnnouncementsPanel() {
        this(null);
    }

    public AdminAnnouncementsPanel(Integer currentUserId) {
        this.currentUserId = currentUserId;
        initUI();
        loadAnnouncements(null);
    }

    private void initUI() {
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(0, 2, 6, 2));

        JLabel lblTitle = new JLabel("Announcements");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        lblTitle.setForeground(new Color(15, 23, 42));

        lblSummary = new JLabel(" ");
        lblSummary.setHorizontalAlignment(SwingConstants.RIGHT);
        lblSummary.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblSummary.setForeground(new Color(107, 114, 128));

        top.add(lblTitle, BorderLayout.WEST);
        top.add(lblSummary, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        String[] cols = {"announcement_id", "Title", "Target Role", "Section", "Created At", "Created By"};
        tableModel = new DefaultTableModel(cols, 0);

        table = new JTable(tableModel) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        styleTable(table);
        hideColumn(0);

        DefaultTableCellRenderer center = new DefaultTableCellRenderer();
        center.setHorizontalAlignment(SwingConstants.CENTER);
        setRenderer("Target Role", center);
        setRenderer("Section", center);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        JPanel wrapper = new DashboardFrame.RoundedPanel(18);
        wrapper.setLayout(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.setBackground(new Color(255, 255, 255, 230));
        wrapper.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);

        JLabel lblTableTitle = new JLabel("Announcements List");
        lblTableTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 15));
        lblTableTitle.setForeground(new Color(15, 23, 42));
        header.add(lblTableTitle, BorderLayout.WEST);

        JPanel right = new JPanel();
        right.setOpaque(false);

        txtSearch = new JTextField(18);
        txtSearch.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        txtSearch.setToolTipText("Search: title / content / target_role");
        txtSearch.addActionListener(e -> loadAnnouncements(txtSearch.getText()));

        JButton btnSearch = new JButton("Search");
        btnSearch.addActionListener(e -> loadAnnouncements(txtSearch.getText()));

        btnAdd = new JButton("Add");
        btnEdit = new JButton("Edit");
        btnDelete = new JButton("Delete");
        btnRefresh = new JButton("Refresh");

        btnAdd.addActionListener(this::onAdd);
        btnEdit.addActionListener(this::onEdit);
        btnDelete.addActionListener(this::onDelete);
        btnRefresh.addActionListener(e -> { txtSearch.setText(""); loadAnnouncements(null); });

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

    private void loadAnnouncements(String keyword) {
        tableModel.setRowCount(0);

        int total = 0;

        try (Connection conn = DBConnection.getConnection()) {
            if (!tableExists(conn, T_ANN)) throw new SQLException("Table '" + T_ANN + "' doesn't exist");

            Map<String, ColInfo> cols = getColumns(conn, T_ANN);

            ColInfo idCol = pick(cols, "announcement_id", "id");
            if (idCol == null) throw new SQLException("No PK column found for table: " + T_ANN);

            ColInfo titleCol   = pick(cols, "title", "subject", "name", "header");
            ColInfo contentCol = pick(cols, "content", "body", "text", "description", "details");
            ColInfo createdAtCol = pick(cols, "created_at", "created_on", "created_date", "date", "created");
            ColInfo createdByCol = pick(cols, "created_by", "creator_user_id", "created_by_user_id");
            ColInfo targetRoleCol = pick(cols, "target_role", "role", "target");
            ColInfo sectionIdCol = pick(cols, "section_id", "sec_id");

            // users join (created_by -> username) opsiyonel
            boolean hasUsers = tableExists(conn, T_USR);
            ColInfo userIdCol = null, userNameCol = null;
            if (hasUsers) {
                Map<String, ColInfo> uCols = getColumns(conn, T_USR);
                userIdCol = pick(uCols, "user_id", "id");
                userNameCol = pick(uCols, "username", "user_name", "email", "name");
                if (userIdCol == null || userNameCol == null) hasUsers = false;
            }

            String join = "";
            String createdByExpr = (createdByCol != null ? "a." + q(createdByCol.name) : "NULL");
            if (hasUsers && createdByCol != null) {
                join = " LEFT JOIN " + q(T_USR) + " u ON a." + q(createdByCol.name) + " = u." + q(userIdCol.name) + " ";
                createdByExpr = "u." + q(userNameCol.name);
            }

            boolean hasKey = keyword != null && !keyword.trim().isEmpty();
            java.util.List<String> where = new ArrayList<>();
            if (hasKey) {
                if (titleCol != null) where.add("a." + q(titleCol.name) + " LIKE ?");
                if (contentCol != null) where.add("a." + q(contentCol.name) + " LIKE ?");
                if (targetRoleCol != null) where.add("a." + q(targetRoleCol.name) + " LIKE ?");
            }

            String sql =
                    "SELECT " +
                            "a." + q(idCol.name) + " AS announcement_id, " +
                            (titleCol != null ? "a." + q(titleCol.name) : "''") + " AS title, " +
                            (targetRoleCol != null ? "a." + q(targetRoleCol.name) : "''") + " AS target_role, " +
                            (sectionIdCol != null ? "a." + q(sectionIdCol.name) : "NULL") + " AS section_id, " +
                            (createdAtCol != null ? "a." + q(createdAtCol.name) : "NULL") + " AS created_at, " +
                            createdByExpr + " AS created_by_name " +
                    "FROM " + q(T_ANN) + " a " +
                    join +
                    (hasKey && !where.isEmpty() ? " WHERE " + String.join(" OR ", where) : "") +
                    " ORDER BY a." + q(idCol.name) + " DESC";

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                if (hasKey && !where.isEmpty()) {
                    String k = "%" + keyword.trim() + "%";
                    int idx = 1;
                    if (titleCol != null) ps.setString(idx++, k);
                    if (contentCol != null) ps.setString(idx++, k);
                    if (targetRoleCol != null) ps.setString(idx++, k);
                }

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        total++;
                        int id = rs.getInt("announcement_id");
                        String title = safe(rs.getString("title"));

                        String role = safe(rs.getString("target_role"));
                        Object secObj = rs.getObject("section_id");
                        String sec = (secObj == null) ? "-" : String.valueOf(secObj);

                        Object caObj = rs.getObject("created_at");
                        String createdAt = (caObj == null) ? "-" : String.valueOf(caObj);

                        String byName = safe(rs.getString("created_by_name"));
                        if (byName.trim().isEmpty()) byName = "-";

                        tableModel.addRow(new Object[]{id, title, role.isEmpty() ? "-" : role, sec, createdAt, byName});
                    }
                }
            }

        } catch (SQLException e) {
            showError("DB error while loading announcements.", e);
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
        AnnouncementDialog dlg = new AnnouncementDialog(SwingUtilities.getWindowAncestor(this), "Add Announcement", null);
        dlg.setVisible(true);
        if (dlg.saved) loadAnnouncements(txtSearch.getText());
    }

    private void onEdit(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;

        int id = (Integer) table.getValueAt(row, 0);
        AnnouncementDialog dlg = new AnnouncementDialog(SwingUtilities.getWindowAncestor(this), "Edit Announcement", id);
        dlg.setVisible(true);
        if (dlg.saved) loadAnnouncements(txtSearch.getText());
    }

    private void onDelete(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;

        int id = (Integer) table.getValueAt(row, 0);

        int ok = JOptionPane.showConfirmDialog(this, "Delete this announcement?", "Confirm", JOptionPane.YES_NO_OPTION);
        if (ok != JOptionPane.YES_OPTION) return;

        try (Connection conn = DBConnection.getConnection()) {
            Map<String, ColInfo> cols = getColumns(conn, T_ANN);
            ColInfo idCol = pick(cols, "announcement_id", "id");
            if (idCol == null) throw new SQLException("No PK column found for table: " + T_ANN);

            String sql = "DELETE FROM " + q(T_ANN) + " WHERE " + q(idCol.name) + " = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, id);
                ps.executeUpdate();
            }

            loadAnnouncements(txtSearch.getText());

        } catch (SQLException ex) {
            showError("Failed to delete announcement.", ex);
        }
    }

    // ===== Dialog =====
    private class AnnouncementDialog extends JDialog {
        boolean saved = false;
        Integer editId;

        JTextField txtTitle = new JTextField();
        JTextArea txtContent = new JTextArea(7, 30);

        JComboBox<RoleItem> cbTargetRole = new JComboBox<>(
                new RoleItem[]{
                        new RoleItem("all", "All (Student + Teacher + Admin)"),
                        new RoleItem("student", "Student"),
                        new RoleItem("teacher", "Teacher"),
                        new RoleItem("admin", "Admin")
                }
        );

        JTextField txtSectionId = new JTextField(); // opsiyonel (boşsa NULL)

        ColInfo idCol, titleCol, contentCol, createdByCol, targetRoleCol, sectionIdCol;

        AnnouncementDialog(Window owner, String title, Integer editId) {
            super(owner, title, ModalityType.APPLICATION_MODAL);
            this.editId = editId;

            JPanel root = new JPanel(new BorderLayout(0, 10));
            root.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

            JLabel head = new JLabel(editId == null ? "Create Announcement" : "Edit Announcement");
            head.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 14));
            root.add(head, BorderLayout.NORTH);

            JPanel form = new JPanel(new GridBagLayout());
            GridBagConstraints gc = new GridBagConstraints();
            gc.insets = new Insets(6, 6, 6, 6);
            gc.fill = GridBagConstraints.HORIZONTAL;

            JScrollPane sp = new JScrollPane(txtContent);
            sp.setPreferredSize(new Dimension(380, 160));

            int r = 0;
            addRow(form, gc, r++, "Title", txtTitle);
            addRow(form, gc, r++, "Content", sp);
            addRow(form, gc, r++, "Target Role", cbTargetRole);
            addRow(form, gc, r++, "Section ID (optional)", txtSectionId);

            root.add(form, BorderLayout.CENTER);

            JPanel actions = new JPanel();
            JButton btnCancel = new JButton("Cancel");
            JButton btnSave = new JButton("Save");
            btnCancel.addActionListener(ev -> dispose());
            btnSave.addActionListener(ev -> onSave());
            actions.add(btnCancel);
            actions.add(btnSave);

            root.add(actions, BorderLayout.SOUTH);

            setContentPane(root);
            setSize(560, 440);
            setLocationRelativeTo(owner);

            resolveColumns();
            if (editId != null) fillEdit();
        }

        private void resolveColumns() {
            try (Connection conn = DBConnection.getConnection()) {
                Map<String, ColInfo> cols = getColumns(conn, T_ANN);
                idCol = pick(cols, "announcement_id", "id");
                titleCol = pick(cols, "title", "subject", "name", "header");
                contentCol = pick(cols, "content", "body", "text", "description", "details");
                createdByCol = pick(cols, "created_by", "creator_user_id", "created_by_user_id");
                targetRoleCol = pick(cols, "target_role", "role", "target");
                sectionIdCol = pick(cols, "section_id", "sec_id");

            } catch (SQLException ex) {
                showError("Failed to load announcement schema.", ex);
            }
        }

        private void fillEdit() {
            if (idCol == null) return;

            String sql = "SELECT * FROM " + q(T_ANN) + " WHERE " + q(idCol.name) + " = ?";
            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, editId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        if (titleCol != null) txtTitle.setText(safe(rs.getString(titleCol.name)));
                        if (contentCol != null) txtContent.setText(safe(rs.getString(contentCol.name)));

                        if (targetRoleCol != null) {
                            String v = safe(rs.getString(targetRoleCol.name)).trim().toLowerCase(Locale.ROOT);
                            selectRole(v);
                        }

                        if (sectionIdCol != null) {
                            Object sv = rs.getObject(sectionIdCol.name);
                            txtSectionId.setText(sv == null ? "" : String.valueOf(sv));
                        }
                    }
                }
            } catch (SQLException ignored) {}
        }

        private void selectRole(String code) {
            for (int i = 0; i < cbTargetRole.getItemCount(); i++) {
                RoleItem it = cbTargetRole.getItemAt(i);
                if (it != null && it.code.equalsIgnoreCase(code)) {
                    cbTargetRole.setSelectedIndex(i);
                    return;
                }
            }
            // bulunamazsa "all"
            cbTargetRole.setSelectedIndex(0);
        }

        private void onSave() {
            String title = txtTitle.getText().trim();
            String content = txtContent.getText().trim();
            RoleItem role = (RoleItem) cbTargetRole.getSelectedItem();
            String secText = txtSectionId.getText().trim();

            if (idCol == null) {
                JOptionPane.showMessageDialog(this, "Schema error: PK column not found.");
                return;
            }
            if (titleCol != null && title.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Title is required.");
                return;
            }
            if (contentCol != null && content.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Content is required.");
                return;
            }
            if (targetRoleCol != null && (role == null || role.code.trim().isEmpty())) {
                JOptionPane.showMessageDialog(this, "Target Role is required.");
                return;
            }
            if (createdByCol == null && editId == null) {
                JOptionPane.showMessageDialog(this, "Schema error: created_by column not found (but DB requires it).");
                return;
            }

            try (Connection conn = DBConnection.getConnection()) {
                if (editId == null) {
                    // INSERT: title, content, target_role, section_id, created_by
                    java.util.List<String> colsList = new ArrayList<>();
                    java.util.List<Object> params = new ArrayList<>();
                    java.util.List<Integer> types = new ArrayList<>();

                    if (titleCol != null) { colsList.add(q(titleCol.name)); params.add(title); types.add(Types.VARCHAR); }
                    if (contentCol != null) { colsList.add(q(contentCol.name)); params.add(content); types.add(Types.LONGVARCHAR); }

                    if (targetRoleCol != null && role != null) {
                        colsList.add(q(targetRoleCol.name));
                        params.add(role.code); // DB'ye "all/student/teacher/admin"
                        types.add(Types.VARCHAR);
                    }

                    if (sectionIdCol != null) {
                        colsList.add(q(sectionIdCol.name));
                        if (secText.isEmpty()) {
                            params.add(null);
                            types.add(Types.INTEGER);
                        } else {
                            try {
                                params.add(Integer.parseInt(secText));
                                types.add(Types.INTEGER);
                            } catch (NumberFormatException nfe) {
                                JOptionPane.showMessageDialog(this, "Section ID must be an integer (or leave empty).");
                                return;
                            }
                        }
                    }

                    // created_by zorunlu
                    int by = resolveCurrentUserIdOrThrow(conn);
                    colsList.add(q(createdByCol.name));
                    params.add(by);
                    types.add(Types.INTEGER);

                    String sql = "INSERT INTO " + q(T_ANN) + " (" + String.join(", ", colsList) + ") VALUES (" +
                            String.join(", ", Collections.nCopies(colsList.size(), "?")) + ")";
                    try (PreparedStatement ps = conn.prepareStatement(sql)) {
                        bindParams(ps, params, types);
                        ps.executeUpdate();
                    }

                } else {
                    // UPDATE: created_by değiştirmiyoruz (audit)
                    java.util.List<String> sets = new ArrayList<>();
                    java.util.List<Object> params = new ArrayList<>();
                    java.util.List<Integer> types = new ArrayList<>();

                    if (titleCol != null) { sets.add(q(titleCol.name) + "=?"); params.add(title); types.add(Types.VARCHAR); }
                    if (contentCol != null) { sets.add(q(contentCol.name) + "=?"); params.add(content); types.add(Types.LONGVARCHAR); }

                    if (targetRoleCol != null && role != null) {
                        sets.add(q(targetRoleCol.name) + "=?");
                        params.add(role.code);
                        types.add(Types.VARCHAR);
                    }

                    if (sectionIdCol != null) {
                        sets.add(q(sectionIdCol.name) + "=?");
                        if (secText.isEmpty()) {
                            params.add(null);
                            types.add(Types.INTEGER);
                        } else {
                            try {
                                params.add(Integer.parseInt(secText));
                                types.add(Types.INTEGER);
                            } catch (NumberFormatException nfe) {
                                JOptionPane.showMessageDialog(this, "Section ID must be an integer (or leave empty).");
                                return;
                            }
                        }
                    }

                    if (sets.isEmpty()) {
                        JOptionPane.showMessageDialog(this, "No updatable columns found.");
                        return;
                    }

                    String sql = "UPDATE " + q(T_ANN) + " SET " + String.join(", ", sets) +
                                 " WHERE " + q(idCol.name) + "=?";
                    try (PreparedStatement ps = conn.prepareStatement(sql)) {
                        bindParams(ps, params, types);
                        ps.setInt(params.size() + 1, editId);
                        ps.executeUpdate();
                    }
                }

            } catch (SQLException ex) {
                showError("Failed to save announcement.", ex);
                return;
            }

            saved = true;
            dispose();
        }
    }

    private static class RoleItem {
        final String code;
        final String label;
        RoleItem(String code, String label) { this.code = code; this.label = label; }
        @Override public String toString() { return label; }
    }

    private int resolveCurrentUserIdOrThrow(Connection conn) throws SQLException {
        if (currentUserId != null && currentUserId.intValue() > 0) return currentUserId;

        // Eğer currentUserId pass etmiyorsan, users tablosundan admin bulmayı dener:
        Integer adminId = tryResolveAnyAdminIdFromUsers(conn);
        if (adminId != null) return adminId;

        throw new SQLException(
                "created_by is required but current admin user_id couldn't be resolved. " +
                "Fix: instantiate panel with new AdminAnnouncementsPanel(currentUserId)."
        );
    }

    private Integer tryResolveAnyAdminIdFromUsers(Connection conn) {
        try {
            if (!tableExists(conn, T_USR)) return null;

            Map<String, ColInfo> uCols = getColumns(conn, T_USR);
            ColInfo id = pick(uCols, "user_id", "id");
            if (id == null) return null;

            ColInfo role = pick(uCols, "role", "user_role", "type");
            ColInfo isAdmin = pick(uCols, "is_admin", "admin");

            if (role != null) {
                String sql = "SELECT " + q(id.name) + " FROM " + q(T_USR) +
                             " WHERE LOWER(" + q(role.name) + ")='admin' ORDER BY " + q(id.name) + " ASC LIMIT 1";
                try (Statement st = conn.createStatement();
                     ResultSet rs = st.executeQuery(sql)) {
                    if (rs.next()) return rs.getInt(1);
                }
            }

            if (isAdmin != null) {
                String sql = "SELECT " + q(id.name) + " FROM " + q(T_USR) +
                             " WHERE " + q(isAdmin.name) + "=1 ORDER BY " + q(id.name) + " ASC LIMIT 1";
                try (Statement st = conn.createStatement();
                     ResultSet rs = st.executeQuery(sql)) {
                    if (rs.next()) return rs.getInt(1);
                }
            }

        } catch (Exception ignored) {}
        return null;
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

    // ===== schema helpers =====
    private static class ColInfo {
        final String name;
        final int jdbcType;
        ColInfo(String name, int jdbcType) { this.name = name; this.jdbcType = jdbcType; }
    }

    private static Map<String, ColInfo> getColumns(Connection conn, String table) throws SQLException {
        Map<String, ColInfo> map = new HashMap<>();
        DatabaseMetaData md = conn.getMetaData();
        try (ResultSet rs = md.getColumns(conn.getCatalog(), null, table, null)) {
            while (rs.next()) {
                String c = rs.getString("COLUMN_NAME");
                int t = rs.getInt("DATA_TYPE");
                map.put(c.toLowerCase(Locale.ROOT), new ColInfo(c, t));
            }
        }
        return map;
    }

    private static boolean tableExists(Connection conn, String table) throws SQLException {
        DatabaseMetaData md = conn.getMetaData();
        try (ResultSet rs = md.getTables(conn.getCatalog(), null, table, new String[]{"TABLE"})) {
            return rs.next();
        }
    }

    private static ColInfo pick(Map<String, ColInfo> cols, String... candidates) {
        for (String c : candidates) {
            if (c == null) continue;
            ColInfo ci = cols.get(c.toLowerCase(Locale.ROOT));
            if (ci != null) return ci;
        }
        return null;
    }

    private static String q(String ident) { return "`" + ident + "`"; }

    private static String safe(String s) { return s == null ? "" : s; }

    private static int jdbcTypeGuess(int declared, Object v) {
        if (v == null) return declared;
        if (v instanceof Integer) return Types.INTEGER;
        if (v instanceof String) return Types.VARCHAR;
        return declared;
    }

    private static void bindParams(PreparedStatement ps, java.util.List<Object> params, java.util.List<Integer> types) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            Object v = params.get(i);
            int t = (i < types.size() ? types.get(i) : Types.VARCHAR);
            int idx = i + 1;
            if (v == null) ps.setNull(idx, t);
            else ps.setObject(idx, v, t);
        }
    }

    // ===== UI helpers =====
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
        javax.swing.table.TableColumn col = table.getColumnModel().getColumn(viewIndex);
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
