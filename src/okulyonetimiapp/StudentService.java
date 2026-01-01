package okulyonetimiapp;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import javax.swing.table.DefaultTableModel;

public class StudentService {

    // user_id'den student_id bul
    public Integer findStudentIdByUserId(int userId) {
        String sql = "SELECT student_id FROM student WHERE user_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("student_id");
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null; // bulunamazsa
    }

    /**
     * Öğrencinin aktif / tüm derslerini getirip verilen TableModel'i doldurur.
     * Tabloda kolon sırası şöyle varsayıyorum:
     * 0: Course Code, 1: Course Name, 2: Term, 3: Status, 4: Letter
     */
    public void loadCurrentCoursesIntoTable(int studentId, DefaultTableModel model) {
        String sql =
            "SELECT c.code AS course_code, " +
            "       COALESCE(c.name_en, c.name_tr) AS course_name, " +
            "       CONCAT(t.year, ' ', t.term_name) AS term_name, " +
            "       e.status, " +
            "       e.letter_grade " +
            "FROM enrollment e " +
            "JOIN section s  ON e.section_id = s.section_id " +
            "JOIN course c   ON s.course_id = c.course_id " +
            "JOIN term t     ON s.term_id = t.term_id " +
            "WHERE e.student_id = ? " +
            "ORDER BY t.year DESC, t.term_name, c.code";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {

                // önce tabloyu temizle
                model.setRowCount(0);

                while (rs.next()) {
                    Object[] row = new Object[] {
                        rs.getString("course_code"),
                        rs.getString("course_name"),
                        rs.getString("term_name"),
                        rs.getString("status"),
                        rs.getString("letter_grade")
                    };
                    model.addRow(row);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // Aktif ders sayısı (Dashboard üstteki kart için)
    public int countActiveCourses(int studentId) {
        String sql = "SELECT COUNT(*) AS cnt FROM enrollment " +
                     "WHERE student_id = ? AND status = 'active'";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("cnt");
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    // Tamamlanan ders sayısı (Completed Courses kartı için)
    public int countCompletedCourses(int studentId) {
        String sql = "SELECT COUNT(*) AS cnt FROM enrollment " +
                     "WHERE student_id = ? AND status = 'completed'";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("cnt");
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }
}
