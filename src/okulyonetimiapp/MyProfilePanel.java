package okulyonetimiapp;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class MyProfilePanel extends JPanel {

    private final UserSession session;

    private JLabel lblStudentNoValue;
    private JLabel lblNameValue;
    private JLabel lblDepartmentValue;
    private JLabel lblProgramValue;
    private JLabel lblClassValue;
    private JLabel lblStatusValue;
    private JLabel lblRegYearValue;
    private JLabel lblEmailValue;

    public MyProfilePanel(UserSession session) {
        this.session = session;
        initUI();
        loadProfile();
    }

    private void initUI() {
        setLayout(new BorderLayout());
        setOpaque(false);

        // Üst bar
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(new EmptyBorder(4, 2, 10, 2));

        JLabel lblTitle = new JLabel("My Profile");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        lblTitle.setForeground(new Color(15, 23, 42));

        JLabel lblUser = new JLabel(session.getUsername() + "  •  " + session.getRole());
        lblUser.setHorizontalAlignment(SwingConstants.RIGHT);
        lblUser.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblUser.setForeground(new Color(107, 114, 128));

        top.add(lblTitle, BorderLayout.WEST);
        top.add(lblUser, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        // Bilgi kartı
        JPanel card = new JPanel(new GridLayout(0, 2, 10, 8));
        card.setBackground(new Color(255, 255, 255, 230));
        card.setBorder(new EmptyBorder(18, 24, 18, 24));

        addRow(card, "Student No:", lblStudentNoValue = createValueLabel());
        addRow(card, "Name:",       lblNameValue       = createValueLabel());
        addRow(card, "Department:", lblDepartmentValue = createValueLabel());
        addRow(card, "Program:",    lblProgramValue    = createValueLabel());
        addRow(card, "Class Level:",lblClassValue      = createValueLabel());
        addRow(card, "Status:",     lblStatusValue     = createValueLabel());
        addRow(card, "Reg. Year:",  lblRegYearValue    = createValueLabel());
        addRow(card, "Email:",      lblEmailValue      = createValueLabel());

        JPanel bg = new JPanel(new BorderLayout());
        bg.setOpaque(false);
        bg.add(card, BorderLayout.NORTH);

        add(bg, BorderLayout.CENTER);
    }

    private JLabel createValueLabel() {
        JLabel lbl = new JLabel("-");
        lbl.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        lbl.setForeground(new Color(31, 41, 55));
        return lbl;
    }

    private void addRow(JPanel panel, String labelText, JLabel valueLabel) {
        JLabel lbl = new JLabel(labelText);
        lbl.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 13));
        lbl.setForeground(new Color(75, 85, 99));
        panel.add(lbl);
        panel.add(valueLabel);
    }

    private void loadProfile() {
        String sql = """
                SELECT
                    s.student_no,
                    s.first_name,
                    s.last_name,
                    s.class_level,
                    s.status,
                    s.registration_year,
                    d.name AS department_name,
                    p.name AS program_name,
                    u.email
                FROM student s
                JOIN user u       ON s.user_id = u.user_id
                JOIN department d ON s.department_id = d.department_id
                JOIN program p    ON s.program_id = p.program_id
                WHERE s.user_id = ?
                """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, session.getUserId());

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    lblStudentNoValue.setText(rs.getString("student_no"));
                    String fullName = rs.getString("first_name") + " " + rs.getString("last_name");
                    lblNameValue.setText(fullName);
                    lblDepartmentValue.setText(rs.getString("department_name"));
                    lblProgramValue.setText(rs.getString("program_name"));
                    lblClassValue.setText(String.valueOf(rs.getInt("class_level")));
                    lblStatusValue.setText(rs.getString("status"));
                    lblRegYearValue.setText(String.valueOf(rs.getInt("registration_year")));
                    lblEmailValue.setText(rs.getString("email"));
                } else {
                    JOptionPane.showMessageDialog(
                            this,
                            "Student profile bulunamadı.",
                            "Bilgi",
                            JOptionPane.INFORMATION_MESSAGE
                    );
                }
            }

        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(
                    this,
                    "Profile yüklenirken hata oluştu:\n" + ex.getMessage(),
                    "Veritabanı Hatası",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }
}
