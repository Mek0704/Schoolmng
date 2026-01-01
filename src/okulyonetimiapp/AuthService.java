package okulyonetimiapp;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;

public class AuthService {

    /**
     * Giriş yapan kullanıcı için UserSession döner.
     * Başarısızsa null döner.
     */
    public static UserSession authenticate(String username, String password) {

        String call = "{CALL sp_authenticate(?, ?)}";

        try (Connection conn = DBConnection.getConnection();
             CallableStatement cs = conn.prepareCall(call)) {

            cs.setString(1, username);
            cs.setString(2, password); // şimdilik hash yok, düz şifre

            try (ResultSet rs = cs.executeQuery()) {
                if (rs.next()) {
                    int userId = rs.getInt("user_id");
                    String uname = rs.getString("username");
                    String role = rs.getString("role");
                    return new UserSession(userId, uname, role);
                }
                return null;
            }

        } catch (SQLException e) {
            e.printStackTrace();
            return null;
        }
    }
}
