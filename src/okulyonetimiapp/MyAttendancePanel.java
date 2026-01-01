package okulyonetimiapp;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;

public class MyAttendancePanel extends JPanel {

    private final UserSession session;
    private JTable table;
    private DefaultTableModel tableModel;

    public MyAttendancePanel(UserSession session) {
        this.session = session;
        initUI();
        loadAttendance();
    }

    private void initUI() {
        setLayout(new BorderLayout());
        setOpaque(false);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(new EmptyBorder(10, 14, 10, 14));
        JLabel lbl = new JLabel("My Attendance Records");
        lbl.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 18));
        top.add(lbl, BorderLayout.WEST);

        JButton btnRef = new JButton("Refresh");
        btnRef.addActionListener(e -> loadAttendance());
        top.add(btnRef, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        tableModel = new DefaultTableModel(new Object[]{"Date", "Course Code", "Course Name", "Status"}, 0);
        table = new JTable(tableModel);
        table.setRowHeight(28);

        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(new EmptyBorder(0, 14, 14, 14));
        add(sp, BorderLayout.CENTER);
    }

    private void loadAttendance() {
        tableModel.setRowCount(0);
        // KRİTİK DÜZELTME: e.status = 'active' filtresi eklendi
        String sql = """
            SELECT a.date, c.code, c.name_en, a.status
            FROM attendance a
            JOIN enrollment e ON a.enrollment_id = e.enrollment_id
            JOIN section sec ON e.section_id = sec.section_id
            JOIN course c ON sec.course_id = c.course_id
            JOIN student s ON e.student_id = s.student_id
            WHERE s.user_id = ? AND e.status = 'active'
            ORDER BY a.date DESC
            """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, session.getUserId());
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                tableModel.addRow(new Object[]{ 
                    rs.getDate("date"), 
                    rs.getString("code"), 
                    rs.getString("name_en"), 
                    rs.getString("status") 
                });
            }
        } catch (SQLException ex) { ex.printStackTrace(); }
    }
}