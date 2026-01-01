package okulyonetimiapp;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

public class DashboardFrame extends javax.swing.JFrame {

    private ModernSidebar panelLeft;
    private JPanel panelTop;
    private JPanel panelCenter;
    private JLabel lblWelcome;
    private JLabel lblAppTitle;

    private final UserSession session;
    private Integer studentId;   // sadece Student rolü için

    // ✅ Student Add/Drop menüsü
    private JPanel addDropContainer;
    private OvalSideButton btnAddDrop;

    // Kartların metinleri (role göre değişecek)
    private String card1Title, card1Value, card1Note;
    private String card2Title, card2Value, card2Note;
    private String card3Title, card3Value, card3Note;

    // Tablo başlığı
    private String tableTitle;

    // Tablo modeli
    private DefaultTableModel tableModel;

    // ✅ Hangi sayfadayız? (auto-refresh için)
    private String currentPage = "";

    // ✅ Dashboard açıkken otomatik refresh
    private javax.swing.Timer dashboardAutoRefreshTimer;

    public DashboardFrame(UserSession session) {
        this.session = session;

        // Rol bazlı verileri önce hazırla
        reloadRoleData();

        initComponents();
        setLocationRelativeTo(null);

        // ✅ Role göstermiyoruz (sadece username)
        lblWelcome.setText(session.getUsername());

        // İlk açılışta Dashboard sayfasını göster
        showDashboardPage();

        // ✅ Dashboard açıkken periyodik refresh (Teacher & Student dahil)
        startDashboardAutoRefresh();
    }

    // ===================== AUTO REFRESH =====================
    private void startDashboardAutoRefresh() {
        if (dashboardAutoRefreshTimer != null) return;

        dashboardAutoRefreshTimer = new javax.swing.Timer(3000, e -> {
            // Sadece Dashboard ekranındayken yenile
            if (!"Dashboard".equalsIgnoreCase(currentPage)) return;

            // DB’den güncel verileri çek
            reloadRoleData();

            // Dashboard UI’yı yeniden çiz
            renderDashboard();
        });
        dashboardAutoRefreshTimer.setRepeats(true);
        dashboardAutoRefreshTimer.start();
    }

    @Override
    public void dispose() {
        if (dashboardAutoRefreshTimer != null) {
            dashboardAutoRefreshTimer.stop();
            dashboardAutoRefreshTimer = null;
        }
        super.dispose();
    }

    // ===================== PANEL SET HELPER =====================
    private void setContent(JPanel panel, String title) {
        currentPage = title;

        panelCenter.removeAll();
        panelCenter.setLayout(new BorderLayout());
        panelCenter.add(panel, BorderLayout.CENTER);

        lblAppTitle.setText(title);

        panelCenter.revalidate();
        panelCenter.repaint();

        updateAddDropMenuState();
    }

    /**
     * ✅ Rol verilerini DB’den çek.
     * Dashboard her render olduğunda güncel olsun.
     */
    private void reloadRoleData() {
        if (session == null) return;

        String r = session.getRole();
        if ("Student".equalsIgnoreCase(r)) {
            loadStudentData();
        } else if ("Admin".equalsIgnoreCase(r)) {
            loadAdminData();
        } else if ("Teacher".equalsIgnoreCase(r)) {
            loadTeacherData();
        } else {
            loadAdminData();
        }
    }

    // ===================== VERİ YÜKLEME - ADMIN =====================
    private void loadAdminData() {
        card1Title = "Total Students";
        card1Note  = "All registered students";
        card2Title = "Active Courses";
        card2Note  = "Courses marked as active";
        card3Title = "Total Teachers";
        card3Note  = "Registered instructors";

        tableTitle = "Last Registered Students";

        card1Value = "0";
        card2Value = "0";
        card3Value = "0";

        String[] cols = {"Student No", "Name", "Department", "Class", "Status"};
        DefaultTableModel model = new DefaultTableModel(cols, 0);

        try (Connection conn = DBConnection.getConnection();
             Statement st = conn.createStatement()) {

            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM student")) {
                if (rs.next()) card1Value = String.valueOf(rs.getInt(1));
            }

            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM course WHERE is_active = 1")) {
                if (rs.next()) card2Value = String.valueOf(rs.getInt(1));
            }

            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM teacher")) {
                if (rs.next()) card3Value = String.valueOf(rs.getInt(1));
            }

            String sqlStudents = """
                    SELECT s.student_no,
                           CONCAT(s.first_name, ' ', s.last_name) AS full_name,
                           d.name AS department,
                           s.class_level,
                           s.status
                    FROM student s
                    LEFT JOIN department d ON s.department_id = d.department_id
                    ORDER BY s.student_id DESC
                    LIMIT 10
                    """;

            try (ResultSet rs = st.executeQuery(sqlStudents)) {
                while (rs.next()) {
                    model.addRow(new Object[] {
                            rs.getString("student_no"),
                            rs.getString("full_name"),
                            rs.getString("department"),
                            rs.getInt("class_level"),
                            rs.getString("status")
                    });
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        this.tableModel = model;
    }

    // ===================== VERİ YÜKLEME - TEACHER =====================
    private void loadTeacherData() {
        card1Title = "My Sections";
        card1Note  = "Sections assigned to you";

        card2Title = "My Courses";
        card2Note  = "Distinct courses you teach";

        card3Title = "My Announcements";
        card3Note  = "Announcements you posted";

        tableTitle = "My Sections";

        card1Value = "0";
        card2Value = "0";
        card3Value = "0";

        String[] cols = {"Course", "Section", "Term", "Enrolled"};
        DefaultTableModel model = new DefaultTableModel(cols, 0);

        String sqlCountSections = """
                SELECT COUNT(*) AS cnt
                FROM teacher te
                JOIN section sec ON sec.teacher_id = te.teacher_id
                WHERE te.user_id = ?
                """;

        String sqlCountCourses = """
                SELECT COUNT(DISTINCT sec.course_id) AS cnt
                FROM teacher te
                JOIN section sec ON sec.teacher_id = te.teacher_id
                WHERE te.user_id = ?
                """;

        String sqlCountAnnouncements = """
                SELECT COUNT(*) AS cnt
                FROM announcement
                WHERE created_by = ?
                """;

        // ✅ Enrolled sayısı enrollment tablosundan canlı gelir
        String sqlSectionsTable = """
                SELECT
                    c.code AS course_code,
                    sec.section_code,
                    CONCAT(t.year, ' ', t.term_name) AS term_name,
                    (SELECT COUNT(*)
                     FROM enrollment e
                     WHERE e.section_id = sec.section_id
                       AND e.status = 'active') AS enrolled
                FROM teacher te
                JOIN section sec ON sec.teacher_id = te.teacher_id
                JOIN course c ON sec.course_id = c.course_id
                JOIN term t ON sec.term_id = t.term_id
                WHERE te.user_id = ?
                ORDER BY t.year DESC, t.term_name DESC, c.code, sec.section_code
                LIMIT 10
                """;

        try (Connection conn = DBConnection.getConnection()) {

            try (PreparedStatement ps = conn.prepareStatement(sqlCountSections)) {
                ps.setInt(1, session.getUserId());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) card1Value = String.valueOf(rs.getInt("cnt"));
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(sqlCountCourses)) {
                ps.setInt(1, session.getUserId());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) card2Value = String.valueOf(rs.getInt("cnt"));
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(sqlCountAnnouncements)) {
                ps.setInt(1, session.getUserId());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) card3Value = String.valueOf(rs.getInt("cnt"));
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(sqlSectionsTable)) {
                ps.setInt(1, session.getUserId());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        model.addRow(new Object[] {
                                rs.getString("course_code"),
                                rs.getString("section_code"),
                                rs.getString("term_name"),
                                rs.getInt("enrolled")
                        });
                    }
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        this.tableModel = model;
    }

    // ===================== VERİ YÜKLEME - STUDENT =====================
    private void loadStudentData() {
        card1Title = "My Active Courses";
        card1Note  = "Current term enrollments";
        card2Title = "Completed Courses";
        card2Note  = "Successfully completed";
        card3Title = "Overall GPA";
        card3Note  = "From all completed courses";

        tableTitle = "My Current Courses";

        card1Value = "0";
        card2Value = "0";
        card3Value = "-";

        String[] cols = {"Course Code", "Course Name", "Term", "Status", "Letter"};
        DefaultTableModel model = new DefaultTableModel(cols, 0);

        // 1) session.userId -> student_id
        this.studentId = null;
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT student_id FROM student WHERE user_id = ?")) {

            ps.setInt(1, session.getUserId());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) this.studentId = rs.getInt("student_id");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        if (this.studentId == null) {
            this.tableModel = model;
            return;
        }

        // ✅ Student dashboard: current term
        Integer termId = TermService.getCurrentTermId();
        if (termId == null) {
            // Term yoksa: sadece completed + gpa hesaplanabilir, current term tabloları boş kalır
            card1Value = "0";
            tableTitle = "My Current Courses (No Current Term)";
        }

        // ✅ Active (CURRENT TERM) -> Add/Drop ile tutarlı
        String sqlActiveCurrentTerm = """
                SELECT COUNT(*) AS cnt
                FROM enrollment e
                JOIN section sec ON sec.section_id = e.section_id
                WHERE e.student_id = ?
                  AND sec.term_id = ?
                  AND e.status = 'active'
                """;

        // Completed (ALL TERMS)
        String sqlCompletedAll = """
                SELECT COUNT(*) AS cnt
                FROM enrollment
                WHERE student_id = ? AND status = 'completed'
                """;

        // ✅ GPA (ALL TERMS) - completed + letter_grade dolu
        String sqlGpaAll = """
                SELECT
                  ROUND(
                    SUM(
                      (CASE e.letter_grade
                        WHEN 'AA' THEN 4.0
                        WHEN 'BA' THEN 3.5
                        WHEN 'BB' THEN 3.0
                        WHEN 'CB' THEN 2.5
                        WHEN 'CC' THEN 2.0
                        WHEN 'DC' THEN 1.5
                        WHEN 'DD' THEN 1.0
                        WHEN 'FD' THEN 0.5
                        WHEN 'FF' THEN 0.0
                        ELSE NULL
                      END) * c.credit
                    ) / NULLIF(SUM(c.credit), 0)
                  , 2) AS gpa
                FROM enrollment e
                JOIN section sec ON e.section_id = sec.section_id
                JOIN course  c   ON sec.course_id = c.course_id
                WHERE e.student_id = ?
                  AND e.status = 'completed'
                  AND e.letter_grade IS NOT NULL
                """;

        // ✅ Current term courses table (ACTIVE)
        String sqlCurrentTermCourses = """
                SELECT c.code,
                       COALESCE(c.name_en, c.name_tr) AS course_name,
                       CONCAT(t.year, ' ', t.term_name) AS term_name,
                       e.status,
                       COALESCE(e.letter_grade, '-') AS letter_grade
                FROM enrollment e
                JOIN section sec ON e.section_id = sec.section_id
                JOIN course  c   ON sec.course_id = c.course_id
                JOIN term    t   ON sec.term_id = t.term_id
                WHERE e.student_id = ?
                  AND sec.term_id = ?
                  AND e.status = 'active'
                ORDER BY c.code, sec.section_code
                LIMIT 15
                """;

        try (Connection conn = DBConnection.getConnection()) {

            // Active current term
            if (termId != null) {
                try (PreparedStatement ps = conn.prepareStatement(sqlActiveCurrentTerm)) {
                    ps.setInt(1, this.studentId);
                    ps.setInt(2, termId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) card1Value = String.valueOf(rs.getInt("cnt"));
                    }
                }
            }

            // Completed all
            try (PreparedStatement ps = conn.prepareStatement(sqlCompletedAll)) {
                ps.setInt(1, this.studentId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) card2Value = String.valueOf(rs.getInt("cnt"));
                }
            }

            // GPA all
            try (PreparedStatement ps = conn.prepareStatement(sqlGpaAll)) {
                ps.setInt(1, this.studentId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        double gpa = rs.getDouble("gpa");
                        if (!rs.wasNull()) card3Value = String.format("%.2f", gpa);
                    }
                }
            }

            // Current term courses table
            if (termId != null) {
                try (PreparedStatement ps = conn.prepareStatement(sqlCurrentTermCourses)) {
                    ps.setInt(1, this.studentId);
                    ps.setInt(2, termId);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            model.addRow(new Object[] {
                                    rs.getString("code"),
                                    rs.getString("course_name"),
                                    rs.getString("term_name"),
                                    rs.getString("status"),
                                    rs.getString("letter_grade")
                            });
                        }
                    }
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        this.tableModel = model;
    }

    // ===================== UI KURULUMU =====================
    private void initComponents() {
        setDefaultCloseOperation(javax.swing.WindowConstants.EXIT_ON_CLOSE);
        setTitle("School Management System");
        setMinimumSize(new Dimension(1150, 680));
        getContentPane().setLayout(new BorderLayout());

        // SOL SİDEBAR
        panelLeft = new ModernSidebar();
        panelLeft.setPreferredSize(new Dimension(240, 0));
        panelLeft.setLayout(new javax.swing.BoxLayout(panelLeft, javax.swing.BoxLayout.Y_AXIS));
        panelLeft.setBorder(BorderFactory.createEmptyBorder(20, 18, 20, 18));

        JLabel lblLogo = new JLabel("SM");
        lblLogo.setFont(new Font("Segoe UI", Font.BOLD, 30));
        lblLogo.setForeground(new Color(244, 244, 245));
        lblLogo.setHorizontalAlignment(SwingConstants.CENTER);
        lblLogo.setAlignmentX(CENTER_ALIGNMENT);

        JLabel lblAppName = new JLabel("School Manager");
        lblAppName.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 14));
        lblAppName.setForeground(new Color(161, 172, 187));
        lblAppName.setHorizontalAlignment(SwingConstants.CENTER);
        lblAppName.setAlignmentX(CENTER_ALIGNMENT);

        panelLeft.add(lblLogo);
        panelLeft.add(lblAppName);
        panelLeft.add(Box.createVerticalStrut(26));

        JLabel lblMenuTitle = new JLabel("Navigation");
        lblMenuTitle.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblMenuTitle.setForeground(new Color(148, 163, 184));
        lblMenuTitle.setAlignmentX(CENTER_ALIGNMENT);
        lblMenuTitle.setBorder(BorderFactory.createEmptyBorder(0, 4, 8, 0));
        panelLeft.add(lblMenuTitle);

        String role = session.getRole();

        if ("Student".equalsIgnoreCase(role)) {
            addMenuButton("Dashboard", this::showDashboardPage);
            addMenuButton("My Courses", this::showMyCoursesPage);
            addMenuButton("My Schedule", this::showMySchedulePage);

            // ✅ Student Exams (EKLENDİ)
            addMenuButton("My Exams", this::showMyExamsPage);

            // ✅ Add/Drop menüsü (kapalıysa gizle)
            addAddDropMenuItem();

            addMenuButton("My Grades", this::showMyGradesPage);
            addMenuButton("Attendance", this::showMyAttendancePage);
            addMenuButton("Announcements", this::showMyAnnouncementsPage);
            addMenuButton("Messages", this::showMyMessagesPage);
            addMenuButton("Profile", this::showMyProfilePage);

        } else if ("Admin".equalsIgnoreCase(role)) {
            addMenuButton("Dashboard", this::showDashboardPage);

            addMenuButton("Add/Drop Control", this::showAdminAddDropControlPage);

            addMenuButton("Users", this::showAdminUsersPage);
            addMenuButton("Students", this::showAdminStudentsPage);
            addMenuButton("Teachers", this::showAdminTeachersPage);
            addMenuButton("Departments", this::showAdminDepartmentsPage);
            addMenuButton("Programs", this::showAdminProgramsPage);
            addMenuButton("Courses", this::showAdminCoursesPage);
            addMenuButton("Sections", this::showAdminSectionsPage);
            addMenuButton("Enrollments", this::showAdminEnrollmentsPage);
            addMenuButton("Attendance", this::showAdminAttendancePage);

            addMenuButton("Exams", this::showAdminExamsPage);

            addMenuButton("Announcements", this::showAdminAnnouncementsPage);
            addMenuButton("Messages", this::showAdminMessagesPage);

            addMenuButton("SQL Query", this::showAdminSqlQueryPage);

        } else if ("Teacher".equalsIgnoreCase(role)) {
            addMenuButton("Dashboard", this::showDashboardPage);
            addMenuButton("My Sections", this::showTeacherSectionsPage);
            addMenuButton("Grade Entry", this::showTeacherGradeEntryPage);
            addMenuButton("Attendance", this::showTeacherAttendancePage);
            addMenuButton("Announcements", this::showTeacherAnnouncementsPage);
            addMenuButton("Messages", this::showTeacherMessagesPage);

            // ✅ Teacher Profile
            addMenuButton("Profile", this::showTeacherProfilePage);

        } else {
            addMenuButton("Dashboard", this::showDashboardPage);
        }

        panelLeft.add(Box.createVerticalGlue());

        JLabel lblMyData = new JLabel("Session");
        lblMyData.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblMyData.setForeground(new Color(148, 163, 184));
        lblMyData.setAlignmentX(CENTER_ALIGNMENT);
        lblMyData.setBorder(BorderFactory.createEmptyBorder(10, 4, 6, 0));
        panelLeft.add(lblMyData);
        panelLeft.add(Box.createVerticalStrut(4));

        OvalSideButton btnLogout = new OvalSideButton("Logout");
        btnLogout.setBaseColor(new Color(239, 68, 68));
        btnLogout.setHoverColor(new Color(248, 113, 113));
        btnLogout.addActionListener(e -> {
            dispose();
            new StartFrame().setVisible(true);
        });
        panelLeft.add(btnLogout);

        getContentPane().add(panelLeft, BorderLayout.WEST);

        // ORTA ARKA PLAN
        JPanel background = new GradientBackgroundPanel();
        background.setLayout(new BorderLayout());
        getContentPane().add(background, BorderLayout.CENTER);

        // ÜST BAR
        panelTop = new JPanel();
        panelTop.setOpaque(false);
        panelTop.setLayout(new BorderLayout());
        panelTop.setBorder(BorderFactory.createEmptyBorder(14, 18, 10, 22));

        lblAppTitle = new JLabel("Dashboard");
        lblAppTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 20));
        lblAppTitle.setForeground(new Color(15, 23, 42));
        panelTop.add(lblAppTitle, BorderLayout.WEST);

        JPanel userChip = new RoundedPanel(24);
        userChip.setBackground(new Color(255, 255, 255, 200));
        userChip.setLayout(new BorderLayout());
        userChip.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));

        lblWelcome = new JLabel("username");
        lblWelcome.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        lblWelcome.setForeground(new Color(55, 65, 81));
        lblWelcome.setHorizontalAlignment(SwingConstants.CENTER);
        userChip.add(lblWelcome, BorderLayout.CENTER);

        panelTop.add(userChip, BorderLayout.EAST);
        background.add(panelTop, BorderLayout.NORTH);

        // ORTA CONTENT PANELİ
        panelCenter = new JPanel();
        panelCenter.setOpaque(false);
        panelCenter.setLayout(new BorderLayout(0, 14));
        panelCenter.setBorder(BorderFactory.createEmptyBorder(4, 18, 18, 22));
        background.add(panelCenter, BorderLayout.CENTER);

        pack();

        updateAddDropMenuState();
    }

    // ===================== DASHBOARD RENDER =====================
    private void renderDashboard() {
        panelCenter.removeAll();

        JPanel cardsPanel = new JPanel();
        cardsPanel.setOpaque(false);
        cardsPanel.setLayout(new java.awt.GridLayout(1, 3, 14, 0));

        cardsPanel.add(new StatCard(
                card1Title, card1Value, card1Note,
                new Color(79, 70, 229),
                new Color(129, 140, 248)));

        cardsPanel.add(new StatCard(
                card2Title, card2Value, card2Note,
                new Color(59, 130, 246),
                new Color(56, 189, 248)));

        cardsPanel.add(new StatCard(
                card3Title, card3Value, card3Note,
                new Color(16, 185, 129),
                new Color(132, 204, 22)));

        JPanel tableWrapper = new RoundedPanel(18);
        tableWrapper.setLayout(new BorderLayout());
        tableWrapper.setOpaque(false);
        tableWrapper.setBackground(new Color(255, 255, 255, 230));
        tableWrapper.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        JLabel lblTableTitle = new JLabel(tableTitle);
        lblTableTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 15));
        lblTableTitle.setForeground(new Color(15, 23, 42));
        lblTableTitle.setBorder(BorderFactory.createEmptyBorder(0, 2, 10, 0));
        tableWrapper.add(lblTableTitle, BorderLayout.NORTH);

        if (tableModel == null) tableModel = new DefaultTableModel();

        JTable table = new JTable(tableModel) {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        };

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

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        tableWrapper.add(scroll, BorderLayout.CENTER);

        panelCenter.setLayout(new BorderLayout(0, 14));
        panelCenter.add(cardsPanel, BorderLayout.NORTH);
        panelCenter.add(tableWrapper, BorderLayout.CENTER);

        lblAppTitle.setText("Dashboard");
        panelCenter.revalidate();
        panelCenter.repaint();
    }

    // ===================== SAYFA GEÇİŞLERİ =====================
    private void showDashboardPage() {
        currentPage = "Dashboard";

        // ✅ Dashboard açılmadan önce DB’den güncel verileri çek
        reloadRoleData();

        // ✅ UI’yı çiz
        renderDashboard();

        updateAddDropMenuState();
    }

    // ------ STUDENT SAYFALARI ------
    private void showMyCoursesPage() {
        setContent(new MyCoursesPanel(session), "My Courses");
    }

    private void showMySchedulePage() {
        setContent(new MySchedulePanel(session), "My Schedule");
    }

    // ✅ STUDENT EXAMS (EKLENDİ)
    private void showMyExamsPage() {
        setContent(new MyExamsPanel(session), "My Exams");
    }

    private void showMyGradesPage() {
        setContent(new MyGradesPanel(session), "My Grades");
    }

    private void showMyAttendancePage() {
        setContent(new MyAttendancePanel(session), "Attendance");
    }

    private void showMyAnnouncementsPage() {
        setContent(new MyAnnouncementsPanel(session), "Announcements");
    }

    private void showMyMessagesPage() {
        setContent(new MyMessagesPanel(session), "Messages");
    }

    private void showMyProfilePage() {
        setContent(new MyProfilePanel(session), "Profile");
    }

    // ✅ Student Add/Drop sayfası
    private void showAddDropPage() {
        updateAddDropMenuState();

        Integer termId = TermService.getCurrentTermId();
        boolean isOpen = (termId != null) && TermService.isAddDropOpen(termId);

        if (!isOpen) {
            JOptionPane.showMessageDialog(
                    this,
                    "Add/Drop kapalı. Admin kayıt dönemini açmadan işlem yapamazsın.",
                    "Bilgi",
                    JOptionPane.INFORMATION_MESSAGE
            );
            return;
        }

        setContent(new MyAddDropPanel(session), "Add / Drop");
        updateAddDropMenuState();
    }

    // ------ TEACHER SAYFALARI ------
    private void showTeacherSectionsPage() {
        setContent(new TeacherSectionsPanel(session), "My Sections");
    }

    private void showTeacherGradeEntryPage() {
        setContent(new TeacherGradeEntryPanel(session), "Grade Entry");
    }

    private void showTeacherAttendancePage() {
        setContent(new TeacherAttendancePanel(session), "Attendance");
    }

    private void showTeacherAnnouncementsPage() {
        setContent(new TeacherAnnouncementsPanel(session), "Announcements");
    }

    private void showTeacherMessagesPage() {
        setContent(new TeacherMessagesPanel(session), "Messages");
    }

    // ✅ Teacher Profile
    private void showTeacherProfilePage() {
        setContent(new TeacherProfilePanel(session), "Profile");
    }

    // ------ ADMIN SAYFALARI ------
    private void showAdminAddDropControlPage() {
        setContent(new AdminAddDropControlPanel(), "Add/Drop Control");
    }

    private void showAdminUsersPage() {
        setContent(new AdminUsersPanel(), "Users");
    }

    private void showAdminSqlQueryPage() {
        setContent(new AdminSqlQueryPanel(), "SQL Query");
    }

    private void showAdminStudentsPage() {
        setContent(new AdminStudentsPanel(), "Students");
    }

    private void showAdminTeachersPage() {
        setContent(new AdminTeachersPanel(), "Teachers");
    }

    private void showAdminDepartmentsPage() {
        setContent(new AdminDepartmentsPanel(), "Departments");
    }

    private void showAdminProgramsPage() {
        setContent(new AdminProgramsPanel(), "Programs");
    }

    private void showAdminCoursesPage() {
        setContent(new AdminCoursesPanel(), "Courses");
    }

    private void showAdminSectionsPage() {
        setContent(new AdminSectionsPanel(), "Sections");
    }

    private void showAdminEnrollmentsPage() {
        setContent(new AdminEnrollmentsPanel(), "Enrollments");
    }

    private void showAdminAttendancePage() {
        setContent(new AdminAttendancePanel(), "Attendance");
    }

    private void showAdminExamsPage() {
        setContent(new AdminExamsPanel(), "Exams");
    }

    private void showAdminAnnouncementsPage() {
        setContent(new AdminAnnouncementsPanel(), "Announcements");
    }

    private void showAdminMessagesPage() {
        setContent(new AdminMessagesPanel(), "Messages");
    }

    // ===================== YARDIMCI METOTLAR =====================
    private void addMenuButton(String text, Runnable onClick) {
        OvalSideButton item = new OvalSideButton(text);
        item.addActionListener(e -> {
            onClick.run();
            updateAddDropMenuState();
        });
        panelLeft.add(item);
        panelLeft.add(Box.createVerticalStrut(6));
    }

    /**
     * ✅ Add/Drop menüsü
     * Kapalıysa tamamen gizle
     */
    private void addAddDropMenuItem() {
        addDropContainer = new JPanel();
        addDropContainer.setOpaque(false);
        addDropContainer.setLayout(new javax.swing.BoxLayout(addDropContainer, javax.swing.BoxLayout.Y_AXIS));

        btnAddDrop = new OvalSideButton("Add/Drop");
        btnAddDrop.addActionListener(e -> showAddDropPage());

        addDropContainer.add(btnAddDrop);
        addDropContainer.add(Box.createVerticalStrut(6));

        panelLeft.add(addDropContainer);

        updateAddDropMenuState();
    }

    // ✅ Add/Drop görünürlük/enabled durumu
    private void updateAddDropMenuState() {
        if (session == null) return;
        if (!"Student".equalsIgnoreCase(session.getRole())) return;
        if (btnAddDrop == null || addDropContainer == null) return;

        Integer termId = TermService.getCurrentTermId();
        boolean open = (termId != null) && TermService.isAddDropOpen(termId);

        // Kapalıysa tamamen gizle
        addDropContainer.setVisible(open);

        // Tooltip
        btnAddDrop.setToolTipText(open
                ? "Add/Drop açık (kontenjan varsa eklenir, doluysa eklenmez)"
                : "Add/Drop kapalı (Admin açmalı)");

        addDropContainer.revalidate();
        addDropContainer.repaint();
    }

    // ===================== CUSTOM COMPONENTS =====================

    private static class GradientBackgroundPanel extends JPanel {
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            GradientPaint gp = new GradientPaint(
                    0, 0, new Color(238, 242, 255),
                    0, getHeight(), new Color(249, 250, 251));
            g2.setPaint(gp);
            g2.fillRect(0, 0, getWidth(), getHeight());
        }
    }

    private static class ModernSidebar extends JPanel {
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            GradientPaint gp = new GradientPaint(
                    0, 0, new Color(15, 23, 42),
                    0, getHeight(), new Color(30, 64, 175));
            g2.setPaint(gp);
            g2.fillRect(0, 0, getWidth(), getHeight());
        }
    }

    public static class RoundedPanel extends JPanel {
        private final int radius;

        public RoundedPanel(int radius) {
            this.radius = radius;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();

            g2.setColor(new Color(15, 23, 42, 25));
            g2.fillRoundRect(3, 4, w - 6, h - 6, radius + 6, radius + 6);

            g2.setColor(getBackground());
            g2.fillRoundRect(0, 0, w - 6, h - 6, radius, radius);

            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static class OvalSideButton extends JButton {

        private Color baseColor = new Color(148, 163, 184, 40);
        private Color hoverColor = new Color(129, 140, 248);
        private boolean hovered = false;

        public OvalSideButton(String text) {
            super(text);
            setForeground(new Color(226, 232, 240));
            setFont(new Font("Segoe UI", Font.PLAIN, 13));
            setHorizontalAlignment(CENTER);
            setBorderPainted(false);
            setFocusPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setCursor(new Cursor(Cursor.HAND_CURSOR));

            Dimension size = new Dimension(190, 34);
            setPreferredSize(size);
            setMaximumSize(size);
            setMinimumSize(size);

            setAlignmentX(CENTER_ALIGNMENT);
            setBorder(BorderFactory.createEmptyBorder(6, 14, 6, 14));

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    repaint();
                }
            });
        }

        public void setBaseColor(Color c) { this.baseColor = c; }
        public void setHoverColor(Color c) { this.hoverColor = c; }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();

            Color fill;
            if (!isEnabled()) {
                fill = new Color(148, 163, 184, 18);
            } else {
                fill = hovered ? hoverColor : baseColor;
            }

            int pillWidth = w - 4;
            int x = (w - pillWidth) / 2;

            g2.setColor(fill);
            g2.fillRoundRect(x, 0, pillWidth, h, h, h);

            g2.setColor(isEnabled() ? getForeground() : new Color(148, 163, 184));
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            String text = getText();
            int textWidth = fm.stringWidth(text);
            int textX = (w - textWidth) / 2;
            int textY = (h + fm.getAscent()) / 2 - 2;
            g2.drawString(text, textX, textY);

            g2.dispose();
        }
    }

    private static class StatCard extends JPanel {

        private final Color c1;
        private final Color c2;
        private final String title;
        private final String value;
        private final String note;

        public StatCard(String title, String value, String note, Color c1, Color c2) {
            this.c1 = c1;
            this.c2 = c2;
            this.title = title;
            this.value = value;
            this.note = note;

            setOpaque(false);
            setLayout(new GridBagLayout());
            setPreferredSize(new Dimension(0, 100));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();

            g2.setColor(new Color(15, 23, 42, 25));
            g2.fillRoundRect(5, 6, w - 10, h - 10, 22, 22);

            GradientPaint gp = new GradientPaint(0, 0, c1, w, h, c2);
            g2.setPaint(gp);
            g2.fillRoundRect(0, 0, w - 10, h - 10, 20, 20);

            g2.setColor(Color.WHITE);
            g2.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            g2.drawString(title, 18, 24);

            g2.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 22));
            g2.drawString(value, 18, 52);

            g2.setFont(new Font("Segoe UI", Font.PLAIN, 11));
            g2.setColor(new Color(226, 232, 240));
            g2.drawString(note, 18, 74);

            g2.dispose();
        }
    }
}
