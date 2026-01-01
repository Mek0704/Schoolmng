package okulyonetimiapp;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;

public class TermService {

    // "Current term" seçimi: tarih aralığında olan term
    // Eğer bulunamazsa: en güncel term'i fallback seç
    public static Integer getCurrentTermId() {
        String sqlCurrent = """
            SELECT term_id
            FROM term
            WHERE CURDATE() BETWEEN start_date AND end_date
            ORDER BY year DESC, term_id DESC
            LIMIT 1
        """;

        String sqlFallback = """
            SELECT term_id
            FROM term
            ORDER BY year DESC, term_id DESC
            LIMIT 1
        """;

        try (Connection conn = DBConnection.getConnection()) {

            // 1) current term dene
            try (PreparedStatement ps = conn.prepareStatement(sqlCurrent);
                 ResultSet rs = ps.executeQuery()) {

                if (rs.next()) return rs.getInt("term_id");
            }

            // 2) fallback: en güncel term
            try (PreparedStatement ps = conn.prepareStatement(sqlFallback);
                 ResultSet rs = ps.executeQuery()) {

                if (rs.next()) return rs.getInt("term_id");
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return null;
    }

    // Add/Drop açık mı?
    public static boolean isAddDropOpen(int termId) {
        String sql = """
            SELECT is_open, add_drop_start_date, add_drop_end_date
            FROM term
            WHERE term_id = ?
        """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, termId);

            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return false;

                int isOpen = rs.getInt("is_open");
                java.sql.Date s = rs.getDate("add_drop_start_date");
                java.sql.Date e = rs.getDate("add_drop_end_date");

                if (isOpen != 1) return false;
                if (s == null || e == null) return false;

                LocalDate today = LocalDate.now();
                LocalDate start = s.toLocalDate();
                LocalDate end = e.toLocalDate();

                return !(today.isBefore(start) || today.isAfter(end));
            }

        } catch (SQLException ex) {
            ex.printStackTrace();
            return false;
        }
    }

    // Admin: aç (güvenli yöntem: tarihleri Java'da hesapla)
    public static boolean openAddDrop(int termId, int days) {
        String sql = """
            UPDATE term
            SET is_open = 1,
                add_drop_start_date = ?,
                add_drop_end_date   = ?
            WHERE term_id = ?
        """;

        LocalDate start = LocalDate.now();
        LocalDate end = start.plusDays(days);

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setDate(1, java.sql.Date.valueOf(start));
            ps.setDate(2, java.sql.Date.valueOf(end));
            ps.setInt(3, termId);

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    // Admin: kapat
    public static boolean closeAddDrop(int termId) {
        String sql = """
            UPDATE term
            SET is_open = 0,
                add_drop_start_date = NULL,
                add_drop_end_date   = NULL
            WHERE term_id = ?
        """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, termId);
            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
}
