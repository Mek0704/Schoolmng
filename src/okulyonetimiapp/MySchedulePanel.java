package okulyonetimiapp;

import java.awt.*;
import java.sql.*;
import java.util.*;
import javax.swing.*;
import javax.swing.table.*;

public class MySchedulePanel extends JPanel {
    private final UserSession session;
    private DefaultTableModel tableModel;
    private static final String[] COLS = {"Time", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};

    public MySchedulePanel(UserSession session) {
        this.session = session;
        initUI();
        loadData();
    }

    private void initUI() {
        setLayout(new BorderLayout());
        setOpaque(false);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JLabel lblTitle = new JLabel("My Weekly Schedule");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        
        JButton btnRefresh = new JButton("Refresh");
        btnRefresh.addActionListener(e -> loadData());

        top.add(lblTitle, BorderLayout.WEST);
        top.add(btnRefresh, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        tableModel = new DefaultTableModel(COLS, 0);
        JTable table = new JTable(tableModel);
        table.setRowHeight(30);
        add(new JScrollPane(table), BorderLayout.CENTER);
    }

    private void loadData() {
        tableModel.setRowCount(0);
        
        // ÖNEMLİ: e.status = 'active' kontrolü eklendi
        String sql = """
            SELECT ss.day_of_week, ss.start_time, ss.end_time, c.code, sec.section_code, cl.code as room
            FROM enrollment e
            JOIN section sec ON e.section_id = sec.section_id
            JOIN course c ON sec.course_id = c.course_id
            JOIN schedule_slot ss ON ss.section_id = sec.section_id
            JOIN classroom cl ON ss.classroom_id = cl.classroom_id
            JOIN student s ON e.student_id = s.student_id
            WHERE s.user_id = ? AND e.status = 'active'
            ORDER BY ss.start_time, ss.day_of_week
            """;

        Map<String, String[]> rows = new LinkedHashMap<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, session.getUserId());
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                String time = rs.getString("start_time").substring(0, 5) + " - " + rs.getString("end_time").substring(0, 5);
                String[] row = rows.computeIfAbsent(time, k -> {
                    String[] r = new String[COLS.length];
                    r[0] = k;
                    return r;
                });
                int day = rs.getInt("day_of_week");
                row[day] = rs.getString("code") + " (" + rs.getString("room") + ")";
            }
        } catch (SQLException e) { e.printStackTrace(); }
        
        for (String[] r : rows.values()) tableModel.addRow(r);
    }
}