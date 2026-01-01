package okulyonetimiapp;

import javax.swing.*;
import javax.swing.event.ListSelectionEvent;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;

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

public class AdminMessagesPanel extends JPanel {

    private DefaultTableModel tableModel;
    private JTable table;

    private JLabel lblSummary;
    private JTextField txtSearch;

    private JButton btnAdd, btnEdit, btnDelete, btnRefresh;

    // mesaj tablosu
    private static final String T_MSG = "message";

    // users tablosu sende farklı olabilir diye aday listesi
    private static final String[] USER_TABLES = {"users", "user", "app_user", "account", "accounts"};

    public AdminMessagesPanel() {
        initUI();
        loadMessages(null);
    }

    private void initUI() {
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(0, 2, 6, 2));

        JLabel lblTitle = new JLabel("Messages");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        lblTitle.setForeground(new Color(15, 23, 42));

        lblSummary = new JLabel(" ");
        lblSummary.setHorizontalAlignment(SwingConstants.RIGHT);
        lblSummary.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblSummary.setForeground(new Color(107, 114, 128));

        top.add(lblTitle, BorderLayout.WEST);
        top.add(lblSummary, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        String[] cols = {"message_id", "From", "To", "Subject", "Sent"};
        tableModel = new DefaultTableModel(cols, 0);

        table = new JTable(tableModel) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        styleTable(table);
        hideColumn(0);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        JPanel wrapper = new DashboardFrame.RoundedPanel(18);
        wrapper.setLayout(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.setBackground(new Color(255, 255, 255, 230));
        wrapper.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);

        JLabel lblTableTitle = new JLabel("Messages List");
        lblTableTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 15));
        lblTableTitle.setForeground(new Color(15, 23, 42));
        header.add(lblTableTitle, BorderLayout.WEST);

        JPanel right = new JPanel();
        right.setOpaque(false);

        txtSearch = new JTextField(18);
        txtSearch.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        txtSearch.setToolTipText("Search: subject / body / user");
        txtSearch.addActionListener(e -> loadMessages(txtSearch.getText()));

        JButton btnSearch = new JButton("Search");
        btnSearch.addActionListener(e -> loadMessages(txtSearch.getText()));

        btnAdd = new JButton("Add");
        btnEdit = new JButton("Edit");
        btnDelete = new JButton("Delete");
        btnRefresh = new JButton("Refresh");

        btnAdd.addActionListener(this::onAdd);
        btnEdit.addActionListener(this::onEdit);
        btnDelete.addActionListener(this::onDelete);
        btnRefresh.addActionListener(e -> { txtSearch.setText(""); loadMessages(null); });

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

    private void loadMessages(String keyword) {
        tableModel.setRowCount(0);
        int total = 0;

        try (Connection conn = DBConnection.getConnection()) {
            if (!tableExists(conn, T_MSG)) throw new SQLException("Table '" + T_MSG + "' doesn't exist");

            Map<String, ColInfo> msgCols = getColumns(conn, T_MSG);
            ColInfo idCol = pick(msgCols, "message_id", "id");
            if (idCol == null) throw new SQLException("No PK column found for table: " + T_MSG);

            ColInfo fromCol = pick(msgCols, "sender_user_id", "sender_id", "from_user_id", "from_id", "sender");
            ColInfo toCol   = pick(msgCols, "receiver_user_id", "receiver_id", "to_user_id", "to_id", "receiver");
            ColInfo subjCol = pick(msgCols, "subject", "title");
            ColInfo bodyCol = pick(msgCols, "body", "content", "text", "message_text", "details");
            ColInfo sentCol = pick(msgCols, "sent_at", "created_at", "sent_time", "date", "created_on");

            // users tablosunu bul
            String tUser = resolveExistingTable(conn, USER_TABLES);
            boolean hasUsers = (tUser != null);

            ColInfo userIdCol = null, userNameCol = null;
            if (hasUsers) {
                Map<String, ColInfo> uCols = getColumns(conn, tUser);
                userIdCol = pick(uCols, "user_id", "id");
                userNameCol = pick(uCols, "username", "user_name", "email", "name");
                if (userIdCol == null || userNameCol == null) hasUsers = false;
            }

            String joinSql = "";
            String fromExpr = (fromCol != null ? "m." + q(fromCol.name) : "NULL");
            String toExpr   = (toCol != null ? "m." + q(toCol.name) : "NULL");

            if (hasUsers && fromCol != null) {
                joinSql += " LEFT JOIN " + q(tUser) + " uf ON m." + q(fromCol.name) + " = uf." + q(userIdCol.name) + " ";
                fromExpr = "uf." + q(userNameCol.name);
            }
            if (hasUsers && toCol != null) {
                joinSql += " LEFT JOIN " + q(tUser) + " ut ON m." + q(toCol.name) + " = ut." + q(userIdCol.name) + " ";
                toExpr = "ut." + q(userNameCol.name);
            }

            boolean hasKey = keyword != null && !keyword.trim().isEmpty();
            java.util.List<String> where = new ArrayList<>();
            if (hasKey) {
                if (subjCol != null) where.add("m." + q(subjCol.name) + " LIKE ?");
                if (bodyCol != null) where.add("m." + q(bodyCol.name) + " LIKE ?");
                if (hasUsers && userNameCol != null) {
                    where.add("uf." + q(userNameCol.name) + " LIKE ?");
                    where.add("ut." + q(userNameCol.name) + " LIKE ?");
                }
            }

            String sql =
                    "SELECT " +
                            "m." + q(idCol.name) + " AS message_id, " +
                            fromExpr + " AS from_name, " +
                            toExpr + " AS to_name, " +
                            (subjCol != null ? "m." + q(subjCol.name) : "''") + " AS subject, " +
                            (sentCol != null ? "m." + q(sentCol.name) : "NULL") + " AS sent_val " +
                    "FROM " + q(T_MSG) + " m " +
                    joinSql +
                    (hasKey && !where.isEmpty() ? " WHERE " + String.join(" OR ", where) : "") +
                    " ORDER BY m." + q(idCol.name) + " DESC";

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                if (hasKey && !where.isEmpty()) {
                    String k = "%" + keyword.trim() + "%";
                    int idx = 1;
                    if (subjCol != null) ps.setString(idx++, k);
                    if (bodyCol != null) ps.setString(idx++, k);
                    if (hasUsers && userNameCol != null) {
                        ps.setString(idx++, k);
                        ps.setString(idx++, k);
                    }
                }

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        total++;
                        int id = rs.getInt("message_id");
                        String from = safe(rs.getString("from_name"));
                        String to = safe(rs.getString("to_name"));
                        String subject = safe(rs.getString("subject"));
                        Object sentObj = rs.getObject("sent_val");
                        String sent = sentObj == null ? "-" : String.valueOf(sentObj);

                        if (from.isBlank()) from = "-";
                        if (to.isBlank()) to = "-";
                        if (subject.isBlank()) subject = "-";

                        tableModel.addRow(new Object[]{id, from, to, subject, sent});
                    }
                }
            }

        } catch (SQLException e) {
            showError("DB error while loading messages.", e);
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
        MessageDialog dlg = new MessageDialog(SwingUtilities.getWindowAncestor(this), "Add Message", null);
        dlg.setVisible(true);
        if (dlg.saved) loadMessages(txtSearch.getText());
    }

    private void onEdit(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;

        int id = (Integer) table.getValueAt(row, 0);
        MessageDialog dlg = new MessageDialog(SwingUtilities.getWindowAncestor(this), "Edit Message", id);
        dlg.setVisible(true);
        if (dlg.saved) loadMessages(txtSearch.getText());
    }

    private void onDelete(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;

        int id = (Integer) table.getValueAt(row, 0);

        int ok = JOptionPane.showConfirmDialog(this, "Delete this message?", "Confirm", JOptionPane.YES_NO_OPTION);
        if (ok != JOptionPane.YES_OPTION) return;

        try (Connection conn = DBConnection.getConnection()) {
            Map<String, ColInfo> cols = getColumns(conn, T_MSG);
            ColInfo idCol = pick(cols, "message_id", "id");
            if (idCol == null) throw new SQLException("No PK column found for table: " + T_MSG);

            String sql = "DELETE FROM " + q(T_MSG) + " WHERE " + q(idCol.name) + " = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, id);
                ps.executeUpdate();
            }

            loadMessages(txtSearch.getText());
        } catch (SQLException ex) {
            showError("Failed to delete message.", ex);
        }
    }

    // ===== Dialog =====
    private class MessageDialog extends JDialog {
        boolean saved = false;
        Integer editId;

        JComboBox<ComboItem> cbFrom = new JComboBox<>();
        JComboBox<ComboItem> cbTo = new JComboBox<>();
        JTextField txtSubject = new JTextField();
        JTextArea txtBody = new JTextArea(8, 28);

        ColInfo idCol, fromCol, toCol, subjCol, bodyCol;

        // users resolution
        boolean canUseUsers = false;
        String tUser;
        ColInfo userIdCol, userNameCol;

        // admin filter columns
        ColInfo isAdminCol;   // is_admin
        ColInfo roleCol;      // role/user_role/user_type...

        MessageDialog(Window owner, String title, Integer editId) {
            super(owner, title, ModalityType.APPLICATION_MODAL);
            this.editId = editId;

            JPanel root = new JPanel(new BorderLayout(0, 10));
            root.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

            JLabel head = new JLabel(editId == null ? "Create Message" : "Edit Message");
            head.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 14));
            root.add(head, BorderLayout.NORTH);

            JPanel form = new JPanel(new GridBagLayout());
            GridBagConstraints gc = new GridBagConstraints();
            gc.insets = new Insets(6, 6, 6, 6);
            gc.fill = GridBagConstraints.HORIZONTAL;

            JScrollPane sp = new JScrollPane(txtBody);
            sp.setPreferredSize(new Dimension(360, 160));

            int r = 0;
            addRow(form, gc, r++, "From (Admin)", cbFrom);
            addRow(form, gc, r++, "To (User)", cbTo);
            addRow(form, gc, r++, "Subject", txtSubject);
            addRow(form, gc, r++, "Body", sp);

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

            resolveColumnsAndLoadUsers();
            if (editId != null) fillEdit();
        }

        private void resolveColumnsAndLoadUsers() {
            try (Connection conn = DBConnection.getConnection()) {
                Map<String, ColInfo> msgCols = getColumns(conn, T_MSG);

                idCol = pick(msgCols, "message_id", "id");
                fromCol = pick(msgCols, "sender_user_id", "sender_id", "from_user_id", "from_id", "sender");
                toCol   = pick(msgCols, "receiver_user_id", "receiver_id", "to_user_id", "to_id", "receiver");
                subjCol = pick(msgCols, "subject", "title");
                bodyCol = pick(msgCols, "body", "content", "text", "message_text", "details");

                tUser = resolveExistingTable(conn, USER_TABLES);
                canUseUsers = (tUser != null);
                if (canUseUsers) {
                    Map<String, ColInfo> uCols = getColumns(conn, tUser);
                    userIdCol = pick(uCols, "user_id", "id");
                    userNameCol = pick(uCols, "username", "user_name", "email", "name");
                    if (userIdCol == null || userNameCol == null) canUseUsers = false;

                    // admin detection
                    isAdminCol = pick(uCols, "is_admin", "admin");
                    roleCol = pick(uCols, "role", "user_role", "user_type", "account_type", "type");
                }

                cbFrom.removeAllItems();
                cbTo.removeAllItems();

                if (canUseUsers) {
                    // From: sadece admin
                    for (ComboItem it : loadAdminUsers(conn)) cbFrom.addItem(it);

                    // To: herkes
                    for (ComboItem it : loadAllUsers(conn)) cbTo.addItem(it);

                    if (cbFrom.getItemCount() == 0) {
                        // admin bulunamadıysa fallback (en azından panel çalışsın)
                        for (ComboItem it : loadAllUsers(conn)) cbFrom.addItem(it);
                    }

                } else {
                    cbFrom.setEnabled(false);
                    cbTo.setEnabled(false);
                }

            } catch (SQLException ignored) {}
        }

        private java.util.List<ComboItem> loadAllUsers(Connection conn) throws SQLException {
            String sql = "SELECT " + q(userIdCol.name) + ", " + q(userNameCol.name) +
                         " FROM " + q(tUser) + " ORDER BY " + q(userNameCol.name);
            java.util.List<ComboItem> list = new ArrayList<>();
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery(sql)) {
                while (rs.next()) {
                    list.add(new ComboItem(rs.getInt(1), rs.getString(2)));
                }
            }
            return list;
        }

        private java.util.List<ComboItem> loadAdminUsers(Connection conn) throws SQLException {
            java.util.List<ComboItem> list = new ArrayList<>();

            String where = null;
            java.util.List<Object> params = new ArrayList<>();
            java.util.List<Integer> types = new ArrayList<>();

            if (isAdminCol != null) {
                // is_admin = 1
                where = q(isAdminCol.name) + " = ?";
                params.add(1);
                types.add(Types.INTEGER);
            } else if (roleCol != null) {
                // role/user_type içinde admin yakala (string)
                where = "LOWER(" + q(roleCol.name) + ") IN (?, ?)";
                params.add("admin");
                params.add("administrator");
                types.add(Types.VARCHAR);
                types.add(Types.VARCHAR);
            }

            String sql =
                    "SELECT " + q(userIdCol.name) + ", " + q(userNameCol.name) +
                    " FROM " + q(tUser) +
                    (where != null ? " WHERE " + where : "") +
                    " ORDER BY " + q(userNameCol.name);

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                bindParams(ps, params, types);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(new ComboItem(rs.getInt(1), rs.getString(2)));
                    }
                }
            }
            return list;
        }

        private void fillEdit() {
            if (idCol == null) return;

            String sql = "SELECT * FROM " + q(T_MSG) + " WHERE " + q(idCol.name) + " = ?";
            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, editId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        if (subjCol != null) txtSubject.setText(safe(rs.getString(subjCol.name)));
                        if (bodyCol != null) txtBody.setText(safe(rs.getString(bodyCol.name)));

                        if (canUseUsers && fromCol != null) {
                            int fid = rs.getInt(fromCol.name);
                            if (!rs.wasNull()) selectComboById(cbFrom, fid);
                        }
                        if (canUseUsers && toCol != null) {
                            int tid = rs.getInt(toCol.name);
                            if (!rs.wasNull()) selectComboById(cbTo, tid);
                        }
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
            if (idCol == null) {
                JOptionPane.showMessageDialog(this, "Schema error: PK column not found.");
                return;
            }
            if (subjCol != null && txtSubject.getText().trim().isEmpty()) {
                JOptionPane.showMessageDialog(this, "Subject is required.");
                return;
            }
            if (bodyCol != null && txtBody.getText().trim().isEmpty()) {
                JOptionPane.showMessageDialog(this, "Body is required.");
                return;
            }
            if (!canUseUsers) {
                JOptionPane.showMessageDialog(this, "Users table not available. Cannot create messages.");
                return;
            }
            if (cbFrom.getSelectedItem() == null || cbTo.getSelectedItem() == null) {
                JOptionPane.showMessageDialog(this, "From and To are required.");
                return;
            }

            ComboItem from = (ComboItem) cbFrom.getSelectedItem();
            ComboItem to = (ComboItem) cbTo.getSelectedItem();
            String subject = txtSubject.getText().trim();
            String body = txtBody.getText().trim();

            try (Connection conn = DBConnection.getConnection()) {
                if (editId == null) {
                    java.util.List<String> cols = new ArrayList<>();
                    java.util.List<Object> params = new ArrayList<>();
                    java.util.List<Integer> types = new ArrayList<>();

                    if (fromCol != null) { cols.add(q(fromCol.name)); params.add(from.id); types.add(Types.INTEGER); }
                    if (toCol != null)   { cols.add(q(toCol.name));   params.add(to.id);   types.add(Types.INTEGER); }
                    if (subjCol != null) { cols.add(q(subjCol.name)); params.add(subject); types.add(Types.VARCHAR); }
                    if (bodyCol != null) { cols.add(q(bodyCol.name)); params.add(body);    types.add(Types.VARCHAR); }

                    if (cols.isEmpty()) {
                        JOptionPane.showMessageDialog(this, "No writable columns found in table.");
                        return;
                    }

                    String sql = "INSERT INTO " + q(T_MSG) + " (" + String.join(", ", cols) + ") VALUES (" +
                            String.join(", ", Collections.nCopies(cols.size(), "?")) + ")";
                    try (PreparedStatement ps = conn.prepareStatement(sql)) {
                        bindParams(ps, params, types);
                        ps.executeUpdate();
                    }
                } else {
                    java.util.List<String> sets = new ArrayList<>();
                    java.util.List<Object> params = new ArrayList<>();
                    java.util.List<Integer> types = new ArrayList<>();

                    if (fromCol != null) { sets.add(q(fromCol.name) + "=?"); params.add(from.id); types.add(Types.INTEGER); }
                    if (toCol != null)   { sets.add(q(toCol.name) + "=?");   params.add(to.id);   types.add(Types.INTEGER); }
                    if (subjCol != null) { sets.add(q(subjCol.name) + "=?"); params.add(subject); types.add(Types.VARCHAR); }
                    if (bodyCol != null) { sets.add(q(bodyCol.name) + "=?"); params.add(body);    types.add(Types.VARCHAR); }

                    if (sets.isEmpty()) {
                        JOptionPane.showMessageDialog(this, "No updatable columns found in table.");
                        return;
                    }

                    String sql = "UPDATE " + q(T_MSG) + " SET " + String.join(", ", sets) +
                                 " WHERE " + q(idCol.name) + "=?";
                    try (PreparedStatement ps = conn.prepareStatement(sql)) {
                        bindParams(ps, params, types);
                        ps.setInt(params.size() + 1, editId);
                        ps.executeUpdate();
                    }
                }
            } catch (SQLException ex) {
                showError("Failed to save message.", ex);
                return;
            }

            saved = true;
            dispose();
        }
    }

    private static class ComboItem {
        final int id; final String name;
        ComboItem(int id, String name) { this.id = id; this.name = name; }
        @Override public String toString() { return name; }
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

    private static String resolveExistingTable(Connection conn, String[] candidates) throws SQLException {
        for (String t : candidates) {
            if (tableExists(conn, t)) return t;
        }
        return null;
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
        TableColumn col = table.getColumnModel().getColumn(viewIndex);
        col.setMinWidth(0);
        col.setMaxWidth(0);
        col.setPreferredWidth(0);
    }

    private void showError(String msg, Exception e) {
        e.printStackTrace();
        JOptionPane.showMessageDialog(this, msg + "\n" + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
    }
}
