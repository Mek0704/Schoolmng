package okulyonetimiapp;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class MyAnnouncementsPanel extends JPanel {

    private final UserSession session;
    private JTable table;
    private DefaultTableModel tableModel;
    private JTextArea txtFullContent; // Büyük içerik alanı
    private List<String> fullContents = new ArrayList<>(); // Tam metinleri tutmak için

    public MyAnnouncementsPanel(UserSession session) {
        this.session = session;
        initUI();
        loadAnnouncements();
    }

    private void initUI() {
        setLayout(new BorderLayout());
        setOpaque(false);

        // Üst bar
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(new EmptyBorder(4, 2, 10, 2));

        JLabel lblTitle = new JLabel("Announcements");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        lblTitle.setForeground(new Color(15, 23, 42));

        top.add(lblTitle, BorderLayout.WEST);
        add(top, BorderLayout.NORTH);

        // Tablo
        tableModel = new DefaultTableModel(
                new Object[] { "Date", "Title", "Course/Section", "From", "Short Content" }, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        };

        table = new JTable(tableModel);
        table.setRowHeight(24);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        
        // Tablo seçildiğinde büyük alana yazdır
        table.getSelectionModel().addListSelectionListener(e -> {
            int row = table.getSelectedRow();
            if (row != -1 && row < fullContents.size()) {
                txtFullContent.setText(fullContents.get(row));
            }
        });

        JScrollPane scrollTable = new JScrollPane(table);
        scrollTable.setPreferredSize(new Dimension(0, 250)); // Tablo yüksekliği sabitlendi

        // Büyük İçerik Alanı (Mesaj atma alanı gibi büyük)
        txtFullContent = new JTextArea();
        txtFullContent.setEditable(false);
        txtFullContent.setLineWrap(true);
        txtFullContent.setWrapStyleWord(true);
        txtFullContent.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        txtFullContent.setMargin(new Insets(10, 10, 10, 10));
        
        JScrollPane scrollContent = new JScrollPane(txtFullContent);
        scrollContent.setBorder(BorderFactory.createTitledBorder("Announcement Detail"));

        // Layout düzenlemesi
        JPanel centerPanel = new JPanel(new GridLayout(2, 1, 5, 5)); // Üst tablo, alt içerik
        centerPanel.setOpaque(false);
        centerPanel.add(scrollTable);
        centerPanel.add(scrollContent);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(new Color(255, 255, 255, 230));
        wrapper.setBorder(new EmptyBorder(10, 14, 10, 14));
        wrapper.add(centerPanel, BorderLayout.CENTER);

        add(wrapper, BorderLayout.CENTER);
    }

    private void loadAnnouncements() {
        tableModel.setRowCount(0);
        fullContents.clear();

        String sql = """
                SELECT DISTINCT
                    a.title, a.content, a.created_at, a.target_role,
                    u.username AS created_by, c.code AS course_code, sec.section_code
                FROM announcement a
                JOIN user u ON a.created_by = u.user_id
                LEFT JOIN section sec ON a.section_id = sec.section_id
                LEFT JOIN course c ON sec.course_id = c.course_id
                LEFT JOIN enrollment e ON a.section_id = e.section_id
                LEFT JOIN student s ON e.student_id = s.student_id
                WHERE (a.target_role IN ('All','Student') AND a.section_id IS NULL)
                   OR (a.target_role IN ('All','Student') AND s.user_id = ?)
                ORDER BY a.created_at DESC
                """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, session.getUserId());

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String content = rs.getString("content");
                    fullContents.add(content); // Tam metni listeye sakla

                    String shortContent = (content != null && content.length() > 50) 
                                          ? content.substring(0, 50) + "..." : content;

                    String courseInfo = rs.getString("course_code") != null ? 
                            rs.getString("course_code") + " " + (rs.getString("section_code") != null ? rs.getString("section_code") : "") : "-";

                    tableModel.addRow(new Object[] {
                            rs.getTimestamp("created_at"),
                            rs.getString("title"),
                            courseInfo,
                            rs.getString("created_by"),
                            shortContent
                    });
                }
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
    }
}