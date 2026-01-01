package okulyonetimiapp;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.sql.*;
import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;

public class AdminUsersPanel extends JPanel {

    private DefaultTableModel tableModel;
    private JTable table;
    private JLabel lblSummary;
    private JButton btnAdd, btnToggle, btnReset, btnDelete, btnRefresh;

    public AdminUsersPanel() {
        initUI();
        loadUsers();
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

    private void initUI() {
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(0, 2, 6, 2));

        JLabel lblTitle = new JLabel("Users Management");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        lblTitle.setForeground(new Color(15, 23, 42));

        lblSummary = new JLabel(" ");
        lblSummary.setHorizontalAlignment(SwingConstants.RIGHT);
        lblSummary.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblSummary.setForeground(new Color(107, 114, 128));

        top.add(lblTitle, BorderLayout.WEST);
        top.add(lblSummary, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        actions.setOpaque(false);

        btnAdd = new JButton("Add Admin");
        btnToggle = new JButton("Toggle Active");
        btnReset = new JButton("Reset Password");
        btnDelete = new JButton("Delete User");
        btnDelete.setForeground(new Color(220, 38, 38));
        btnRefresh = new JButton("Refresh");

        actions.add(btnAdd);
        actions.add(btnToggle);
        actions.add(btnReset);
        actions.add(btnDelete);
        actions.add(btnRefresh);

        // Kolon Yapısı: ID, İsim, Soyisim, Kullanıcı Adı, Email, Rol, Durum
        String[] cols = {"ID", "First Name", "Last Name", "Username", "Email", "Role", "Status"};
        tableModel = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int row, int col) { return false; }
        };

        table = new JTable(tableModel);
        styleTable(table);

        JPanel wrapper = new DashboardFrame.RoundedPanel(18);
        wrapper.setLayout(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.setBackground(new Color(255, 255, 255, 230));
        wrapper.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        wrapper.add(new JLabel("Users List", SwingConstants.LEFT), BorderLayout.NORTH);
        wrapper.add(scroll, BorderLayout.CENTER);
        wrapper.add(actions, BorderLayout.SOUTH);

        add(wrapper, BorderLayout.CENTER);

        btnRefresh.addActionListener(e -> loadUsers());
        btnAdd.addActionListener(e -> onAddAdminUser());
        btnToggle.addActionListener(e -> onToggleActive());
        btnReset.addActionListener(e -> onResetPassword());
        btnDelete.addActionListener(e -> onDeleteUser());
    }

    private void loadUsers() {
        tableModel.setRowCount(0);
        int total = 0, active = 0;

        String sql = """
            SELECT 
                u.user_id, 
                COALESCE(s.first_name, t.first_name, 'System') AS first_name,
                COALESCE(s.last_name, t.last_name, 'Admin') AS last_name,
                u.username, u.email, u.role, u.is_active 
            FROM users u
            LEFT JOIN student s ON u.user_id = s.user_id
            LEFT JOIN teacher t ON u.user_id = t.user_id
            ORDER BY u.user_id DESC
            """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                total++;
                int isActive = rs.getInt("is_active");
                if (isActive == 1) active++;
                tableModel.addRow(new Object[]{
                    rs.getInt("user_id"), 
                    rs.getString("first_name"), 
                    rs.getString("last_name"),
                    rs.getString("username"), 
                    rs.getString("email"), 
                    rs.getString("role"),
                    isActive == 1 ? "Active" : "Passive"
                });
            }
        } catch (SQLException ex) { showError("Veri Yükleme Hatası", ex); }
        lblSummary.setText(String.format("Total: %d   •   Active: %d", total, active));
    }

    private void onDeleteUser() {
        int row = table.getSelectedRow();
        if (row < 0) { JOptionPane.showMessageDialog(this, "Silmek için bir kullanıcı seçin."); return; }

        int userId = (int) tableModel.getValueAt(row, 0);
        String username = (String) tableModel.getValueAt(row, 3);
        String role = (String) tableModel.getValueAt(row, 5);

        int confirm = JOptionPane.showConfirmDialog(this, 
            username + " kullanıcısını ve TÜM verilerini (yoklamalar, notlar vb.) silmek istediğinize emin misiniz?", 
            "KRİTİK UYARI", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        
        if (confirm != JOptionPane.YES_OPTION) return;

        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                if ("Student".equalsIgnoreCase(role)) {
                    // Yoklamaları sil
                    execute(conn, "DELETE FROM attendance WHERE enrollment_id IN (SELECT enrollment_id FROM enrollment WHERE student_id = (SELECT student_id FROM student WHERE user_id = ?))", userId);
                    // Ders kayıtlarını sil
                    execute(conn, "DELETE FROM enrollment WHERE student_id = (SELECT student_id FROM student WHERE user_id = ?)", userId);
                    // Öğrenci profilini sil
                    execute(conn, "DELETE FROM student WHERE user_id = ?", userId);
                } 
                else if ("Teacher".equalsIgnoreCase(role)) {
                    // Hocanın derslerindeki tüm yoklamaları sil
                    execute(conn, "DELETE FROM attendance WHERE enrollment_id IN (SELECT enrollment_id FROM enrollment WHERE section_id IN (SELECT section_id FROM section WHERE teacher_id = (SELECT teacher_id FROM teacher WHERE user_id = ?)))", userId);
                    // Hocanın derslerindeki öğrenci kayıtlarını sil
                    execute(conn, "DELETE FROM enrollment WHERE section_id IN (SELECT section_id FROM section WHERE teacher_id = (SELECT teacher_id FROM teacher WHERE user_id = ?))", userId);
                    // Hocanın ders programını, şubelerini ve profilini sil
                    execute(conn, "DELETE FROM schedule_slot WHERE section_id IN (SELECT section_id FROM section WHERE teacher_id = (SELECT teacher_id FROM teacher WHERE user_id = ?))", userId);
                    execute(conn, "DELETE FROM section WHERE teacher_id = (SELECT teacher_id FROM teacher WHERE user_id = ?)", userId);
                    execute(conn, "DELETE FROM teacher WHERE user_id = ?", userId);
                }

                // En son ana kullanıcı kaydını sil
                execute(conn, "DELETE FROM users WHERE user_id = ?", userId);

                conn.commit();
                JOptionPane.showMessageDialog(this, "Kullanıcı başarıyla temizlendi.");
                loadUsers();
            } catch (SQLException ex) {
                conn.rollback();
                showError("Veritabanı Silme Hatası", ex);
            } finally { conn.setAutoCommit(true); }
        } catch (SQLException ex) { showError("Bağlantı Hatası", ex); }
    }

    private void execute(Connection conn, String sql, int id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    private void onToggleActive() {
        int row = table.getSelectedRow();
        if (row < 0) return;
        int userId = (int) tableModel.getValueAt(row, 0);
        try (Connection conn = DBConnection.getConnection(); 
             PreparedStatement ps = conn.prepareStatement("UPDATE users SET is_active = CASE WHEN is_active=1 THEN 0 ELSE 1 END WHERE user_id = ?")) {
            ps.setInt(1, userId);
            ps.executeUpdate();
            loadUsers();
        } catch (SQLException ex) { showError("Güncelleme Hatası", ex); }
    }

    private void onResetPassword() {
        int row = table.getSelectedRow();
        if (row < 0) return;
        int userId = (int) tableModel.getValueAt(row, 0);
        String newPass = JOptionPane.showInputDialog(this, "Yeni şifre:");
        if (newPass == null || newPass.trim().isEmpty()) return;
        try (Connection conn = DBConnection.getConnection(); 
             PreparedStatement ps = conn.prepareStatement("UPDATE users SET password_hash = ? WHERE user_id = ?")) {
            ps.setString(1, newPass);
            ps.setInt(2, userId);
            ps.executeUpdate();
            JOptionPane.showMessageDialog(this, "Şifre güncellendi.");
        } catch (SQLException ex) { showError("Şifre Hatası", ex); }
    }

    private void onAddAdminUser() {
        JTextField tfUser = new JTextField();
        JPasswordField pfPass = new JPasswordField();
        Object[] msg = {"Username:", tfUser, "Password:", pfPass};
        int res = JOptionPane.showConfirmDialog(this, msg, "Add Admin", JOptionPane.OK_CANCEL_OPTION);
        if (res == JOptionPane.OK_OPTION) {
            try (Connection conn = DBConnection.getConnection(); 
                 PreparedStatement ps = conn.prepareStatement("INSERT INTO users (username, password_hash, role, is_active) VALUES (?, ?, 'Admin', 1)")) {
                ps.setString(1, tfUser.getText());
                ps.setString(2, new String(pfPass.getPassword()));
                ps.executeUpdate();
                loadUsers();
            } catch (SQLException ex) { showError("Ekleme Hatası", ex); }
        }
    }

    private void showError(String title, Exception e) {
        JOptionPane.showMessageDialog(this, title + ": " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
    }
}