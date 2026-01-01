package okulyonetimiapp;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class TeacherSectionsPanel extends JPanel {

    private final UserSession session;
    private JTable table;
    private DefaultTableModel tableModel;

    public TeacherSectionsPanel(UserSession session) {
        this.session = session;
        initUI();
        loadSections();
    }

    private void initUI() {
        setLayout(new BorderLayout());
        setOpaque(false);

        // Üst bar
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(new EmptyBorder(4, 2, 10, 2));

        JLabel lblTitle = new JLabel("My Sections");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        lblTitle.setForeground(new Color(15, 23, 42));

        JLabel lblUser = new JLabel(session.getUsername() + "  •  " + session.getRole());
        lblUser.setHorizontalAlignment(SwingConstants.RIGHT);
        lblUser.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblUser.setForeground(new Color(107, 114, 128));

        top.add(lblTitle, BorderLayout.WEST);
        top.add(lblUser, BorderLayout.EAST);

        add(top, BorderLayout.NORTH);

        // Tablo modeli
        tableModel = new DefaultTableModel(
                new Object[] {
                        "Course Code", "Course Name", "Term",
                        "Section", "Status", "Capacity", "Enrolled"
                }, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        table = new JTable(tableModel);
        table.setRowHeight(24);
        table.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        table.getTableHeader().setFont(new Font("Segoe UI Semibold", Font.PLAIN, 13));
        table.getTableHeader().setBackground(new Color(248, 250, 252));
        table.getTableHeader().setForeground(new Color(30, 64, 175));
        table.setShowGrid(true);
        table.setGridColor(new Color(226, 232, 240));
        table.setFillsViewportHeight(true);
        table.setSelectionBackground(new Color(219, 234, 254));
        table.setSelectionForeground(new Color(30, 64, 175));

        DefaultTableCellRenderer center = new DefaultTableCellRenderer();
        center.setHorizontalAlignment(SwingConstants.CENTER);
        table.getColumnModel().getColumn(3).setCellRenderer(center);
        table.getColumnModel().getColumn(4).setCellRenderer(center);
        table.getColumnModel().getColumn(5).setCellRenderer(center);
        table.getColumnModel().getColumn(6).setCellRenderer(center);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(new Color(255, 255, 255, 230));
        wrapper.setBorder(new EmptyBorder(10, 14, 10, 14));
        wrapper.add(scroll, BorderLayout.CENTER);

        JPanel bg = new JPanel(new BorderLayout());
        bg.setOpaque(false);
        bg.add(wrapper, BorderLayout.CENTER);

        add(bg, BorderLayout.CENTER);
    }

    private void loadSections() {
        tableModel.setRowCount(0);

        // KRİTİK DÜZELTME: COUNT(CASE WHEN e.status = 'active' THEN e.enrollment_id END)
        String sql = """
                SELECT
                    c.code AS course_code,
                    COALESCE(c.name_en, c.name_tr) AS course_name,
                    CONCAT(t.year, ' ', t.term_name) AS term_label,
                    sec.section_code,
                    sec.status,
                    sec.capacity,
                    COUNT(CASE WHEN e.status = 'active' THEN e.enrollment_id END) AS enrolled_count
                FROM teacher te
                JOIN section sec ON sec.teacher_id = te.teacher_id
                JOIN course c ON sec.course_id = c.course_id
                JOIN term t ON sec.term_id = t.term_id
                LEFT JOIN enrollment e ON e.section_id = sec.section_id
                WHERE te.user_id = ?
                GROUP BY sec.section_id,
                         c.code, c.name_en, c.name_tr,
                         t.year, t.term_name,
                         sec.section_code, sec.status, sec.capacity
                ORDER BY t.year DESC, t.term_name DESC, c.code, sec.section_code
                """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, session.getUserId());

            try (ResultSet rs = ps.executeQuery()) {
                boolean hasRow = false;
                while (rs.next()) {
                    hasRow = true;
                    tableModel.addRow(new Object[] {
                            rs.getString("course_code"),
                            rs.getString("course_name"),
                            rs.getString("term_label"),
                            rs.getString("section_code"),
                            rs.getString("status"),
                            rs.getInt("capacity"),
                            rs.getInt("enrolled_count")
                    });
                }
                if (!hasRow) {
                    tableModel.addRow(new Object[] { "-", "No sections assigned", "-", "-", "-", null, null });
                }
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Hata: " + ex.getMessage(), "Veritabanı Hatası", JOptionPane.ERROR_MESSAGE);
        }
    }
}