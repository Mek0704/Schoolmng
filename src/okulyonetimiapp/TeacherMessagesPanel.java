package okulyonetimiapp;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class TeacherMessagesPanel extends JPanel {

    private final UserSession session;
    private JTable table;
    private DefaultTableModel tableModel;
    private List<String> messageBodies = new ArrayList<>(); // Mesaj içeriklerini tutmak için

    private JTextField txtToUsername;
    private JTextField txtSubject;
    private JTextArea txtBody;

    public TeacherMessagesPanel(UserSession session) {
        this.session = session;
        initUI();
        loadMessages();
    }

    private void initUI() {
        setLayout(new BorderLayout());
        setOpaque(false);

        // Üst bar
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(new EmptyBorder(4, 2, 10, 2));

        JLabel lblTitle = new JLabel("Messages");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        lblTitle.setForeground(new Color(15, 23, 42));

        JLabel lblUser = new JLabel(session.getUsername() + "  •  " + session.getRole());
        lblUser.setHorizontalAlignment(SwingConstants.RIGHT);
        lblUser.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblUser.setForeground(new Color(107, 114, 128));

        top.add(lblTitle, BorderLayout.WEST);
        top.add(lblUser, BorderLayout.EAST);

        add(top, BorderLayout.NORTH);

        // Mesaj listesi
        tableModel = new DefaultTableModel(
                new Object[] { "Direction", "Date", "From", "To", "Subject" }, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        };

        table = new JTable(tableModel);
        table.setRowHeight(22);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        
        // Tablodan bir satır seçildiğinde body kısmını göster
        table.getSelectionModel().addListSelectionListener(e -> {
            int row = table.getSelectedRow();
            if (row != -1 && row < messageBodies.size()) {
                txtBody.setText(messageBodies.get(row));
                txtBody.setEditable(false); // Okuma modunda editlemeyi kapat
                txtBody.setBackground(new Color(245, 247, 250));
            }
        });

        JScrollPane spTable = new JScrollPane(table);
        spTable.setBorder(BorderFactory.createEmptyBorder());

        JPanel tableWrapper = new JPanel(new BorderLayout());
        tableWrapper.setBackground(new Color(255, 255, 255, 230));
        tableWrapper.setBorder(new EmptyBorder(10, 14, 8, 14));
        tableWrapper.add(spTable, BorderLayout.CENTER);

        // Compose/View alanı
        JPanel form = new JPanel(new BorderLayout(8, 8));
        form.setOpaque(false);
        form.setBorder(new EmptyBorder(4, 14, 10, 14));

        JPanel formTop = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        formTop.setOpaque(false);

        formTop.add(new JLabel("To:"));
        txtToUsername = new JTextField(12);
        formTop.add(txtToUsername);

        formTop.add(new JLabel("Subj:"));
        txtSubject = new JTextField(18);
        formTop.add(txtSubject);

        JButton btnSend = new JButton("Send New");
        btnSend.addActionListener(e -> sendMessage());
        formTop.add(btnSend);

        JButton btnClear = new JButton("New Message");
        btnClear.addActionListener(e -> {
            table.clearSelection();
            txtToUsername.setText("");
            txtSubject.setText("");
            txtBody.setText("");
            txtBody.setEditable(true);
            txtBody.setBackground(Color.WHITE);
        });
        formTop.add(btnClear);

        form.add(formTop, BorderLayout.NORTH);

        txtBody = new JTextArea(8, 80); // Yükseklik artırıldı
        txtBody.setLineWrap(true);
        txtBody.setWrapStyleWord(true);
        JScrollPane spBody = new JScrollPane(txtBody);
        spBody.setBorder(BorderFactory.createTitledBorder("Message Content / Compose Area"));

        form.add(spBody, BorderLayout.CENTER);

        JPanel formWrapper = new JPanel(new BorderLayout());
        formWrapper.setBackground(new Color(255, 255, 255, 230));
        formWrapper.add(form, BorderLayout.CENTER);

        JPanel bg = new JPanel(new BorderLayout());
        bg.setOpaque(false);
        bg.add(tableWrapper, BorderLayout.CENTER);
        bg.add(formWrapper, BorderLayout.SOUTH);

        add(bg, BorderLayout.CENTER);
    }

    private void loadMessages() {
        tableModel.setRowCount(0);
        messageBodies.clear();

        String sql = """
                SELECT 
                    m.message_id, m.sender_user_id, m.receiver_user_id, m.sent_at,
                    s.username AS sender_username, r.username AS receiver_username,
                    m.subject, m.body
                FROM message m
                JOIN user s ON m.sender_user_id = s.user_id
                JOIN user r ON m.receiver_user_id = r.user_id
                WHERE m.sender_user_id = ? OR m.receiver_user_id = ?
                ORDER BY m.sent_at DESC LIMIT 50
                """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, session.getUserId());
            ps.setInt(2, session.getUserId());

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int senderId = rs.getInt("sender_user_id");
                    String direction = (senderId == session.getUserId()) ? "Sent" : "Inbox";
                    
                    messageBodies.add(rs.getString("body")); // Body listeye eklenir
                    tableModel.addRow(new Object[] {
                            direction,
                            rs.getTimestamp("sent_at"),
                            rs.getString("sender_username"),
                            rs.getString("receiver_username"),
                            rs.getString("subject")
                    });
                }
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
    }

    private void sendMessage() {
        String toUser = txtToUsername.getText().trim();
        String subject = txtSubject.getText().trim();
        String body = txtBody.getText().trim();

        if (toUser.isEmpty() || subject.isEmpty() || body.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Lütfen tüm alanları doldurun.");
            return;
        }

        String findUserSql = "SELECT user_id FROM user WHERE username = ? LIMIT 1";
        String insertSql = "INSERT INTO message (sender_user_id, receiver_user_id, subject, body, sent_at, is_read, is_deleted_by_sender, is_deleted_by_receiver) VALUES (?, ?, ?, ?, NOW(), 0, 0, 0)";

        try (Connection conn = DBConnection.getConnection()) {
            Integer receiverId = null;
            try (PreparedStatement ps = conn.prepareStatement(findUserSql)) {
                ps.setString(1, toUser);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) receiverId = rs.getInt("user_id");
                }
            }

            if (receiverId == null) {
                JOptionPane.showMessageDialog(this, "Kullanıcı bulunamadı.");
                return;
            }

            try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                ps.setInt(1, session.getUserId());
                ps.setInt(2, receiverId);
                ps.setString(3, subject);
                ps.setString(4, body);
                ps.executeUpdate();
            }

            txtToUsername.setText("");
            txtSubject.setText("");
            txtBody.setText("");
            loadMessages();
            JOptionPane.showMessageDialog(this, "Mesaj gönderildi.");

        } catch (SQLException ex) {
            ex.printStackTrace();
        }
    }
}