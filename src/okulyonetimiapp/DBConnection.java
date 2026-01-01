package okulyonetimiapp;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DBConnection {

    private static final String URL =
        "jdbc:mysql://localhost:3306/school_management?useSSL=false&serverTimezone=UTC";
    private static final String USER = "root";      // MySQL kullanıcı adın
    private static final String PASSWORD = "";      // MySQL şifren (boşsa "" kalsın)

    static {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            System.out.println("MySQL JDBC Driver yüklendi.");
        } catch (ClassNotFoundException e) {
            System.out.println("MySQL JDBC Driver bulunamadı!");
            e.printStackTrace();
        }
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }
}
