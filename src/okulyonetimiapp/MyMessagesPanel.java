package okulyonetimiapp;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.ListSelectionEvent;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class MyMessagesPanel extends JPanel {

    private final UserSession session;

    private JTable table;
    private DefaultTableModel tableModel;
    private JTextArea txtBody;

    private Integer studentId;

    // Compose (in-panel)
    private JComboBox<SectionRecipient> cmbSection;
    private JTextField txtSubject;
    private JTextArea txtComposeBody;
    private JButton btnSend;
    private JButton btnClear;

    public MyMessagesPanel(UserSession session) {
        this.session = session;
        loadStudentId();
        initUI();
        loadSectionsForMessaging();
        loadMessages();
    }

    // session.userId -> student.student_id
    private void loadStudentId() {
        String sql = "SELECT student_id FROM student WHERE user_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, session.getUserId());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) studentId = rs.getInt("student_id");
            }

        } catch (SQLException e) {
            e.printStackTrace();
            studentId = null;
        }
    }

    private void initUI() {
        setLayout(new BorderLayout());
        setOpaque(false);

        // ===== Top bar =====
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(new EmptyBorder(4, 2, 10, 2));

        JLabel lblTitle = new JLabel("Messages");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        lblTitle.setForeground(new Color(15, 23, 42));

        JLabel lblUser = new JLabel(session.getUsername());
        lblUser.setHorizontalAlignment(SwingConstants.RIGHT);
        lblUser.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblUser.setForeground(new Color(107, 114, 128));

        JButton btnRefresh = new JButton("Refresh Inbox");
        btnRefresh.addActionListener(e -> loadMessages());

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        right.add(btnRefresh);
        right.add(lblUser);

        top.add(lblTitle, BorderLayout.WEST);
        top.add(right, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        // ===== Compose Card (GridBag ile butonlar görünür) =====
        JPanel composeInner = new JPanel(new GridBagLayout());
        composeInner.setOpaque(false);
        composeInner.setBorder(new EmptyBorder(8, 10, 8, 10));

        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(6, 6, 6, 6);
        gc.fill = GridBagConstraints.HORIZONTAL;

        // Row 0: Section + Subject
        gc.gridy = 0;

        gc.gridx = 0;
        gc.weightx = 0;
        composeInner.add(new JLabel("Section:"), gc);

        cmbSection = new JComboBox<>();
        cmbSection.setPreferredSize(new Dimension(520, 26)); // uzun label olsa bile
        gc.gridx = 1;
        gc.weightx = 1.0;
        composeInner.add(cmbSection, gc);

        gc.gridx = 2;
        gc.weightx = 0;
        composeInner.add(new JLabel("Subject:"), gc);

        txtSubject = new JTextField();
        txtSubject.setPreferredSize(new Dimension(240, 26));
        gc.gridx = 3;
        gc.weightx = 0.7;
        composeInner.add(txtSubject, gc);

        // Row 1: Body
        gc.gridy = 1;
        gc.gridx = 0;
        gc.weightx = 0;
        gc.anchor = GridBagConstraints.NORTHWEST;
        composeInner.add(new JLabel("Body:"), gc);

        txtComposeBody = new JTextArea(4, 30);
        txtComposeBody.setLineWrap(true);
        txtComposeBody.setWrapStyleWord(true);

        JScrollPane spCompose = new JScrollPane(txtComposeBody);
        spCompose.setPreferredSize(new Dimension(0, 110));

        gc.gridx = 1;
        gc.gridwidth = 3;
        gc.weightx = 1.0;
        gc.fill = GridBagConstraints.BOTH;
        composeInner.add(spCompose, gc);

        // Row 2: Buttons (sağda)
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);

        btnClear = new JButton("Clear");
        btnClear.addActionListener(e -> {
            txtSubject.setText("");
            txtComposeBody.setText("");
            txtSubject.requestFocus();
        });

        btnSend = new JButton("Send");
        btnSend.addActionListener(e -> sendToSelectedSectionTeacher());

        actions.add(btnClear);
        actions.add(btnSend);

        gc.gridy = 2;
        gc.gridx = 0;
        gc.gridwidth = 4;
        gc.weightx = 1.0;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.anchor = GridBagConstraints.EAST;
        composeInner.add(actions, gc);

        JPanel composeWrapper = new JPanel(new BorderLayout());
        composeWrapper.setBackground(new Color(255, 255, 255, 230));
        composeWrapper.setBorder(new EmptyBorder(10, 14, 10, 14));
        composeWrapper.add(composeInner, BorderLayout.CENTER);

        // ===== Inbox Table =====
        tableModel = new DefaultTableModel(
                new Object[]{"Id", "From", "Subject", "Sent At", "Read", "Body"}, 0
        ) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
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

        hideColumn(0); // Id
        hideColumn(5); // Body

        JScrollPane scrollTable = new JScrollPane(table);
        scrollTable.setBorder(BorderFactory.createEmptyBorder());

        // Body preview
        txtBody = new JTextArea();
        txtBody.setEditable(false);
        txtBody.setLineWrap(true);
        txtBody.setWrapStyleWord(true);
        txtBody.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        txtBody.setBorder(new EmptyBorder(8, 8, 8, 8));

        JScrollPane scrollBody = new JScrollPane(txtBody);
        scrollBody.setPreferredSize(new Dimension(0, 140));

        JPanel inboxWrapper = new JPanel(new BorderLayout(0, 8));
        inboxWrapper.setBackground(new Color(255, 255, 255, 230));
        inboxWrapper.setBorder(new EmptyBorder(10, 14, 10, 14));
        inboxWrapper.add(scrollTable, BorderLayout.CENTER);
        inboxWrapper.add(scrollBody, BorderLayout.SOUTH);

        // ===== Main content =====
        JPanel content = new JPanel(new BorderLayout(0, 12));
        content.setOpaque(false);
        content.add(composeWrapper, BorderLayout.NORTH);
        content.add(inboxWrapper, BorderLayout.CENTER);

        add(content, BorderLayout.CENTER);

        // Row selection -> show body + mark read
        table.getSelectionModel().addListSelectionListener((ListSelectionEvent e) -> {
            if (e.getValueIsAdjusting()) return;

            int row = table.getSelectedRow();
            if (row < 0) return;

            Object idObj = tableModel.getValueAt(row, 0);
            if (!(idObj instanceof Integer)) return;

            int messageId = (int) idObj;
            if (messageId <= 0) return; // placeholder guard

            String body = (String) tableModel.getValueAt(row, 5);
            txtBody.setText(body != null ? body : "");

            String readLabel = (String) tableModel.getValueAt(row, 4);
            if ("No".equalsIgnoreCase(readLabel)) {
                markAsRead(messageId);
                tableModel.setValueAt("Yes", row, 4);
            }
        });

        // Student kaydı yoksa compose disable
        if (studentId == null) {
            cmbSection.setEnabled(false);
            txtSubject.setEnabled(false);
            txtComposeBody.setEnabled(false);
            btnSend.setEnabled(false);
            btnClear.setEnabled(false);
        }
    }

    private void hideColumn(int index) {
        table.getColumnModel().getColumn(index).setMinWidth(0);
        table.getColumnModel().getColumn(index).setMaxWidth(0);
        table.getColumnModel().getColumn(index).setPreferredWidth(0);
    }

    // ===================== LOAD INBOX =====================
    private void loadMessages() {
        tableModel.setRowCount(0);
        txtBody.setText("");

        String sql = """
                SELECT
                    m.message_id,
                    u.username AS sender_username,
                    m.subject,
                    m.body,
                    m.sent_at,
                    m.is_read
                FROM message m
                JOIN `user` u ON m.sender_user_id = u.user_id
                WHERE m.receiver_user_id = ?
                  AND m.is_deleted_by_receiver = 0
                ORDER BY m.sent_at DESC
                """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, session.getUserId());

            try (ResultSet rs = ps.executeQuery()) {
                boolean hasRow = false;

                while (rs.next()) {
                    hasRow = true;

                    int id         = rs.getInt("message_id");
                    String from    = rs.getString("sender_username");
                    String subject = rs.getString("subject");
                    String sentAt  = rs.getString("sent_at");
                    int isReadInt  = rs.getInt("is_read");
                    String body    = rs.getString("body");

                    String readLabel = (isReadInt == 1) ? "Yes" : "No";

                    tableModel.addRow(new Object[]{
                            id, from, subject, sentAt, readLabel, body
                    });
                }

                if (!hasRow) {
                    tableModel.addRow(new Object[]{0, "-", "No messages", "-", "-", ""});
                }
            }

        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(
                    this,
                    "Messages yüklenirken hata oluştu:\n" + ex.getMessage(),
                    "Veritabanı Hatası",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void markAsRead(int messageId) {
        String sql = "UPDATE message SET is_read = 1 WHERE message_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, messageId);
            ps.executeUpdate();

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // ===================== SECTION -> TEACHER COMPOSE =====================

    private static class SectionRecipient {
        final Integer sectionId;
        final int teacherUserId;
        final String label;

        SectionRecipient(Integer sectionId, int teacherUserId, String label) {
            this.sectionId = sectionId;
            this.teacherUserId = teacherUserId;
            this.label = label;
        }

        @Override
        public String toString() { return label; }
    }

    private void loadSectionsForMessaging() {
        cmbSection.removeAllItems();
        cmbSection.addItem(new SectionRecipient(null, -1, "Select a section..."));

        if (studentId == null) return;

        List<SectionRecipient> list = loadMySectionTeachers();
        for (SectionRecipient sr : list) cmbSection.addItem(sr);
    }

    private List<SectionRecipient> loadMySectionTeachers() {
        List<SectionRecipient> list = new ArrayList<>();

        String sql = """
            SELECT DISTINCT
                   sec.section_id,
                   tu.user_id AS teacher_user_id,
                   CONCAT(
                       c.code, ' ', sec.section_code,
                       ' - ', t.year, ' ', t.term_name,
                       ' • ', te.first_name, ' ', te.last_name,
                       ' (', tu.username, ')'
                   ) AS label
            FROM enrollment e
            JOIN section sec ON e.section_id = sec.section_id
            JOIN course  c   ON sec.course_id = c.course_id
            JOIN term    t   ON sec.term_id = t.term_id
            JOIN teacher te  ON sec.teacher_id = te.teacher_id
            JOIN `user` tu   ON te.user_id = tu.user_id
            WHERE e.student_id = ?
              AND e.status IN ('active','pending')
            ORDER BY t.year DESC, t.term_name DESC, c.code, sec.section_code
        """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, studentId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Integer sectionId = rs.getInt("section_id");
                    int teacherUid = rs.getInt("teacher_user_id");
                    String label = rs.getString("label");
                    list.add(new SectionRecipient(sectionId, teacherUid, label));
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return list;
    }

    private void sendToSelectedSectionTeacher() {
        if (studentId == null) {
            JOptionPane.showMessageDialog(this, "Student kaydı bulunamadı. Mesaj gönderemezsin.");
            return;
        }

        SectionRecipient sr = (SectionRecipient) cmbSection.getSelectedItem();
        if (sr == null || sr.sectionId == null || sr.teacherUserId <= 0) {
            JOptionPane.showMessageDialog(this, "Lütfen bir section seç. Mesaj sadece o section öğretmenine gider.");
            return;
        }

        String subject = txtSubject.getText().trim();
        String body = txtComposeBody.getText().trim();

        if (subject.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Subject boş olamaz.");
            return;
        }
        if (body.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Body boş olamaz.");
            return;
        }

        String sql = """
            INSERT INTO message
                (sender_user_id, receiver_user_id, subject, body, sent_at, is_read, is_deleted_by_sender, is_deleted_by_receiver)
            VALUES
                (?, ?, ?, ?, NOW(), 0, 0, 0)
        """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, session.getUserId());
            ps.setInt(2, sr.teacherUserId);
            ps.setString(3, subject);
            ps.setString(4, body);

            ps.executeUpdate();

            JOptionPane.showMessageDialog(this, "Message sent.");
            txtSubject.setText("");
            txtComposeBody.setText("");
            txtSubject.requestFocus();

        } catch (SQLException e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(
                    this,
                    "Mesaj gönderilirken hata oluştu:\n" + e.getMessage(),
                    "Veritabanı Hatası",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }
}
