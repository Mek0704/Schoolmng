package okulyonetimiapp;

import java.sql.Connection;
import java.sql.SQLException;

public class TestDB {
    public static void main(String[] args) {
        try (Connection conn = DBConnection.getConnection()) {
            if (conn != null) {
                System.out.println("Bağlantı başarılı!");
            } else {
                System.out.println("Bağlantı NULL döndü!");
            }
        } catch (SQLException e) {
            System.out.println("Bağlantı HATASI:");
            e.printStackTrace();
        }
    }
}
