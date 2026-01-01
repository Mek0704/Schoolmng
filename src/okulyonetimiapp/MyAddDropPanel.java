package okulyonetimiapp;

import java.awt.*;
import java.sql.*;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public class MyAddDropPanel extends JPanel {

    private static final String SECTION_OPEN = "open";
    private static final String SECTION_CLOSED = "closed";

    private static boolean isSectionOpen(String status) {
        if (status == null) return false;
        return SECTION_OPEN.equalsIgnoreCase(status) || "active".equalsIgnoreCase(status); // legacy uyumu
    }

    private final UserSession session;

    private Integer studentId;
    private Integer termId;

    private JLabel lblInfo;

    private JTable tblAvailable, tblActive;
    private DefaultTableModel mAvailable, mActive;

    private JButton btnAdd, btnDrop, btnRefresh;

    public MyAddDropPanel(UserSession session) {
        this.session = session;
        loadStudentId();
        initUI();
        refreshAll();
    }

    private void loadStudentId() {
        String sql = "SELECT student_id FROM student WHERE user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, session.getUserId());
            try (ResultSet rs = ps.executeQuery()) {
                this.studentId = rs.next() ? rs.getInt("student_id") : null;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            this.studentId = null;
        }
    }

    private void initUI() {
        setLayout(new BorderLayout());
        setOpaque(false);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(4, 2, 10, 2));

        JLabel lblTitle = new JLabel("Add / Drop");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        lblTitle.setForeground(new Color(15, 23, 42));

        JLabel lblUser = new JLabel(session.getUsername() + "  •  " + session.getRole());
        lblUser.setHorizontalAlignment(SwingConstants.RIGHT);
        lblUser.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblUser.setForeground(new Color(107, 114, 128));

        top.add(lblTitle, BorderLayout.WEST);
        top.add(lblUser, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        lblInfo = new JLabel("", SwingConstants.LEFT);
        lblInfo.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblInfo.setBorder(BorderFactory.createEmptyBorder(0, 2, 10, 2));

        mAvailable = new DefaultTableModel(
                new String[]{"SectionId", "Course Code", "Course Name", "Section", "Teacher", "Meeting", "Remaining"}, 0
        ) { public boolean isCellEditable(int r, int c) { return false; } };

        mActive = new DefaultTableModel(
                new String[]{"EnrollmentId", "Course Code", "Course Name", "Teacher", "Meeting", "Status"}, 0
        ) { public boolean isCellEditable(int r, int c) { return false; } };

        tblAvailable = makeTable(mAvailable);
        tblActive    = makeTable(mActive);

        hideColumn(tblAvailable, 0);
        hideColumn(tblActive, 0);

        btnAdd = new JButton("Add");
        btnDrop = new JButton("Drop");
        btnRefresh = new JButton("Refresh");

        btnAdd.addActionListener(e -> addSelected());
        btnDrop.addActionListener(e -> dropSelected());
        btnRefresh.addActionListener(e -> refreshAll());

        JPanel blocks = new JPanel();
        blocks.setOpaque(false);
        blocks.setLayout(new BoxLayout(blocks, BoxLayout.Y_AXIS));

        blocks.add(makeBlock("Available Sections (This Term)", new JScrollPane(tblAvailable), btnAdd));
        blocks.add(Box.createVerticalStrut(10));
        blocks.add(makeBlock("My Active Courses", new JScrollPane(tblActive), btnDrop));

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(new Color(255, 255, 255, 230));
        wrapper.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        wrapper.add(lblInfo, BorderLayout.NORTH);
        wrapper.add(blocks, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setOpaque(false);
        footer.add(btnRefresh);

        JPanel content = new JPanel(new BorderLayout());
        content.setOpaque(false);
        content.add(wrapper, BorderLayout.CENTER);
        content.add(footer, BorderLayout.SOUTH);

        add(content, BorderLayout.CENTER);
    }

    private JTable makeTable(DefaultTableModel model) {
        JTable t = new JTable(model);
        t.setRowHeight(24);
        t.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        t.getTableHeader().setFont(new Font("Segoe UI Semibold", Font.PLAIN, 13));
        t.getTableHeader().setBackground(new Color(248, 250, 252));
        t.getTableHeader().setForeground(new Color(30, 64, 175));
        t.setShowGrid(false);
        t.setIntercellSpacing(new Dimension(0, 0));
        t.setFillsViewportHeight(true);
        return t;
    }

    private void hideColumn(JTable table, int col) {
        table.getColumnModel().getColumn(col).setMinWidth(0);
        table.getColumnModel().getColumn(col).setMaxWidth(0);
        table.getColumnModel().getColumn(col).setPreferredWidth(0);
    }

    private JPanel makeBlock(String title, JComponent center, JButton actionBtn) {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);

        JLabel lbl = new JLabel(title);
        lbl.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 13));
        lbl.setBorder(BorderFactory.createEmptyBorder(6, 0, 6, 0));

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(lbl, BorderLayout.WEST);
        if (actionBtn != null) head.add(actionBtn, BorderLayout.EAST);

        center.setPreferredSize(new Dimension(10, 180));

        p.add(head, BorderLayout.NORTH);
        p.add(center, BorderLayout.CENTER);
        return p;
    }

    private void refreshAll() {
        mAvailable.setRowCount(0);
        mActive.setRowCount(0);

        this.termId = TermService.getCurrentTermId();

        if (studentId == null || termId == null) {
            lblInfo.setText("Student / Current Term bulunamadı.");
            lblInfo.setForeground(new Color(220, 38, 38));
            btnAdd.setEnabled(false);
            btnDrop.setEnabled(false);
            return;
        }

        boolean open = TermService.isAddDropOpen(termId);

        lblInfo.setText(open
                ? "Add/Drop AÇIK. Kontenjan varsa eklenir, doluysa eklenmez (pending yok)."
                : "Add/Drop KAPALI. Admin açmadan işlem yapamazsın.");
        lblInfo.setForeground(open ? new Color(22, 163, 74) : new Color(220, 38, 38));

        btnAdd.setEnabled(open);
        btnDrop.setEnabled(open);

        cleanupLegacyPending();

        loadAvailable();
        loadActive();
    }

    private void cleanupLegacyPending() {
        String sql = """
            UPDATE enrollment e
            JOIN section s ON s.section_id = e.section_id
            SET e.status = 'cancelled'
            WHERE e.student_id = ?
              AND s.term_id = ?
              AND e.status = 'pending'
        """;
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            ps.setInt(2, termId);
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private void loadAvailable() {
        String sql = """
            SELECT
              sec.section_id,
              c.code,
              COALESCE(c.name_en, c.name_tr) AS course_name,
              sec.section_code,
              CONCAT(t.first_name,' ',t.last_name) AS teacher_name,

              COALESCE((
                SELECT GROUP_CONCAT(
                  CONCAT(m.day_of_week, ' ', TIME_FORMAT(m.start_time,'%H:%i'), '-', TIME_FORMAT(m.end_time,'%H:%i'))
                  ORDER BY m.day_of_week, m.start_time SEPARATOR ', '
                )
                FROM section_meeting m
                WHERE m.section_id = sec.section_id
              ), '-') AS meeting_info,

              (sec.capacity - (
                SELECT COUNT(*)
                FROM enrollment e
                WHERE e.section_id = sec.section_id
                  AND e.status = 'active'
              )) AS remaining

            FROM section sec
            JOIN course c  ON c.course_id = sec.course_id
            JOIN teacher t ON t.teacher_id = sec.teacher_id
            WHERE sec.term_id = ?
              AND sec.status IN ('open','active')   -- FIX: open/closed ile uyum + legacy

              AND c.is_active = 1

              AND NOT EXISTS (
                SELECT 1
                FROM enrollment e
                JOIN section s2 ON s2.section_id = e.section_id
                WHERE e.student_id = ?
                  AND s2.term_id = sec.term_id
                  AND s2.course_id = sec.course_id
                  AND e.status = 'active'
                LIMIT 1
              )

            ORDER BY c.code, sec.section_code
        """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, termId);
            ps.setInt(2, studentId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    mAvailable.addRow(new Object[]{
                            rs.getInt("section_id"),
                            rs.getString("code"),
                            rs.getString("course_name"),
                            rs.getString("section_code"),
                            rs.getString("teacher_name"),
                            rs.getString("meeting_info"),
                            rs.getInt("remaining")
                    });
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this,
                    "Available list yüklenemedi:\n" + e.getMessage(),
                    "DB Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void loadActive() {
        String sql = """
            SELECT e.enrollment_id,
                   c.code,
                   COALESCE(c.name_en, c.name_tr) AS course_name,
                   CONCAT(t.first_name,' ',t.last_name) AS teacher_name,

                   COALESCE((
                     SELECT GROUP_CONCAT(
                       CONCAT(m.day_of_week, ' ', TIME_FORMAT(m.start_time,'%H:%i'), '-', TIME_FORMAT(m.end_time,'%H:%i'))
                       ORDER BY m.day_of_week, m.start_time SEPARATOR ', '
                     )
                     FROM section_meeting m
                     WHERE m.section_id = sec.section_id
                   ), '-') AS meeting_info,

                   e.status
            FROM enrollment e
            JOIN section sec ON sec.section_id = e.section_id
            JOIN course c    ON c.course_id = sec.course_id
            JOIN teacher t   ON t.teacher_id = sec.teacher_id
            WHERE e.student_id = ?
              AND sec.term_id = ?
              AND e.status = 'active'
            ORDER BY c.code, sec.section_code
        """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, studentId);
            ps.setInt(2, termId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    mActive.addRow(new Object[]{
                            rs.getInt("enrollment_id"),
                            rs.getString("code"),
                            rs.getString("course_name"),
                            rs.getString("teacher_name"),
                            rs.getString("meeting_info"),
                            rs.getString("status")
                    });
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // -------------------- Actions --------------------

    private void addSelected() {
        if (studentId == null || termId == null) return;

        if (!TermService.isAddDropOpen(termId)) {
            JOptionPane.showMessageDialog(this, "Add/Drop kapalı.", "Bilgi", JOptionPane.INFORMATION_MESSAGE);
            refreshAll();
            return;
        }

        int row = tblAvailable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Bir section seç.", "Uyarı", JOptionPane.WARNING_MESSAGE);
            return;
        }

        int sectionId = (int) mAvailable.getValueAt(row, 0);

        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                SectionInfo si = getSectionInfoForUpdate(conn, sectionId);
                if (si == null) throw new SQLException("Section bulunamadı.");
                if (si.termId != termId) throw new SQLException("Section bu döneme ait değil.");

                if (!isSectionOpen(si.status)) {
                    throw new SQLException("Section open değil.");
                }

                if (hasActiveCourseAlready(conn, studentId, termId, si.courseId)) {
                    throw new SQLException("Bu ders için zaten ACTIVE kaydın var.");
                }

                int activeCount = countActiveEnrollments(conn, sectionId);
                if (activeCount >= si.capacity) {
                    throw new SQLException("Kontenjan dolu. Bu section'a eklenemez.");
                }

                String upsert = """
                    INSERT INTO enrollment(student_id, section_id, status, registration_date)
                    VALUES (?, ?, 'active', NOW())
                    ON DUPLICATE KEY UPDATE
                      status = 'active',
                      registration_date = NOW()
                """;

                try (PreparedStatement ps = conn.prepareStatement(upsert)) {
                    ps.setInt(1, studentId);
                    ps.setInt(2, sectionId);
                    ps.executeUpdate();
                }

                conn.commit();
                JOptionPane.showMessageDialog(this, "Ders eklendi (active).", "OK", JOptionPane.INFORMATION_MESSAGE);
                refreshAll();

            } catch (Exception ex) {
                conn.rollback();
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Hata", JOptionPane.ERROR_MESSAGE);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Hata", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void dropSelected() {
        if (studentId == null || termId == null) return;

        if (!TermService.isAddDropOpen(termId)) {
            JOptionPane.showMessageDialog(this, "Add/Drop kapalı.", "Bilgi", JOptionPane.INFORMATION_MESSAGE);
            refreshAll();
            return;
        }

        int row = tblActive.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Bırakmak için aktif bir ders seç.", "Uyarı", JOptionPane.WARNING_MESSAGE);
            return;
        }

        int enrollmentId = (int) mActive.getValueAt(row, 0);

        String sql = "UPDATE enrollment SET status='dropped' WHERE enrollment_id=? AND student_id=? AND status='active'";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, enrollmentId);
            ps.setInt(2, studentId);

            int affected = ps.executeUpdate();
            if (affected == 0) {
                JOptionPane.showMessageDialog(this, "Drop yapılamadı.", "Bilgi", JOptionPane.INFORMATION_MESSAGE);
            } else {
                JOptionPane.showMessageDialog(this, "Ders bırakıldı (dropped).", "OK", JOptionPane.INFORMATION_MESSAGE);
            }

            refreshAll();

        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Hata", JOptionPane.ERROR_MESSAGE);
        }
    }

    // -------------------- Helpers (DB) --------------------

    private static class SectionInfo {
        int termId;
        int courseId;
        int capacity;
        String status;

        SectionInfo(int termId, int courseId, int capacity, String status) {
            this.termId = termId;
            this.courseId = courseId;
            this.capacity = capacity;
            this.status = status;
        }
    }

    private SectionInfo getSectionInfoForUpdate(Connection conn, int sectionId) throws SQLException {
        String sql = "SELECT term_id, course_id, capacity, status FROM section WHERE section_id=? FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, sectionId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return new SectionInfo(
                        rs.getInt("term_id"),
                        rs.getInt("course_id"),
                        rs.getInt("capacity"),
                        rs.getString("status")
                );
            }
        }
    }

    private boolean hasActiveCourseAlready(Connection conn, int studentId, int termId, int courseId) throws SQLException {
        String sql = """
            SELECT 1
            FROM enrollment e
            JOIN section s2 ON s2.section_id = e.section_id
            WHERE e.student_id = ?
              AND s2.term_id = ?
              AND s2.course_id = ?
              AND e.status = 'active'
            LIMIT 1
        """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            ps.setInt(2, termId);
            ps.setInt(3, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private int countActiveEnrollments(Connection conn, int sectionId) throws SQLException {
        String sql = "SELECT COUNT(*) AS cnt FROM enrollment WHERE section_id=? AND status='active'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, sectionId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt("cnt");
            }
        }
    }
}