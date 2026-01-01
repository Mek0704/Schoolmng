package okulyonetimiapp;

import java.awt.*;
import java.sql.*;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public class MyCoursesPanel extends JPanel {
    private final UserSession session;
    private JTable table;
    private DefaultTableModel tableModel;
    private Integer studentId;

    public MyCoursesPanel(UserSession session) {
        this.session = session;
        loadStudentId();
        initUI();
        loadData();
    }

    private void loadStudentId() {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT student_id FROM student WHERE user_id = ?")) {
            ps.setInt(1, session.getUserId());
            ResultSet rs = ps.executeQuery();
            if (rs.next()) this.studentId = rs.getInt("student_id");
        } catch (SQLException e) { e.printStackTrace(); }
    }

    private void initUI() {
        setLayout(new BorderLayout());
        setOpaque(false);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(4, 2, 10, 2));

        JLabel lblTitle = new JLabel("My Active Courses");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));

        // YENİ: Refresh Butonu
        JButton btnRefresh = new JButton("Refresh");
        btnRefresh.addActionListener(e -> loadData());
        
        JPanel rightPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        rightPanel.setOpaque(false);
        rightPanel.add(new JLabel(session.getUsername()));
        rightPanel.add(btnRefresh);

        top.add(lblTitle, BorderLayout.WEST);
        top.add(rightPanel, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        tableModel = new DefaultTableModel(new String[]{"Code", "Name", "Term", "Status", "Grade"}, 0);
        table = new JTable(tableModel);
        table.setRowHeight(28);
        
        add(new JScrollPane(table), BorderLayout.CENTER);
    }

    private void loadData() {
        if (studentId == null) return;
        tableModel.setRowCount(0);
        
        // ÖNEMLİ: e.status = 'active'
        String sql = """
            SELECT c.code, COALESCE(c.name_en, c.name_tr) as name, 
                   CONCAT(t.year, ' ', t.term_name) as term, e.status, COALESCE(e.letter_grade, '-') as grade
            FROM enrollment e
            JOIN section sec ON e.section_id = sec.section_id
            JOIN course c ON sec.course_id = c.course_id
            JOIN term t ON sec.term_id = t.term_id
            WHERE e.student_id = ? AND e.status = 'active'
            ORDER BY t.year DESC
            """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                tableModel.addRow(new Object[]{rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5)});
            }
        } catch (SQLException e) { e.printStackTrace(); }
    }
}