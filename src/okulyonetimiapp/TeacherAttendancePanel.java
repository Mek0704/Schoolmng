package okulyonetimiapp;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;
import java.time.LocalDate;

public class TeacherAttendancePanel extends JPanel {

    private final UserSession session;
    private JComboBox<SectionItem> cmbSection;
    private JTextField txtDate;
    private JTable table;
    private DefaultTableModel tableModel;

    public TeacherAttendancePanel(UserSession session) {
        this.session = session;
        initUI();
        loadSections();
    }

    private void initUI() {
        setLayout(new BorderLayout());
        setOpaque(false);

        // --- ÜST PANEL ---
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(new EmptyBorder(10, 14, 10, 14));

        JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        filterBar.setOpaque(false);

        filterBar.add(new JLabel("Section:"));
        cmbSection = new JComboBox<>();
        cmbSection.setPreferredSize(new Dimension(250, 30));
        filterBar.add(cmbSection);

        filterBar.add(new JLabel("Date:"));
        txtDate = new JTextField(LocalDate.now().toString(), 10);
        filterBar.add(txtDate);

        JButton btnLoad = new JButton("Load Students");
        btnLoad.addActionListener(e -> loadAttendance());
        filterBar.add(btnLoad);

        JButton btnSave = new JButton("Save Attendance");
        btnSave.setBackground(new Color(34, 197, 94));
        btnSave.setForeground(Color.WHITE);
        btnSave.addActionListener(e -> saveAttendance());
        filterBar.add(btnSave);

        header.add(filterBar, BorderLayout.CENTER);
        add(header, BorderLayout.NORTH);

        // --- TABLO ---
        tableModel = new DefaultTableModel(
                new Object[] { "Student No", "Name", "Status", "EnrollID" }, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) { return column == 2; }
        };

        table = new JTable(tableModel);
        table.setRowHeight(30);
        JComboBox<String> combo = new JComboBox<>(new String[]{"Present", "Absent", "Late", "Excused"});
        table.getColumnModel().getColumn(2).setCellEditor(new DefaultCellEditor(combo));
        
        // EnrollmentId gizle
        table.getColumnModel().getColumn(3).setMinWidth(0);
        table.getColumnModel().getColumn(3).setMaxWidth(0);

        JScrollPane scroll = new JScrollPane(table);
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.setBorder(new EmptyBorder(0, 14, 14, 14));
        wrapper.add(scroll, BorderLayout.CENTER);

        add(wrapper, BorderLayout.CENTER);
    }

    private void loadSections() {
        cmbSection.removeAllItems();
        String sql = "SELECT sec.section_id, CONCAT(c.code, ' - ', sec.section_code) as label " +
                     "FROM section sec JOIN course c ON sec.course_id = c.course_id " +
                     "JOIN teacher t ON sec.teacher_id = t.teacher_id WHERE t.user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, session.getUserId());
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                cmbSection.addItem(new SectionItem(rs.getInt("section_id"), rs.getString("label")));
            }
        } catch (SQLException ex) { ex.printStackTrace(); }
    }

    private void loadAttendance() {
        tableModel.setRowCount(0);
        SectionItem selected = (SectionItem) cmbSection.getSelectedItem();
        if (selected == null) return;

        // KRİTİK DÜZELTME: e.status = 'active' filtresi eklendi
        String sql = """
            SELECT e.enrollment_id, s.student_no, CONCAT(s.first_name, ' ', s.last_name) as fullname, 
                   IFNULL(a.status, 'Present') as current_status
            FROM enrollment e
            JOIN student s ON e.student_id = s.student_id
            LEFT JOIN attendance a ON a.enrollment_id = e.enrollment_id AND a.date = ?
            WHERE e.section_id = ? AND e.status = 'active'
            ORDER BY s.student_no ASC
            """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, txtDate.getText());
            ps.setInt(2, selected.id);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                tableModel.addRow(new Object[]{
                    rs.getString("student_no"),
                    rs.getString("fullname"),
                    rs.getString("current_status"),
                    rs.getInt("enrollment_id")
                });
            }
        } catch (SQLException ex) { ex.printStackTrace(); }
    }

    private void saveAttendance() {
        SectionItem selected = (SectionItem) cmbSection.getSelectedItem();
        if (selected == null || tableModel.getRowCount() == 0) return;

        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            
            String del = "DELETE FROM attendance WHERE date = ? AND enrollment_id IN (SELECT enrollment_id FROM enrollment WHERE section_id = ?)";
            PreparedStatement psDel = conn.prepareStatement(del);
            psDel.setString(1, txtDate.getText());
            psDel.setInt(2, selected.id);
            psDel.executeUpdate();

            String ins = "INSERT INTO attendance (enrollment_id, date, status) VALUES (?, ?, ?)";
            PreparedStatement psIns = conn.prepareStatement(ins);
            for (int i = 0; i < tableModel.getRowCount(); i++) {
                psIns.setInt(1, (int) tableModel.getValueAt(i, 3));
                psIns.setString(2, txtDate.getText());
                psIns.setString(3, tableModel.getValueAt(i, 2).toString());
                psIns.addBatch();
            }
            psIns.executeBatch();
            conn.commit();
            JOptionPane.showMessageDialog(this, "Attendance Saved!");
        } catch (SQLException ex) { ex.printStackTrace(); }
    }

    private static class SectionItem {
        final Integer id; final String label;
        SectionItem(Integer id, String label) { this.id = id; this.label = label; }
        @Override public String toString() { return label; }
    }
}