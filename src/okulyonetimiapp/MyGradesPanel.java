package okulyonetimiapp;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class MyGradesPanel extends JPanel {

    private final UserSession session;
    private JTable table;
    private DefaultTableModel tableModel;

    // DB değiştirmiyoruz → student total için sabit weights şart
    private static final int W_MID = 30;
    private static final int W_FIN = 50;
    private static final int W_OTH = 20;

    public MyGradesPanel(UserSession session) {
        this.session = session;
        System.out.println("DEBUG: MyGradesPanel created for userId=" + session.getUserId());
        initUI();
        loadGrades();

        // Panel her görünür olduğunda güncelle (HierarchyEvent yerine)
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentShown(ComponentEvent e) {
                loadGrades();
            }
        });
    }

    private void initUI() {
        setLayout(new BorderLayout());
        setOpaque(false);

        // Üst bar: başlık + kullanıcı
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(new EmptyBorder(4, 2, 10, 2));

        JLabel lblTitle = new JLabel("My Grades");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        lblTitle.setForeground(new Color(15, 23, 42));

        JLabel lblUser = new JLabel(session.getUsername() + "  •  " + session.getRole());
        lblUser.setHorizontalAlignment(SwingConstants.RIGHT);
        lblUser.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblUser.setForeground(new Color(107, 114, 128));

        top.add(lblTitle, BorderLayout.WEST);
        top.add(lblUser, BorderLayout.EAST);

        add(top, BorderLayout.NORTH);

        // Tablo modeli (+ Total)
        tableModel = new DefaultTableModel(
                new Object[]{
                        "Course Code", "Course Name", "Term",
                        "Midterm", "Final", "Other",
                        "Total",           // NEW
                        "Letter", "GPA Weight"
                }, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int columnIndex) {
                // Numeric kolonlar Double olsun (render/format düzgün dursun)
                return switch (columnIndex) {
                    case 3, 4, 5, 6, 8 -> Double.class; // mid, fin, other, total, gpa
                    default -> String.class;
                };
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

        // Numeric kolonları ortala
        DefaultTableCellRenderer center = new DefaultTableCellRenderer();
        center.setHorizontalAlignment(SwingConstants.CENTER);
        for (int c : new int[]{3, 4, 5, 6, 7, 8}) {
            table.getColumnModel().getColumn(c).setCellRenderer(center);
        }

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

    private void loadGrades() {
        tableModel.setRowCount(0);

        String sql = """
                SELECT
                    c.code AS course_code,
                    COALESCE(c.name_en, c.name_tr) AS course_name,
                    CONCAT(t.year, ' ', t.term_name) AS term_label,
                    e.midterm_grade,
                    e.final_grade,
                    e.other_grade,
                    e.letter_grade,
                    e.gpa_weight
                FROM student s
                JOIN enrollment e ON e.student_id = s.student_id
                JOIN section sec  ON e.section_id = sec.section_id
                JOIN course c     ON sec.course_id = c.course_id
                JOIN term t       ON sec.term_id = t.term_id
                WHERE s.user_id = ?
                  AND e.status <> 'dropped'
                ORDER BY t.year DESC, t.term_name DESC, c.code
                """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, session.getUserId());

            try (ResultSet rs = ps.executeQuery()) {
                boolean hasRow = false;

                while (rs.next()) {
                    hasRow = true;

                    String courseCode = rs.getString("course_code");
                    String courseName = rs.getString("course_name");
                    String termLabel  = rs.getString("term_label");

                    Double midterm   = getNullableDouble(rs, "midterm_grade");
                    Double fin       = getNullableDouble(rs, "final_grade");
                    Double other     = getNullableDouble(rs, "other_grade");
                    String letter    = rs.getString("letter_grade");
                    Double gpaWeight = getNullableDouble(rs, "gpa_weight");

                    Double total = computeTotal(midterm, fin, other);

                    tableModel.addRow(new Object[]{
                            courseCode,
                            courseName,
                            termLabel,
                            midterm,
                            fin,
                            other,
                            total,
                            letter,
                            gpaWeight
                    });
                }

                if (!hasRow) {
                    tableModel.addRow(new Object[]{
                            "-", "No grades yet", "-", null, null, null, null, null, null
                    });
                }
            }

        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(
                    this,
                    "Grades yüklenirken hata oluştu:\n" + ex.getMessage(),
                    "Veritabanı Hatası",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private Double computeTotal(Double mid, Double fin, Double oth) {
        if (mid == null || fin == null || oth == null) return null;

        double total = mid * (W_MID / 100.0)
                     + fin * (W_FIN / 100.0)
                     + oth * (W_OTH / 100.0);

        total = Math.round(total * 100.0) / 100.0;
        return total;
    }

    /**
     * DECIMAL / DOUBLE kolonları için null güvenli okuma yardımcı fonksiyonu.
     */
    private Double getNullableDouble(ResultSet rs, String columnLabel) throws SQLException {
        double value = rs.getDouble(columnLabel);
        if (rs.wasNull()) return null;
        return value;
    }
}