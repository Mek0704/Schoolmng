package okulyonetimiapp;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.ListSelectionEvent;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;

public class MyExamsPanel extends JPanel {

    private final UserSession session;

    private Integer studentId;
    private Integer termId;

    private JLabel lblInfo;
    private JLabel lblSummary;

    private JTextField txtSearch;
    private JButton btnSearch, btnRefresh;

    private JTable table;
    private DefaultTableModel model;

    // schema detect (end_time gibi kolonlar farklıysa patlamasın)
    private boolean schemaChecked = false;

    private final String EX_TABLE = "exam";
    private String exPkCol;         // exam_id
    private String exSectionFkCol;  // section_id
    private String exTitleCol;      // title/name/type
    private String exDateCol;       // exam_date/date
    private String exStartCol;      // start_time/time/start
    private String exEndCol;        // end_time (optional)
    private String exMaxCol;        // max_score/total

    public MyExamsPanel(UserSession session) {
        this.session = session;
        loadStudentId();
        initUI();
        refresh();
    }

    private void loadStudentId() {
        String sql = "SELECT student_id FROM student WHERE user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, session.getUserId());
            try (ResultSet rs = ps.executeQuery()) {
                studentId = rs.next() ? rs.getInt(1) : null;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            studentId = null;
        }
    }

    private void initUI() {
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));

        // Top bar
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(0, 2, 6, 2));

        JLabel lblTitle = new JLabel("My Exams");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        lblTitle.setForeground(new Color(15, 23, 42));

        lblSummary = new JLabel(" ");
        lblSummary.setHorizontalAlignment(SwingConstants.RIGHT);
        lblSummary.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblSummary.setForeground(new Color(107, 114, 128));

        top.add(lblTitle, BorderLayout.WEST);
        top.add(lblSummary, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        // Table
        model = new DefaultTableModel(
                new String[]{"exam_id", "Course", "Section", "Title", "Date", "Start", "End", "Max"}, 0
        ) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };

        table = new JTable(model);
        styleTable(table);
        hideColumn(table, 0);

        DefaultTableCellRenderer center = new DefaultTableCellRenderer();
        center.setHorizontalAlignment(SwingConstants.CENTER);
        setCenterRenderer("Date", center);
        setCenterRenderer("Start", center);
        setCenterRenderer("End", center);
        setCenterRenderer("Max", center);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        // Header row (search)
        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);

        lblInfo = new JLabel(" ");
        lblInfo.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblInfo.setForeground(new Color(107, 114, 128));

        JPanel right = new JPanel();
        right.setOpaque(false);

        txtSearch = new JTextField(18);
        txtSearch.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        txtSearch.setToolTipText("Search: course / section / title / date");
        txtSearch.addActionListener(e -> loadExams(txtSearch.getText()));

        btnSearch = new JButton("Search");
        btnSearch.addActionListener(e -> loadExams(txtSearch.getText()));

        btnRefresh = new JButton("Refresh");
        btnRefresh.addActionListener(e -> {
            txtSearch.setText("");
            refresh();
        });

        right.add(txtSearch);
        right.add(btnSearch);
        right.add(btnRefresh);

        header.add(lblInfo, BorderLayout.WEST);
        header.add(right, BorderLayout.EAST);

        JPanel wrapper = new DashboardFrame.RoundedPanel(18);
        wrapper.setLayout(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.setBackground(new Color(255, 255, 255, 230));
        wrapper.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));
        wrapper.add(header, BorderLayout.NORTH);
        wrapper.add(scroll, BorderLayout.CENTER);

        add(wrapper, BorderLayout.CENTER);

        table.getSelectionModel().addListSelectionListener(this::onSelectionChanged);
    }

    private void refresh() {
        model.setRowCount(0);

        termId = TermService.getCurrentTermId();

        if (studentId == null) {
            lblInfo.setText("Student bulunamadı.");
            lblInfo.setForeground(new Color(220, 38, 38));
            lblSummary.setText("Total: 0");
            return;
        }
        if (termId == null) {
            lblInfo.setText("Current Term bulunamadı.");
            lblInfo.setForeground(new Color(220, 38, 38));
            lblSummary.setText("Total: 0");
            return;
        }

        lblInfo.setText("Current term exams are listed for your enrolled courses.");
        lblInfo.setForeground(new Color(107, 114, 128));

        loadExams(null);
    }

    private void detectSchemaOnce() {
        if (schemaChecked) return;
        schemaChecked = true;

        try (Connection conn = DBConnection.getConnection()) {
            if (!tableExists(conn, EX_TABLE)) return;

            exPkCol        = firstExistingColumn(conn, EX_TABLE, "exam_id", "id");
            exSectionFkCol = firstExistingColumn(conn, EX_TABLE, "section_id", "sectionId");
            exTitleCol     = firstExistingColumn(conn, EX_TABLE, "title", "name", "exam_type", "type");
            exDateCol      = firstExistingColumn(conn, EX_TABLE, "exam_date", "date");
            exStartCol     = firstExistingColumn(conn, EX_TABLE, "start_time", "time", "start");
            exEndCol       = firstExistingColumn(conn, EX_TABLE, "end_time", "end"); // OPTIONAL
            exMaxCol       = firstExistingColumn(conn, EX_TABLE, "max_score", "max_points", "total_points", "total");
        } catch (SQLException ignored) {}
    }

    private void loadExams(String keyword) {
        detectSchemaOnce();
        model.setRowCount(0);

        if (exPkCol == null || exSectionFkCol == null) {
            lblInfo.setText("Exam schema mismatch: exam_id/section_id columns not found.");
            lblInfo.setForeground(new Color(220, 38, 38));
            lblSummary.setText("Total: 0");
            return;
        }

        // Expressions (null-safe)
        String titleExpr = (exTitleCol != null) ? ("ex." + exTitleCol) : "NULL";
        String dateExpr  = (exDateCol != null) ? ("ex." + exDateCol) : "NULL";
        String startExpr = (exStartCol != null) ? ("ex." + exStartCol) : "NULL";
        String endExpr   = (exEndCol != null) ? ("ex." + exEndCol) : "NULL";
        String maxExpr   = (exMaxCol != null) ? ("ex." + exMaxCol) : "NULL";

        boolean hasKey = keyword != null && !keyword.trim().isEmpty();

        // IMPORTANT: öğrenci sadece ENROLLED/ACTIVE kayıtlarının examlerini görsün
        // Sizde status isimleri farklıysa burada uyarlarsınız.
        String sql = """
            SELECT
              ex.%s AS exam_id,
              c.code AS course_code,
              sec.section_code AS section_code,
              %s AS title_text,
              %s AS date_text,
              %s AS start_text,
              %s AS end_text,
              %s AS max_text
            FROM enrollment e
            JOIN section sec ON sec.section_id = e.section_id
            JOIN course  c   ON c.course_id = sec.course_id
            JOIN %s ex       ON ex.%s = sec.section_id
            WHERE e.student_id = ?
              AND sec.term_id = ?
              AND e.status IN ('active','enrolled')
        """.formatted(
                exPkCol,
                titleExpr, dateExpr, startExpr, endExpr, maxExpr,
                EX_TABLE, exSectionFkCol
        );

        if (hasKey) {
            sql += """
              AND (
                   c.code LIKE ?
                OR sec.section_code LIKE ?
                OR CAST(%s AS CHAR) LIKE ?
                OR CAST(%s AS CHAR) LIKE ?
              )
            """.formatted(titleExpr, dateExpr);
        }

        sql += " ORDER BY date_text, start_text, course_code, section_code, exam_id";

        int total = 0;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            int i = 1;
            ps.setInt(i++, studentId);
            ps.setInt(i++, termId);

            if (hasKey) {
                String k = "%" + keyword.trim() + "%";
                ps.setString(i++, k);
                ps.setString(i++, k);
                ps.setString(i++, k);
                ps.setString(i++, k);
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    total++;

                    String course  = safe(rs.getString("course_code"));
                    String section = safe(rs.getString("section_code"));
                    String title   = safe(rs.getString("title_text"));
                    String date    = safe(rs.getString("date_text"));
                    String start   = safe(rs.getString("start_text"));
                    String end     = safe(rs.getString("end_text"));
                    String max     = safe(rs.getString("max_text"));

                    model.addRow(new Object[]{
                            rs.getInt("exam_id"),
                            course, section, title, date, start, end, max
                    });
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
            lblInfo.setText("DB error while loading exams: " + e.getMessage());
            lblInfo.setForeground(new Color(220, 38, 38));
        }

        lblSummary.setText("Total: " + total);
    }

    private void onSelectionChanged(ListSelectionEvent e) {
        if (e.getValueIsAdjusting()) return;
        // şimdilik buton yok, sadece seçim
    }

    // ---------- UI helpers ----------
    private void styleTable(JTable t) {
        t.setRowHeight(26);
        t.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        t.getTableHeader().setFont(new Font("Segoe UI Semibold", Font.PLAIN, 13));
        t.getTableHeader().setBackground(new Color(241, 245, 249));
        t.getTableHeader().setForeground(new Color(30, 64, 175));
        t.setShowGrid(false);
        t.setIntercellSpacing(new Dimension(0, 0));
        t.setFillsViewportHeight(true);
        t.setSelectionBackground(new Color(219, 234, 254));
        t.setSelectionForeground(new Color(30, 64, 175));
        t.getTableHeader().setReorderingAllowed(false);
    }

    private void hideColumn(JTable t, int viewIndex) {
        TableColumn col = t.getColumnModel().getColumn(viewIndex);
        col.setMinWidth(0);
        col.setMaxWidth(0);
        col.setPreferredWidth(0);
    }

    private void setCenterRenderer(String colName, DefaultTableCellRenderer r) {
        int idx = table.getColumnModel().getColumnIndex(colName);
        table.getColumnModel().getColumn(idx).setCellRenderer(r);
    }

    private static String safe(String s) {
        if (s == null) return "-";
        s = s.trim();
        return s.isEmpty() ? "-" : s;
    }

    // ---------- schema helpers ----------
    private boolean tableExists(Connection conn, String table) throws SQLException {
        DatabaseMetaData md = conn.getMetaData();
        try (ResultSet rs = md.getTables(conn.getCatalog(), null, table, new String[]{"TABLE"})) {
            if (rs.next()) return true;
        }
        try (ResultSet rs = md.getTables(conn.getCatalog(), null, table.toUpperCase(), new String[]{"TABLE"})) {
            if (rs.next()) return true;
        }
        try (ResultSet rs = md.getTables(conn.getCatalog(), null, table.toLowerCase(), new String[]{"TABLE"})) {
            return rs.next();
        }
    }

    private boolean hasColumn(Connection conn, String table, String column) throws SQLException {
        DatabaseMetaData md = conn.getMetaData();
        try (ResultSet rs = md.getColumns(conn.getCatalog(), null, table, column)) { if (rs.next()) return true; }
        try (ResultSet rs = md.getColumns(conn.getCatalog(), null, table.toUpperCase(), column)) { if (rs.next()) return true; }
        try (ResultSet rs = md.getColumns(conn.getCatalog(), null, table.toLowerCase(), column)) { return rs.next(); }
    }

    private String firstExistingColumn(Connection conn, String table, String... candidates) throws SQLException {
        for (String c : candidates) if (hasColumn(conn, table, c)) return c;
        return null;
    }
}