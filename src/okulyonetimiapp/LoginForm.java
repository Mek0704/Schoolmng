package okulyonetimiapp;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

public class LoginForm extends JFrame {

    private static final Logger logger = Logger.getLogger(LoginForm.class.getName());

    private JTextField txtUsername;
    private JPasswordField txtPassword;
    private JLabel lblMessage;
    private JButton btnLogin;

    // StartFrame'den gelen portal: "Student" / "Teacher" / "Admin"
    private final String portalRole;
    private Color accentColor;
    private String portalTitle;

    // ===== ÖNEMLİ: Artık LoginForm(String portalRole) constructor'ı var =====
    public LoginForm(String portalRole) {
        this.portalRole = (portalRole != null) ? portalRole : "Student";
        resolveRoleUI();
        initUI();
    }

    // Rol’e göre başlık ve buton rengi
    private void resolveRoleUI() {
        if ("Teacher".equalsIgnoreCase(portalRole)) {
            portalTitle = "Teacher Portal";
            accentColor = new Color(16, 185, 129);
        } else if ("Admin".equalsIgnoreCase(portalRole)) {
            portalTitle = "Admin Portal";
            accentColor = new Color(239, 68, 68);
        } else {
            portalTitle = "Student Portal";
            accentColor = new Color(59, 130, 246);
        }
    }

    private void initUI() {
        setTitle("School Management System - " + portalTitle);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(900, 520));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        // Arka plan (koyu mavi gradient)
        GradientBackgroundPanel background = new GradientBackgroundPanel();
        background.setLayout(new BorderLayout());
        add(background, BorderLayout.CENTER);

        // Ortadaki kart
        RoundedPanel card = new RoundedPanel(26);
        card.setBackground(new Color(255, 255, 255, 235));
        card.setLayout(null);
        card.setPreferredSize(new Dimension(420, 340));
        card.setOpaque(false);

        // Kartı ortalamak için wrapper
        JPanel centerWrapper = new JPanel();
        centerWrapper.setOpaque(false);
        centerWrapper.setLayout(new java.awt.GridBagLayout());
        centerWrapper.add(card, new java.awt.GridBagConstraints());
        background.add(centerWrapper, BorderLayout.CENTER);

        // ----- Başlıklar -----
        JLabel lblTitle = new JLabel(portalTitle, SwingConstants.CENTER);
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 20));
        lblTitle.setForeground(new Color(15, 23, 42));
        lblTitle.setBounds(40, 32, 340, 30);
        card.add(lblTitle);

        JLabel lblSubtitle = new JLabel("Sign in to continue", SwingConstants.CENTER);
        lblSubtitle.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        lblSubtitle.setForeground(new Color(107, 114, 128));
        lblSubtitle.setBounds(40, 60, 340, 22);
        card.add(lblSubtitle);

        // ----- Username -----
        JLabel lblUser = new JLabel("Username");
        lblUser.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        lblUser.setForeground(new Color(55, 65, 81));
        lblUser.setBounds(40, 105, 200, 18);
        card.add(lblUser);

        txtUsername = new JTextField();
        txtUsername.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        txtUsername.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(209, 213, 219)),
                BorderFactory.createEmptyBorder(6, 8, 6, 8)
        ));
        txtUsername.setBounds(40, 126, 340, 32);
        card.add(txtUsername);

        // ----- Password -----
        JLabel lblPass = new JLabel("Password");
        lblPass.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        lblPass.setForeground(new Color(55, 65, 81));
        lblPass.setBounds(40, 171, 200, 18);
        card.add(lblPass);

        txtPassword = new JPasswordField();
        txtPassword.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        txtPassword.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(209, 213, 219)),
                BorderFactory.createEmptyBorder(6, 8, 6, 8)
        ));
        txtPassword.setBounds(40, 192, 340, 32);
        card.add(txtPassword);

        // Enter ile login
        txtPassword.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    doLogin();
                }
            }
        });

        // ----- Hata / bilgi mesajı -----
        lblMessage = new JLabel("");
        lblMessage.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblMessage.setForeground(new Color(220, 38, 38));
        lblMessage.setHorizontalAlignment(SwingConstants.LEFT);
        lblMessage.setBounds(40, 230, 340, 18);
        card.add(lblMessage);

        // ----- Login butonu -----
        btnLogin = new JButton("Sign in");
        btnLogin.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 14));
        btnLogin.setForeground(Color.WHITE);
        btnLogin.setBackground(accentColor);
        btnLogin.setFocusPainted(false);
        btnLogin.setBorderPainted(false);
        btnLogin.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btnLogin.setBounds(40, 262, 340, 36);
        btnLogin.setBorder(BorderFactory.createEmptyBorder());
        btnLogin.addActionListener(e -> doLogin());
        card.add(btnLogin);
    }

    // ================== LOGIN İŞLEMİ ==================
    private void doLogin() {
        String username = txtUsername.getText().trim();
        String password = new String(txtPassword.getPassword());

        if (username.isEmpty() || password.isEmpty()) {
            lblMessage.setText("Username and password cannot be empty.");
            return;
        }

        UserSession session = AuthService.authenticate(username, password);

        if (session == null) {
            lblMessage.setText("Invalid username or password.");
            return;
        }

        // Portal ile DB rolü uyumlu mu?
        if (!session.getRole().equalsIgnoreCase(portalRole)) {
            lblMessage.setText("This account is not a " + portalRole + " account.");
            return;
        }

        lblMessage.setText("");

        DashboardFrame dashboard = new DashboardFrame(session);
        dashboard.setVisible(true);

        this.dispose();  // login ekranını kapat
    }

    // ================== MAIN (istersen StartFrame yerine bunu da kullanabilirsin) ==================
    public static void main(String[] args) {
        try {
            for (javax.swing.UIManager.LookAndFeelInfo info :
                    javax.swing.UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    javax.swing.UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (Exception ex) {
            logger.log(Level.SEVERE, null, ex);
        }

        SwingUtilities.invokeLater(() -> {
            // İstersen burayı StartFrame ile de değiştirebilirsin:
            // new StartFrame().setVisible(true);
            new StartFrame().setVisible(true);
        });
    }

    // ================== YARDIMCI SINIFLAR ==================

    // Arka plan gradient (koyu mavi)
    private static class GradientBackgroundPanel extends JPanel {
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            GradientPaint gp = new GradientPaint(
                    0, 0, new Color(15, 23, 42),
                    0, getHeight(), new Color(30, 64, 175)
            );
            g2.setPaint(gp);
            g2.fillRect(0, 0, getWidth(), getHeight());
        }
    }

    // Yuvarlatılmış kart paneli
    private static class RoundedPanel extends JPanel {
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

            // Shadow
            g2.setColor(new Color(15, 23, 42, 30));
            g2.fillRoundRect(6, 8, w - 12, h - 12, radius + 8, radius + 8);

            g2.setColor(getBackground());
            g2.fillRoundRect(0, 0, w - 12, h - 12, radius, radius);

            g2.dispose();
            super.paintComponent(g);
        }
    }
}
