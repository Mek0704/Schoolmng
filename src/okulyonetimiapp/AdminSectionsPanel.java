package okulyonetimiapp;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.sql.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.event.ListSelectionEvent;
import javax.swing.table.*;

public class AdminSectionsPanel extends JPanel {

    private DefaultTableModel tableModel;
    private JTable table;
    private JLabel lblSummary;
    private JTextField txtSearch;
    private JButton btnAdd, btnEdit, btnToggleStatus, btnDelete, btnRefresh, btnSchedule;

    private boolean schemaChecked = false;
    private String sectionRoomFkCol = null; 

    public AdminSectionsPanel() {
        initUI();
        loadSections(null);
    }

    private void detectSchemaOnce() {
        if (schemaChecked) return;
        schemaChecked = true;
        try (Connection conn = DBConnection.getConnection()) {
            sectionRoomFkCol = firstExistingColumn(conn, "section", "classroom_id", "room_id");
        } catch (SQLException ignored) {}
    }

    private String firstExistingColumn(Connection conn, String table, String... candidates) throws SQLException {
        for (String c : candidates) if (hasColumn(conn, table, c)) return c;
        return null;
    }

    private boolean hasColumn(Connection conn, String table, String column) throws SQLException {
        String sql = "SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, table);
            ps.setString(2, column);
            try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
        }
    }

    private void initUI() {
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(0, 2, 6, 2));

        JLabel lblTitle = new JLabel("Sections");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        lblTitle.setForeground(new Color(15, 23, 42));

        JLabel lblHint = new JLabel("Admin • Manage section records");
        lblHint.setHorizontalAlignment(SwingConstants.RIGHT);
        lblHint.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblHint.setForeground(new Color(107, 114, 128));

        top.add(lblTitle, BorderLayout.WEST);
        top.add(lblHint, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        String[] cols = { "section_id", "Course Code", "Course Name", "Section", "Term", "Teacher", "Room", "Schedule Slots", "Capacity", "Enrolled", "Exams", "Status" };
        tableModel = new DefaultTableModel(cols, 0);
        table = new JTable(tableModel) { @Override public boolean isCellEditable(int r, int c) { return false; } };
        styleTable(table);
        hideColumn(table, 0);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        JPanel wrapper = new DashboardFrame.RoundedPanel(18);
        wrapper.setLayout(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.setBackground(new Color(255, 255, 255, 230));
        wrapper.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);

        lblSummary = new JLabel(" ");
        lblSummary.setFont(new Font("Segoe UI", Font.PLAIN, 12));

        txtSearch = new JTextField(18);
        txtSearch.addActionListener(e -> loadSections(txtSearch.getText()));

        btnAdd = new JButton("Add");
        btnEdit = new JButton("Edit");
        btnSchedule = new JButton("Schedule");
        btnToggleStatus = new JButton("Close");
        btnDelete = new JButton("Delete");
        btnRefresh = new JButton("Refresh");

        btnAdd.addActionListener(this::onAdd);
        btnEdit.addActionListener(this::onEdit);
        btnSchedule.addActionListener(this::onSchedule);
        btnToggleStatus.addActionListener(this::onToggle);
        btnDelete.addActionListener(this::onDelete);
        btnRefresh.addActionListener(e -> { txtSearch.setText(""); loadSections(null); });

        JPanel rightHeader = new JPanel();
        rightHeader.setOpaque(false);
        rightHeader.add(txtSearch);
        rightHeader.add(btnAdd); rightHeader.add(btnEdit); rightHeader.add(btnSchedule);
        rightHeader.add(btnToggleStatus); rightHeader.add(btnDelete); rightHeader.add(btnRefresh);

        header.add(lblSummary, BorderLayout.WEST);
        header.add(rightHeader, BorderLayout.EAST);

        wrapper.add(header, BorderLayout.NORTH);
        wrapper.add(scroll, BorderLayout.CENTER);
        add(wrapper, BorderLayout.CENTER);

        table.getSelectionModel().addListSelectionListener(this::onSelectionChanged);
    }

    private void loadSections(String keyword) {
        detectSchemaOnce();
        tableModel.setRowCount(0);
        boolean hasRoomFk = (sectionRoomFkCol != null);
        String roomSelect = hasRoomFk ? "CONCAT(cl.building, ' / ', cl.code) AS room_text" : "NULL AS room_text";
        String joinRoom = hasRoomFk ? "LEFT JOIN classroom cl ON sec." + sectionRoomFkCol + " = cl.classroom_id\n" : "";
        String groupRoom = hasRoomFk ? ", cl.building, cl.code\n" : "";

        String baseSql = """
                SELECT sec.section_id, c.code AS course_code, COALESCE(c.name_en, c.name_tr) AS course_name, sec.section_code,
                       CONCAT(trm.year, ' ', trm.term_name) AS term_name, CONCAT(t.first_name, ' ', t.last_name) AS teacher_name,
                       %s, COUNT(DISTINCT ss.slot_id) AS slot_count, sec.capacity, sec.status,
                       COUNT(DISTINCT CASE WHEN e.status = 'active' THEN e.enrollment_id END) AS enrolled_count,
                       COUNT(DISTINCT ex.exam_id) AS exam_count
                FROM section sec
                JOIN course c ON sec.course_id = c.course_id
                JOIN term trm ON sec.term_id = trm.term_id
                JOIN teacher t ON sec.teacher_id = t.teacher_id
                %s
                LEFT JOIN schedule_slot ss ON ss.section_id = sec.section_id
                LEFT JOIN enrollment e ON e.section_id = sec.section_id
                LEFT JOIN exam ex ON ex.section_id = sec.section_id
                """.formatted(roomSelect, joinRoom);

        String groupBy = " GROUP BY sec.section_id, c.code, COALESCE(c.name_en, c.name_tr), sec.section_code, trm.year, trm.term_name, t.first_name, t.last_name, sec.capacity, sec.status" + groupRoom;
        String sql = (keyword != null && !keyword.isBlank()) ? baseSql + " WHERE c.code LIKE ? OR c.name_tr LIKE ? OR sec.section_code LIKE ? " + groupBy : baseSql + groupBy;

        try (Connection conn = DBConnection.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            if (keyword != null && !keyword.isBlank()) {
                String k = "%" + keyword.trim() + "%";
                ps.setString(1, k); ps.setString(2, k); ps.setString(3, k);
            }
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                tableModel.addRow(new Object[]{
                        rs.getInt("section_id"), rs.getString("course_code"), rs.getString("course_name"),
                        rs.getString("section_code"), rs.getString("term_name"), rs.getString("teacher_name"),
                        rs.getString("room_text") == null ? "-" : rs.getString("room_text"),
                        rs.getInt("slot_count"), rs.getInt("capacity"), rs.getInt("enrolled_count"),
                        rs.getInt("exam_count"), rs.getString("status")
                });
            }
        } catch (SQLException e) { showError("Yükleme hatası", e); }
    }

    private void onSelectionChanged(ListSelectionEvent e) {
        if (e.getValueIsAdjusting()) return;
        int row = table.getSelectedRow();
        boolean selected = row >= 0;
        btnEdit.setEnabled(selected);
        btnSchedule.setEnabled(selected);
        btnToggleStatus.setEnabled(selected);
        btnDelete.setEnabled(selected);
        if (selected) {
            String status = String.valueOf(table.getValueAt(row, table.getColumnModel().getColumnIndex("Status")));
            btnToggleStatus.setText("open".equalsIgnoreCase(status) ? "Close" : "Open");
        }
    }

    private void onAdd(ActionEvent e) {
        SectionDialog dlg = new SectionDialog(SwingUtilities.getWindowAncestor(this), "Add Section", null);
        dlg.setVisible(true);
        if (dlg.saved) loadSections(txtSearch.getText());
    }

    private void onEdit(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;
        int sectionId = (Integer) table.getValueAt(row, 0);
        SectionDialog dlg = new SectionDialog(SwingUtilities.getWindowAncestor(this), "Edit Section", sectionId);
        dlg.setVisible(true);
        if (dlg.saved) loadSections(txtSearch.getText());
    }

    private void onSchedule(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;
        int sectionId = (Integer) table.getValueAt(row, 0);
        ScheduleDialog dlg = new ScheduleDialog(SwingUtilities.getWindowAncestor(this), sectionId);
        dlg.setVisible(true);
        loadSections(txtSearch.getText());
    }

    private void onToggle(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;
        int sectionId = (Integer) table.getValueAt(row, 0);
        String status = String.valueOf(table.getValueAt(row, table.getColumnModel().getColumnIndex("Status")));
        boolean openNow = "open".equalsIgnoreCase(status);
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE section SET status = ? WHERE section_id = ?")) {
            ps.setString(1, openNow ? "closed" : "open");
            ps.setInt(2, sectionId);
            ps.executeUpdate();
            loadSections(txtSearch.getText());
        } catch (SQLException ex) { showError("Durum güncellenemedi.", ex); }
    }

    private void onDelete(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;
        int sectionId = (Integer) table.getValueAt(row, 0);
        int ok = JOptionPane.showConfirmDialog(this, "Bu section'ı silerseniz bağlı TÜM kayıtlar (öğrenciler, sınavlar, program) silinecektir. Devam edilsin mi?", "Tehlikeli İşlem", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (ok != JOptionPane.YES_OPTION) return;
        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM enrollment WHERE section_id=?")) { ps.setInt(1, sectionId); ps.executeUpdate(); }
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM exam WHERE section_id=?")) { ps.setInt(1, sectionId); ps.executeUpdate(); }
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM schedule_slot WHERE section_id=?")) { ps.setInt(1, sectionId); ps.executeUpdate(); }
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM section WHERE section_id=?")) { ps.setInt(1, sectionId); ps.executeUpdate(); }
                conn.commit();
                loadSections(txtSearch.getText());
            } catch (SQLException ex) { conn.rollback(); showError("Silme başarısız.", ex); }
            finally { conn.setAutoCommit(true); }
        } catch (SQLException ex) { showError("Bağlantı hatası.", ex); }
    }

    private void styleTable(JTable table) {
        table.setRowHeight(26);
        table.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        table.setSelectionBackground(new Color(219, 234, 254));
        table.setSelectionForeground(new Color(30, 64, 175));
        table.getTableHeader().setBackground(new Color(241, 245, 249));
    }

    private void hideColumn(JTable table, int viewIndex) {
        TableColumn col = table.getColumnModel().getColumn(viewIndex);
        col.setMinWidth(0); col.setMaxWidth(0); col.setPreferredWidth(0);
    }

    private void showError(String msg, Exception e) {
        JOptionPane.showMessageDialog(this, msg + "\n" + e.getMessage(), "Hata", JOptionPane.ERROR_MESSAGE);
    }

    private static class ComboItem {
        final int id; final String name;
        ComboItem(int id, String name) { this.id = id; this.name = name; }
        @Override public String toString() { return name; }
    }

    // --- SECTION DIALOG ---
    private class SectionDialog extends JDialog {
        boolean saved = false;
        Integer editSectionId;
        JComboBox<ComboItem> cbCourse = new JComboBox<>(), cbTerm = new JComboBox<>(), cbTeacher = new JComboBox<>(), cbClassroom = new JComboBox<>();
        JTextField txtSectionCode = new JTextField();
        JSpinner spCapacity = new JSpinner(new SpinnerNumberModel(30, 0, 1000, 1));
        JComboBox<String> cbStatus = new JComboBox<>(new String[]{"open", "closed"});

        SectionDialog(Window owner, String title, Integer editSectionId) {
            super(owner, title, ModalityType.APPLICATION_MODAL);
            this.editSectionId = editSectionId;
            detectSchemaOnce();
            setLayout(new BorderLayout());
            JPanel form = new JPanel(new GridBagLayout());
            GridBagConstraints gc = new GridBagConstraints();
            gc.insets = new Insets(5,5,5,5); gc.fill = GridBagConstraints.HORIZONTAL;
            int r=0;
            addRow(form, gc, r++, "Course", cbCourse);
            addRow(form, gc, r++, "Term", cbTerm);
            addRow(form, gc, r++, "Teacher", cbTeacher);
            addRow(form, gc, r++, "Classroom", cbClassroom);
            addRow(form, gc, r++, "Section Code", txtSectionCode);
            addRow(form, gc, r++, "Capacity", spCapacity);
            addRow(form, gc, r++, "Status", cbStatus);
            loadCombos();
            if (editSectionId != null) fillEdit(editSectionId);
            add(form, BorderLayout.CENTER);
            JButton btnSave = new JButton("Save");
            btnSave.addActionListener(e -> onSave());
            add(btnSave, BorderLayout.SOUTH);
            setSize(400, 400); setLocationRelativeTo(owner);
        }

        private void addRow(JPanel p, GridBagConstraints gc, int row, String label, JComponent comp) {
            gc.gridy = row; gc.gridx = 0; p.add(new JLabel(label), gc);
            gc.gridx = 1; p.add(comp, gc);
        }

        private void loadCombos() {
            try (Connection conn = DBConnection.getConnection(); Statement st = conn.createStatement()) {
                ResultSet rs = st.executeQuery("SELECT course_id, code FROM course");
                while(rs.next()) cbCourse.addItem(new ComboItem(rs.getInt(1), rs.getString(2)));
                rs = st.executeQuery("SELECT term_id, term_name FROM term");
                while(rs.next()) cbTerm.addItem(new ComboItem(rs.getInt(1), rs.getString(2)));
                rs = st.executeQuery("SELECT teacher_id, last_name FROM teacher");
                while(rs.next()) cbTeacher.addItem(new ComboItem(rs.getInt(1), rs.getString(2)));
                if (sectionRoomFkCol != null) {
                    rs = st.executeQuery("SELECT classroom_id, code FROM classroom");
                    while(rs.next()) cbClassroom.addItem(new ComboItem(rs.getInt(1), rs.getString(2)));
                }
            } catch (SQLException ignored) {}
        }

        private void fillEdit(int id) {
            try (Connection conn = DBConnection.getConnection(); PreparedStatement ps = conn.prepareStatement("SELECT * FROM section WHERE section_id=?")) {
                ps.setInt(1, id);
                ResultSet rs = ps.executeQuery();
                if (rs.next()) {
                    txtSectionCode.setText(rs.getString("section_code"));
                    spCapacity.setValue(rs.getInt("capacity"));
                    cbStatus.setSelectedItem(rs.getString("status"));
                }
            } catch (SQLException ignored) {}
        }

        private void onSave() {
            try (Connection conn = DBConnection.getConnection()) {
                String sql = (editSectionId == null) 
                    ? "INSERT INTO section (course_id, term_id, teacher_id, section_code, capacity, status) VALUES (?,?,?,?,?,?)"
                    : "UPDATE section SET course_id=?, term_id=?, teacher_id=?, section_code=?, capacity=?, status=? WHERE section_id=?";
                PreparedStatement ps = conn.prepareStatement(sql);
                ps.setInt(1, ((ComboItem)cbCourse.getSelectedItem()).id);
                ps.setInt(2, ((ComboItem)cbTerm.getSelectedItem()).id);
                ps.setInt(3, ((ComboItem)cbTeacher.getSelectedItem()).id);
                ps.setString(4, txtSectionCode.getText());
                ps.setInt(5, (Integer)spCapacity.getValue());
                ps.setString(6, cbStatus.getSelectedItem().toString());
                if (editSectionId != null) ps.setInt(7, editSectionId);
                ps.executeUpdate();
                saved = true; dispose();
            } catch (SQLException ex) { showError("Kaydedilemedi.", ex); }
        }
    }

    // --- SCHEDULE DIALOG ---
    private class ScheduleDialog extends JDialog {
        int sectionId;
        DefaultTableModel model = new DefaultTableModel(new String[]{"ID", "Day", "Start", "End"}, 0);
        ScheduleDialog(Window owner, int sectionId) {
            super(owner, "Schedule", ModalityType.APPLICATION_MODAL);
            this.sectionId = sectionId;
            setLayout(new BorderLayout());
            add(new JScrollPane(new JTable(model)), BorderLayout.CENTER);
            loadSlots();
            setSize(400, 300); setLocationRelativeTo(owner);
        }
        private void loadSlots() {
            try (Connection conn = DBConnection.getConnection(); PreparedStatement ps = conn.prepareStatement("SELECT * FROM schedule_slot WHERE section_id=?")) {
                ps.setInt(1, sectionId);
                ResultSet rs = ps.executeQuery();
                while(rs.next()) model.addRow(new Object[]{rs.getInt(1), rs.getInt(2), rs.getString(3), rs.getString(4)});
            } catch (SQLException ignored) {}
        }
    }
}