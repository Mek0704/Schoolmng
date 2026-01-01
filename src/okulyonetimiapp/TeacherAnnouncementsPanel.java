package okulyonetimiapp;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.ListSelectionEvent;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;
import java.util.ArrayList;

public class TeacherAnnouncementsPanel extends JPanel {

    private final UserSession session;

    private JComboBox<SectionItem> cmbSection;
    private JTextField txtTitle;
    private JTextArea txtContent;

    private JTextField txtSearch;
    private JLabel lblSummary;

    private JTable table;
    private DefaultTableModel tableModel;

    public TeacherAnnouncementsPanel(UserSession session) {
        this.session = session;
        initUI();
        loadSections();
        loadMyAnnouncements(null);
    }

    private void initUI() {
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));

        // ===== Top bar =====
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(new EmptyBorder(0, 2, 6, 2));

        JLabel lblTitle = new JLabel("Announcements");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        lblTitle.setForeground(new Color(15, 23, 42));

        // role yazısını kaldırdım:
        JLabel lblUser = new JLabel(session.getUsername());
        lblUser.setHorizontalAlignment(SwingConstants.RIGHT);
        lblUser.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblUser.setForeground(new Color(107, 114, 128));

        top.add(lblTitle, BorderLayout.WEST);
        top.add(lblUser, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        // ===== Form Card =====
        JPanel formCard = new DashboardFrame.RoundedPanel(18);
        formCard.setOpaque(false);
        formCard.setBackground(new Color(255, 255, 255, 230));
        formCard.setLayout(new BorderLayout());
        formCard.setBorder(new EmptyBorder(14, 18, 14, 18));

        JPanel formHeader = new JPanel(new BorderLayout(10, 0));
        formHeader.setOpaque(false);

        JLabel lblFormTitle = new JLabel("Create Announcement");
        lblFormTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 15));
        lblFormTitle.setForeground(new Color(15, 23, 42));
        formHeader.add(lblFormTitle, BorderLayout.WEST);

        JPanel formActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        formActions.setOpaque(false);

        JButton btnSend = new JButton("Send");
        JButton btnClear = new JButton("Clear");
        JButton btnRefresh = new JButton("Refresh");

        btnSend.addActionListener(e -> postAnnouncement());
        btnClear.addActionListener(e -> {
            txtTitle.setText("");
            txtContent.setText("");
            txtTitle.requestFocus();
        });
        btnRefresh.addActionListener(e -> loadMyAnnouncements(txtSearch.getText()));

        formActions.add(btnSend);
        formActions.add(btnClear);
        formActions.add(btnRefresh);

        formHeader.add(formActions, BorderLayout.EAST);

        JPanel formBody = new JPanel(new GridBagLayout());
        formBody.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(6, 6, 6, 6);
        gc.fill = GridBagConstraints.HORIZONTAL;

        cmbSection = new JComboBox<>();
        cmbSection.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        cmbSection.setPreferredSize(new Dimension(420, 28));

        txtTitle = new JTextField();
        txtTitle.setFont(new Font("Segoe UI", Font.PLAIN, 12));

        txtContent = new JTextArea(6, 40);
        txtContent.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        txtContent.setLineWrap(true);
        txtContent.setWrapStyleWord(true);

        JScrollPane spContent = new JScrollPane(txtContent);
        spContent.setPreferredSize(new Dimension(760, 140));

        int r = 0;
        addRow(formBody, gc, r++, "Section", cmbSection);
        addRow(formBody, gc, r++, "Title", txtTitle);

        gc.gridy = r; gc.gridx = 0; gc.weightx = 0;
        JLabel lContent = new JLabel("Content");
        lContent.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        formBody.add(lContent, gc);

        gc.gridx = 1; gc.weightx = 1;
        formBody.add(spContent, gc);

        formCard.add(formHeader, BorderLayout.NORTH);
        formCard.add(formBody, BorderLayout.CENTER);

        // ===== Table Card =====
        JPanel tableCard = new DashboardFrame.RoundedPanel(18);
        tableCard.setOpaque(false);
        tableCard.setBackground(new Color(255, 255, 255, 230));
        tableCard.setLayout(new BorderLayout());
        tableCard.setBorder(new EmptyBorder(14, 18, 14, 18));

        JPanel tableHeader = new JPanel(new BorderLayout(10, 0));
        tableHeader.setOpaque(false);

        JLabel lblTableTitle = new JLabel("My Announcements");
        lblTableTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 15));
        lblTableTitle.setForeground(new Color(15, 23, 42));
        tableHeader.add(lblTableTitle, BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);

        lblSummary = new JLabel(" ");
        lblSummary.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblSummary.setForeground(new Color(107, 114, 128));

        txtSearch = new JTextField(18);
        txtSearch.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        txtSearch.setToolTipText("Search: title / content");
        txtSearch.addActionListener(e -> loadMyAnnouncements(txtSearch.getText()));

        JButton btnSearch = new JButton("Search");
        btnSearch.addActionListener(e -> loadMyAnnouncements(txtSearch.getText()));

        right.add(txtSearch);
        right.add(btnSearch);
        right.add(lblSummary);

        tableHeader.add(right, BorderLayout.EAST);

        tableModel = new DefaultTableModel(new Object[]{"Title", "Created At", "Course/Section", "Target"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };

        table = new JTable(tableModel);
        styleTable(table);

        JScrollPane spTable = new JScrollPane(table);
        spTable.setBorder(BorderFactory.createEmptyBorder());

        tableCard.add(tableHeader, BorderLayout.NORTH);
        tableCard.add(spTable, BorderLayout.CENTER);

        // ===== Main =====
        JPanel center = new JPanel(new BorderLayout(0, 14));
        center.setOpaque(false);
        center.add(formCard, BorderLayout.NORTH);
        center.add(tableCard, BorderLayout.CENTER);

        add(center, BorderLayout.CENTER);
    }

    private void loadSections() {
        cmbSection.removeAllItems();

        // teacher announcement sadece section’a gitsin:
        cmbSection.addItem(new SectionItem(null, "Select a section..."));

        String sql = """
                SELECT
                    sec.section_id,
                    CONCAT(c.code, ' ', sec.section_code, ' - ', t.year, ' ', t.term_name) AS label
                FROM teacher te
                JOIN section sec ON sec.teacher_id = te.teacher_id
                JOIN course c ON sec.course_id = c.course_id
                JOIN term t ON sec.term_id = t.term_id
                WHERE te.user_id = ?
                ORDER BY t.year DESC, t.term_name DESC, c.code, sec.section_code
                """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, session.getUserId());

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    cmbSection.addItem(new SectionItem(
                            rs.getInt("section_id"),
                            rs.getString("label")
                    ));
                }
            }

        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(
                    this,
                    "Sections yüklenirken hata oluştu:\n" + ex.getMessage(),
                    "Veritabanı Hatası",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void postAnnouncement() {
        SectionItem secItem = (SectionItem) cmbSection.getSelectedItem();
        String title = txtTitle.getText().trim();
        String content = txtContent.getText().trim();

        if (secItem == null || secItem.id == null) {
            JOptionPane.showMessageDialog(
                    this,
                    "Lütfen bir section seç.\nTeacher duyurusu sadece kendi section öğrencilerine gitmeli.",
                    "Uyarı",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        if (title.isEmpty() || content.isEmpty()) {
            JOptionPane.showMessageDialog(
                    this,
                    "Title ve Content boş olamaz.",
                    "Uyarı",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        // created_at DB default (CURRENT_TIMESTAMP)
        // target_role sabit: Student
        String sql = """
                INSERT INTO announcement (title, content, created_by, target_role, section_id)
                VALUES (?, ?, ?, 'Student', ?)
                """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, title);
            ps.setString(2, content);
            ps.setInt(3, session.getUserId());
            ps.setInt(4, secItem.id);

            ps.executeUpdate();

            // İstersen “başarılı” popupını tamamen kapatırız, sadece hata gösteririz.
            JOptionPane.showMessageDialog(
                    this,
                    "Duyuru gönderildi.",
                    "Bilgi",
                    JOptionPane.INFORMATION_MESSAGE
            );

            txtTitle.setText("");
            txtContent.setText("");
            loadMyAnnouncements(txtSearch.getText());

        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(
                    this,
                    "Duyuru kaydedilirken hata oluştu:\n" + ex.getMessage(),
                    "Veritabanı Hatası",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void loadMyAnnouncements(String keyword) {
        tableModel.setRowCount(0);
        int total = 0;

        boolean hasKey = keyword != null && !keyword.trim().isEmpty();
        String k = hasKey ? "%" + keyword.trim() + "%" : null;

        String sql = """
                SELECT
                    a.title,
                    a.created_at,
                    a.target_role,
                    c.code,
                    sec.section_code
                FROM announcement a
                LEFT JOIN section sec ON a.section_id = sec.section_id
                LEFT JOIN course c ON sec.course_id = c.course_id
                WHERE a.created_by = ?
                """ + (hasKey ? " AND (a.title LIKE ? OR a.content LIKE ?) " : "") + """
                ORDER BY a.created_at DESC
                LIMIT 50
                """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            int idx = 1;
            ps.setInt(idx++, session.getUserId());
            if (hasKey) {
                ps.setString(idx++, k);
                ps.setString(idx++, k);
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    total++;

                    String code = rs.getString("code");
                    String sectionCode = rs.getString("section_code");
                    String courseSection = (code == null) ? "-" : (code + " " + (sectionCode == null ? "" : sectionCode));

                    tableModel.addRow(new Object[]{
                            rs.getString("title"),
                            rs.getTimestamp("created_at"),
                            courseSection,
                            rs.getString("target_role")
                    });
                }
            }

        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(
                    this,
                    "Duyurular yüklenirken hata oluştu:\n" + ex.getMessage(),
                    "Veritabanı Hatası",
                    JOptionPane.ERROR_MESSAGE
            );
        }

        lblSummary.setText("Total: " + total);
    }

    private static class SectionItem {
        final Integer id;
        final String label;
        SectionItem(Integer id, String label) { this.id = id; this.label = label; }
        @Override public String toString() { return label; }
    }

    private void addRow(JPanel p, GridBagConstraints gc, int row, String label, JComponent comp) {
        gc.gridy = row;

        gc.gridx = 0; gc.weightx = 0;
        JLabel l = new JLabel(label);
        l.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        l.setForeground(new Color(15, 23, 42));
        p.add(l, gc);

        gc.gridx = 1; gc.weightx = 1;
        p.add(comp, gc);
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
}
