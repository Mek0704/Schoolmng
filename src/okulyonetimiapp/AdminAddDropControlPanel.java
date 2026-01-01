package okulyonetimiapp;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JOptionPane;
import javax.swing.JComboBox;

public class AdminAddDropControlPanel extends JPanel {

    private JLabel lblTerm;
    private JLabel lblStatus;

    public AdminAddDropControlPanel() {
        setLayout(new BorderLayout());
        setOpaque(false);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JLabel title = new JLabel("Add/Drop Control");
        title.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        title.setForeground(new Color(15, 23, 42));
        top.add(title, BorderLayout.WEST);

        add(top, BorderLayout.NORTH);

        JPanel card = new JPanel(new BorderLayout(0, 10));
        card.setBackground(new Color(255, 255, 255, 230));
        card.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        lblTerm = new JLabel("-");
        lblTerm.setFont(new Font("Segoe UI", Font.PLAIN, 13));

        lblStatus = new JLabel("-");
        lblStatus.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 13));

        card.add(lblTerm, BorderLayout.NORTH);
        card.add(lblStatus, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        actions.setOpaque(false);

        JComboBox<Integer> cmbDays = new JComboBox<>(new Integer[]{3, 7, 14, 30});
        JButton btnOpen = new JButton("Open");
        JButton btnClose = new JButton("Close");
        JButton btnRefresh = new JButton("Refresh");

        actions.add(new JLabel("Days:"));
        actions.add(cmbDays);
        actions.add(btnOpen);
        actions.add(btnClose);
        actions.add(btnRefresh);

        card.add(actions, BorderLayout.SOUTH);

        add(card, BorderLayout.CENTER);

        // events
        btnRefresh.addActionListener(e -> refresh());

        btnOpen.addActionListener(e -> {
            Integer termId = TermService.getCurrentTermId();
            if (termId == null) {
                JOptionPane.showMessageDialog(this, "Current term bulunamadı.", "Hata", JOptionPane.ERROR_MESSAGE);
                return;
            }
            int days = (Integer) cmbDays.getSelectedItem();
            boolean ok = TermService.openAddDrop(termId, days);
            if (ok) refresh();
            else JOptionPane.showMessageDialog(this, "Açma işlemi başarısız.", "Hata", JOptionPane.ERROR_MESSAGE);
        });

        btnClose.addActionListener(e -> {
            Integer termId = TermService.getCurrentTermId();
            if (termId == null) {
                JOptionPane.showMessageDialog(this, "Current term bulunamadı.", "Hata", JOptionPane.ERROR_MESSAGE);
                return;
            }
            boolean ok = TermService.closeAddDrop(termId);
            if (ok) refresh();
            else JOptionPane.showMessageDialog(this, "Kapatma işlemi başarısız.", "Hata", JOptionPane.ERROR_MESSAGE);
        });

        refresh();
    }

    private void refresh() {
        Integer termId = TermService.getCurrentTermId();
        if (termId == null) {
            lblTerm.setText("Current term: (bulunamadı)");
            lblStatus.setText("Status: -");
            return;
        }

        boolean open = TermService.isAddDropOpen(termId);
        lblTerm.setText("Current term_id: " + termId);
        lblStatus.setText("Add/Drop Status: " + (open ? "OPEN" : "CLOSED"));
        lblStatus.setForeground(open ? new Color(16, 185, 129) : new Color(239, 68, 68));
    }
}
