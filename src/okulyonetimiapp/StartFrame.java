package okulyonetimiapp;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

public class StartFrame extends JFrame {

    public StartFrame() {
        setTitle("School Management System");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(900, 550);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        // Arka plan paneli (mavi gradient)
        JPanel bg = new GradientPanel();
        bg.setLayout(new BorderLayout());
        add(bg, BorderLayout.CENTER);

        // Üst başlık
        JLabel lblTitle = new JLabel("School Management System", SwingConstants.CENTER);
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 24));
        lblTitle.setForeground(new Color(15, 23, 42));
        lblTitle.setBorder(new EmptyBorder(20, 0, 10, 0));
        bg.add(lblTitle, BorderLayout.NORTH);

        // Alt açıklama
        JLabel lblSub = new JLabel("Select your portal", SwingConstants.CENTER);
        lblSub.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        lblSub.setForeground(new Color(75, 85, 99));
        lblSub.setBorder(new EmptyBorder(0, 0, 10, 0));
        bg.add(lblSub, BorderLayout.SOUTH);

        // Ortadaki 3 kart
        JPanel center = new JPanel(new GridBagLayout());
        center.setOpaque(false);
        bg.add(center, BorderLayout.CENTER);

        JPanel cards = new JPanel(new GridLayout(1, 3, 24, 0));
        cards.setOpaque(false);
        cards.setBorder(new EmptyBorder(10, 40, 10, 40));

        RoleCard studentCard = new RoleCard(
                "Student Portal",
                "View courses, schedule, grades\nand announcements.",
                new Color(59, 130, 246),
                () -> openLogin("Student")
        );

        RoleCard teacherCard = new RoleCard(
                "Teacher Portal",
                "Manage sections, grades,\nand attendance.",
                new Color(234, 179, 8),
                () -> openLogin("Teacher")
        );

        RoleCard adminCard = new RoleCard(
                "Admin Portal",
                "Manage users, programs,\nsections and reports.",
                new Color(239, 68, 68),
                () -> openLogin("Admin")
        );

        cards.add(studentCard);
        cards.add(teacherCard);
        cards.add(adminCard);

        center.add(cards);

        // Alt köşe küçük label
        JLabel lblFooter = new JLabel("© 2025 School Manager", SwingConstants.RIGHT);
        lblFooter.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        lblFooter.setForeground(new Color(107, 114, 128));
        lblFooter.setBorder(new EmptyBorder(0, 0, 10, 16));
        bg.add(lblFooter, BorderLayout.PAGE_END);
    }

    private void openLogin(String portalRole) {
        // Burada portalRole sadece UI için, gerçek rol DB'den gelecek
        LoginForm login = new LoginForm(portalRole);
        login.setVisible(true);
        this.dispose();
    }

    // Basit gradient arka plan paneli
    private static class GradientPanel extends JPanel {
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            GradientPaint gp = new GradientPaint(
                    0, 0, new Color(219, 234, 254),
                    0, getHeight(), new Color(248, 250, 252)
            );
            g2.setPaint(gp);
            g2.fillRect(0, 0, getWidth(), getHeight());
        }
    }

    // Tıklanabilir rol kartı
    private static class RoleCard extends JPanel {

        public RoleCard(String title, String desc, Color accent, Runnable onClick) {
            setOpaque(false);
            setLayout(new BorderLayout());
            setBorder(new EmptyBorder(16, 16, 16, 16));

            JPanel card = new JPanel(new BorderLayout());
            card.setOpaque(false);
            add(card, BorderLayout.CENTER);

            JLabel lblTitle = new JLabel(title);
            lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 18));
            lblTitle.setForeground(new Color(15, 23, 42));
            lblTitle.setBorder(new EmptyBorder(0, 0, 8, 0));

            JTextArea txtDesc = new JTextArea(desc);
            txtDesc.setFont(new Font("Segoe UI", Font.PLAIN, 13));
            txtDesc.setEditable(false);
            txtDesc.setFocusable(false);
            txtDesc.setLineWrap(true);
            txtDesc.setWrapStyleWord(true);
            txtDesc.setOpaque(false);
            txtDesc.setForeground(new Color(75, 85, 99));
            txtDesc.setBorder(null);

            JPanel content = new JPanel(new BorderLayout());
            content.setOpaque(false);
            content.add(lblTitle, BorderLayout.NORTH);
            content.add(txtDesc, BorderLayout.CENTER);
            content.setBorder(new EmptyBorder(12, 16, 12, 16));

            card.add(content, BorderLayout.CENTER);

            // Alt accent bar
            JPanel accentBar = new JPanel();
            accentBar.setPreferredSize(new Dimension(0, 5));
            accentBar.setBackground(accent);
            card.add(accentBar, BorderLayout.SOUTH);

            // Hover + click
            setCursor(new Cursor(Cursor.HAND_CURSOR));

            MouseAdapter adapter = new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createEmptyBorder(0, 0, 0, 0),
                            BorderFactory.createLineBorder(accent, 2, true)
                    ));
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    setBorder(new EmptyBorder(0, 0, 0, 0));
                    repaint();
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    onClick.run();
                }
            };

            addMouseListener(adapter);
            card.addMouseListener(adapter);
            content.addMouseListener(adapter);
            lblTitle.addMouseListener(adapter);
            txtDesc.addMouseListener(adapter);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();

            g2.setColor(new Color(255, 255, 255, 230));
            g2.fillRoundRect(0, 0, w - 1, h - 1, 18, 18);

            g2.setColor(new Color(226, 232, 240));
            g2.drawRoundRect(0, 0, w - 1, h - 1, 18, 18);

            g2.dispose();
            super.paintComponent(g);
        }
    }

    // Test için main
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            new StartFrame().setVisible(true);
        });
    }
}
