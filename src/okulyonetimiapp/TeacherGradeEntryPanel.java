package okulyonetimiapp;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.TableModelEvent;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import java.awt.*;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class TeacherGradeEntryPanel extends JPanel {

    private final UserSession session;
    private JComboBox<SectionItem> cmbSection;
    private JTable table;
    private DefaultTableModel tableModel;
    private JButton btnSave;

    // Letter seçenekleri (boş = unset)
    private static final String[] LETTERS = {"", "AA", "BA", "BB", "CB", "CC", "DC", "DD", "FF"};

    // Weight UI (DB'ye yazmıyoruz)
    private JSpinner spWmid, spWfin, spWother;
    private JLabel lblWeightInfo;

    // Son geçerli weight set'i (toplam=100)
    private int lastMid = 30, lastFin = 50, lastOther = 20;

    // Model column indices
    private static final int COL_STU_NO = 0;
    private static final int COL_NAME   = 1;
    private static final int COL_MID    = 2;
    private static final int COL_FIN    = 3;
    private static final int COL_OTHER  = 4;
    private static final int COL_TOTAL  = 5; // computed (read-only)
    private static final int COL_LETTER = 6;
    private static final int COL_GPAW   = 7; // read-only
    private static final int COL_ENRID  = 8; // hidden

    private boolean internalUpdate = false;

    public TeacherGradeEntryPanel(UserSession session) {
        this.session = session;
        initUI();
        loadSections();
    }

    private void initUI() {
        setLayout(new BorderLayout());
        setOpaque(false);

        // Header
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(new EmptyBorder(4, 2, 6, 2));

        JLabel lblTitle = new JLabel("Grade Entry");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        lblTitle.setForeground(new Color(15, 23, 42));

        JLabel lblUser = new JLabel(session.getUsername() + "  •  " + session.getRole());
        lblUser.setHorizontalAlignment(SwingConstants.RIGHT);
        lblUser.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblUser.setForeground(new Color(107, 114, 128));

        top.add(lblTitle, BorderLayout.WEST);
        top.add(lblUser, BorderLayout.EAST);

        // Filter bar
        JPanel filter = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        filter.setOpaque(false);
        filter.setBorder(new EmptyBorder(0, 6, 8, 6));

        filter.add(new JLabel("Section:"));
        cmbSection = new JComboBox<>();
        cmbSection.setPreferredSize(new Dimension(320, 26));
        cmbSection.addActionListener(e -> loadGradesForSelectedSection());
        filter.add(cmbSection);

        filter.add(Box.createHorizontalStrut(12));
        filter.add(new JLabel("Weights (must sum 100):"));

        spWmid   = weightSpinner(lastMid);
        spWfin   = weightSpinner(lastFin);
        spWother = weightSpinner(lastOther);

        filter.add(new JLabel("Mid"));
        filter.add(spWmid);
        filter.add(new JLabel("Final"));
        filter.add(spWfin);
        filter.add(new JLabel("Other"));
        filter.add(spWother);

        lblWeightInfo = new JLabel();
        lblWeightInfo.setForeground(new Color(107, 114, 128));
        filter.add(lblWeightInfo);

        btnSave = new JButton("Save Grades");
        btnSave.addActionListener(e -> saveGrades());
        filter.add(btnSave);

        // Weight change listeners (sum=100 enforced)
        spWmid.addChangeListener(e -> onWeightChanged(spWmid));
        spWfin.addChangeListener(e -> onWeightChanged(spWfin));
        spWother.addChangeListener(e -> onWeightChanged(spWother));
        refreshWeightUIState(); // initial

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(top, BorderLayout.NORTH);
        header.add(filter, BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);

        // Table model
        tableModel = new DefaultTableModel(
                new Object[]{
                        "Student No", "Name",
                        "Midterm", "Final", "Other",
                        "Total(0-100)",
                        "Letter", "GPA Weight",
                        "EnrollmentId" // hidden
                }, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                // Editable: Midterm/Final/Other + Letter
                return (column >= COL_MID && column <= COL_OTHER) || (column == COL_LETTER);
            }

            @Override
            public Class<?> getColumnClass(int columnIndex) {
                // render/sort tutarlılığı için
                return switch (columnIndex) {
                    case COL_MID, COL_FIN, COL_OTHER, COL_TOTAL, COL_GPAW -> Double.class;
                    default -> String.class;
                };
            }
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

        // EnrollmentId hide
        TableColumn hiddenCol = table.getColumnModel().getColumn(COL_ENRID);
        table.getColumnModel().removeColumn(hiddenCol);

        // Center align numeric + letter columns
        DefaultTableCellRenderer center = new DefaultTableCellRenderer();
        center.setHorizontalAlignment(SwingConstants.CENTER);
        for (int c : new int[]{COL_MID, COL_FIN, COL_OTHER, COL_TOTAL, COL_LETTER, COL_GPAW}) {
            table.getColumnModel().getColumn(c).setCellRenderer(center);
        }

        // Numeric editors (0-100)
        BoundedNumberEditor gradeEditor = new BoundedNumberEditor(0, 100);
        table.getColumnModel().getColumn(COL_MID).setCellEditor(gradeEditor);
        table.getColumnModel().getColumn(COL_FIN).setCellEditor(gradeEditor);
        table.getColumnModel().getColumn(COL_OTHER).setCellEditor(gradeEditor);

        // Letter editor
        JComboBox<String> cmbLetter = new JComboBox<>(LETTERS);
        cmbLetter.setEditable(false);
        table.getColumnModel().getColumn(COL_LETTER).setCellEditor(new DefaultCellEditor(cmbLetter));

        // Listener: grade değişince total, letter değişince gpa
        tableModel.addTableModelListener(e -> {
            if (internalUpdate) return;
            if (e.getType() != TableModelEvent.UPDATE) return;

            int row = e.getFirstRow();
            int col = e.getColumn();
            if (row < 0 || col < 0) return;

            if (col >= COL_MID && col <= COL_OTHER) {
                recomputeRowTotal(row);
            } else if (col == COL_LETTER) {
                recomputeRowGpaWeight(row);
            }
        });

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        // “Saçma buton” diye görünen corner’ı kapat (sağ üst köşe)
        JPanel corner = new JPanel();
        corner.setOpaque(true);
        corner.setBackground(table.getTableHeader().getBackground());
        scroll.setCorner(JScrollPane.UPPER_RIGHT_CORNER, corner);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(new Color(255, 255, 255, 230));
        wrapper.setBorder(new EmptyBorder(10, 14, 10, 14));
        wrapper.add(scroll, BorderLayout.CENTER);

        JPanel bg = new JPanel(new BorderLayout());
        bg.setOpaque(false);
        bg.add(wrapper, BorderLayout.CENTER);
        add(bg, BorderLayout.CENTER);
    }

    private JSpinner weightSpinner(int def) {
        SpinnerNumberModel model = new SpinnerNumberModel(def, 0, 100, 5);
        JSpinner sp = new JSpinner(model);
        sp.setPreferredSize(new Dimension(60, 26));
        return sp;
    }

    private int wMid()   { return ((Number) spWmid.getValue()).intValue(); }
    private int wFin()   { return ((Number) spWfin.getValue()).intValue(); }
    private int wOther() { return ((Number) spWother.getValue()).intValue(); }

    private void onWeightChanged(JSpinner source) {
        if (internalUpdate) return;

        // Çok kritik: ağırlıkla oynarken hücre edit’i açık kalmasın (yoksa total bozulur)
        stopEditingIfNeeded();

        int mid = wMid();
        int fin = wFin();
        int oth = wOther();
        int sum = mid + fin + oth;

        if (sum > 100) {
            // 120 gibi durum: engelle → son geçerli set’e geri dön
            Toolkit.getDefaultToolkit().beep();
            internalUpdate = true;
            spWmid.setValue(lastMid);
            spWfin.setValue(lastFin);
            spWother.setValue(lastOther);
            internalUpdate = false;

            lblWeightInfo.setText("Sum cannot exceed 100. Reverted to last valid weights.");
            btnSave.setEnabled(false);
            clearAllTotals();
            return;
        }

        if (sum == 100) {
            // geçerli set’i kaydet
            lastMid = mid; lastFin = fin; lastOther = oth;
            lblWeightInfo.setText("OK (sum=100). Total is calculated as weighted average.");
            btnSave.setEnabled(true);
            recomputeAllTotals();
        } else {
            // 90 gibi durum: uyar + Save kapalı + total hesaplama yok
            lblWeightInfo.setText("Warning: sum must be 100 (current sum=" + sum + ").");
            btnSave.setEnabled(false);
            clearAllTotals();
        }
    }

    private void refreshWeightUIState() {
        internalUpdate = true;
        spWmid.setValue(lastMid);
        spWfin.setValue(lastFin);
        spWother.setValue(lastOther);
        internalUpdate = false;
        lblWeightInfo.setText("OK (sum=100). Total is calculated as weighted average.");
        btnSave.setEnabled(true);
    }

    private void clearAllTotals() {
        internalUpdate = true;
        for (int i = 0; i < tableModel.getRowCount(); i++) {
            tableModel.setValueAt(null, i, COL_TOTAL);
        }
        internalUpdate = false;
    }

    private void loadSections() {
        cmbSection.removeAllItems();

        String sql = """
                SELECT
                    sec.section_id,
                    CONCAT(c.code, ' ', sec.section_code, ' - ', t.year, ' ', t.term_name) AS label
                FROM teacher te
                JOIN section sec ON sec.teacher_id = te.teacher_id
                JOIN course c ON sec.course_id = c.course_id
                JOIN term t ON sec.term_id = t.term_id
                WHERE te.user_id = ?
                ORDER BY t.year DESC, t.term_name DESC, c.code, sec.section_code
                """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, session.getUserId());
            try (ResultSet rs = ps.executeQuery()) {
                boolean has = false;
                while (rs.next()) {
                    has = true;
                    cmbSection.addItem(new SectionItem(rs.getInt("section_id"), rs.getString("label")));
                }
                if (!has) {
                    cmbSection.addItem(new SectionItem(null, "No sections assigned"));
                    cmbSection.setEnabled(false);
                    btnSave.setEnabled(false);
                } else {
                    cmbSection.setEnabled(true);
                    btnSave.setEnabled(true);
                    cmbSection.setSelectedIndex(0);
                    loadGradesForSelectedSection();
                }
            }

        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this,
                    "Sections yüklenirken hata oluştu:\n" + ex.getMessage(),
                    "Veritabanı Hatası", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void loadGradesForSelectedSection() {
        stopEditingIfNeeded();
        tableModel.setRowCount(0);

        SectionItem item = (SectionItem) cmbSection.getSelectedItem();
        if (item == null || item.id == null) return;

        String sql = """
                SELECT
                    e.enrollment_id,
                    s.student_no,
                    CONCAT(s.first_name, ' ', s.last_name) AS full_name,
                    e.midterm_grade,
                    e.final_grade,
                    e.other_grade,
                    e.letter_grade,
                    e.gpa_weight
                FROM enrollment e
                JOIN student s ON e.student_id = s.student_id
                WHERE e.section_id = ?
                  AND e.status <> 'dropped'
                ORDER BY s.student_no
                """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, item.id);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String letter = rs.getString("letter_grade");
                    Double gpaW = (letter != null && !letter.isBlank())
                            ? gpaWeightOf(letter.trim().toUpperCase())
                            : null;

                    Object mid = rs.getObject("midterm_grade");
                    Object fin = rs.getObject("final_grade");
                    Object oth = rs.getObject("other_grade");

                    Double total = computeTotal(mid, fin, oth);

                    tableModel.addRow(new Object[]{
                            rs.getString("student_no"),
                            rs.getString("full_name"),
                            asDoubleOrNull(mid),
                            asDoubleOrNull(fin),
                            asDoubleOrNull(oth),
                            total,
                            letter,
                            gpaW,
                            rs.getInt("enrollment_id")
                    });
                }
            }

        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this,
                    "Grades yüklenirken hata oluştu:\n" + ex.getMessage(),
                    "Veritabanı Hatası", JOptionPane.ERROR_MESSAGE);
        }
    }

    private Double computeTotal(Object midObj, Object finObj, Object othObj) {
        // sadece sum=100 iken hesapla
        int sum = wMid() + wFin() + wOther();
        if (sum != 100) return null;

        Double mid = parseNullableDouble(midObj);
        Double fin = parseNullableDouble(finObj);
        Double oth = parseNullableDouble(othObj);

        // “Eksik olmasın”: burada weight>0 olduğundan hepsi zorunlu gibi davranırız
        if (mid == null || fin == null || oth == null) return null;

        // yüzde ağırlık (percent)
        double total = mid * (wMid() / 100.0)
                     + fin * (wFin() / 100.0)
                     + oth * (wOther() / 100.0);

        total = Math.round(total * 100.0) / 100.0;
        return total;
    }

    private void recomputeAllTotals() {
        stopEditingIfNeeded();
        if (internalUpdate) return;
        internalUpdate = true;
        for (int i = 0; i < tableModel.getRowCount(); i++) {
            tableModel.setValueAt(
                    computeTotal(tableModel.getValueAt(i, COL_MID),
                            tableModel.getValueAt(i, COL_FIN),
                            tableModel.getValueAt(i, COL_OTHER)),
                    i, COL_TOTAL
            );
        }
        internalUpdate = false;
    }

    private void recomputeRowTotal(int row) {
        // Total sadece sum=100 iken
        if (internalUpdate) return;
        internalUpdate = true;
        tableModel.setValueAt(
                computeTotal(tableModel.getValueAt(row, COL_MID),
                        tableModel.getValueAt(row, COL_FIN),
                        tableModel.getValueAt(row, COL_OTHER)),
                row, COL_TOTAL
        );
        internalUpdate = false;
    }

    private void recomputeRowGpaWeight(int row) {
        String letter = asTrimUpper(tableModel.getValueAt(row, COL_LETTER));
        internalUpdate = true;
        tableModel.setValueAt((letter == null) ? null : gpaWeightOf(letter), row, COL_GPAW);
        internalUpdate = false;
    }

    private void saveGrades() {
        stopEditingIfNeeded();

        // weights mutlaka 100 olmalı
        int sum = wMid() + wFin() + wOther();
        if (sum != 100) {
            JOptionPane.showMessageDialog(this,
                    "Weights sum must be 100. Current sum=" + sum,
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        // Validation: notlar 0-100 ve eksik olmayacak
        List<String> missing = new ArrayList<>();
        List<String> badRange = new ArrayList<>();

        int rowCount = tableModel.getRowCount();
        for (int i = 0; i < rowCount; i++) {
            String stuNo = Objects.toString(tableModel.getValueAt(i, COL_STU_NO), "?");

            Double mid = parseNullableDouble(tableModel.getValueAt(i, COL_MID));
            Double fin = parseNullableDouble(tableModel.getValueAt(i, COL_FIN));
            Double oth = parseNullableDouble(tableModel.getValueAt(i, COL_OTHER));

            if (mid == null) missing.add(stuNo + " (Midterm)");
            if (fin == null) missing.add(stuNo + " (Final)");
            if (oth == null) missing.add(stuNo + " (Other)");

            if (!inRange0_100(mid)) badRange.add(stuNo + " (Midterm)");
            if (!inRange0_100(fin)) badRange.add(stuNo + " (Final)");
            if (!inRange0_100(oth)) badRange.add(stuNo + " (Other)");
        }

        if (!badRange.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "0-100 aralığı dışında not var:\n" + String.join(", ", badRange),
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        if (!missing.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "Eksik not girişi var:\n" + String.join(", ", missing),
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        String sql = """
                UPDATE enrollment
                SET midterm_grade = ?,
                    final_grade   = ?,
                    other_grade   = ?,
                    letter_grade  = ?,
                    gpa_weight    = ?,
                    status        = CASE
                                      WHEN ? IS NOT NULL AND ? IS NOT NULL AND ? <> '' THEN 'completed'
                                      ELSE status
                                    END
                WHERE enrollment_id = ?
                  AND status <> 'dropped'
                """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            conn.setAutoCommit(false);

            for (int i = 0; i < rowCount; i++) {
                Integer enrollmentId = (Integer) tableModel.getValueAt(i, COL_ENRID);
                if (enrollmentId == null) continue;

                Double mid = parseNullableDouble(tableModel.getValueAt(i, COL_MID));
                Double fin = parseNullableDouble(tableModel.getValueAt(i, COL_FIN));
                Double oth = parseNullableDouble(tableModel.getValueAt(i, COL_OTHER));

                String letter = asTrimUpper(tableModel.getValueAt(i, COL_LETTER));

                Double gpa = null;
                String letterForDb = null;
                if (letter != null && !letter.isBlank()) {
                    gpa = gpaWeightOf(letter);
                    letterForDb = letter;
                }

                setNullableDouble(ps, 1, mid);
                setNullableDouble(ps, 2, fin);
                setNullableDouble(ps, 3, oth);

                if (letterForDb == null) ps.setNull(4, Types.VARCHAR); else ps.setString(4, letterForDb);
                setNullableDouble(ps, 5, gpa);

                setNullableDouble(ps, 6, fin);
                if (letterForDb == null) ps.setNull(7, Types.VARCHAR); else ps.setString(7, letterForDb);
                if (letterForDb == null) ps.setNull(8, Types.VARCHAR); else ps.setString(8, letterForDb);

                ps.setInt(9, enrollmentId);

                ps.addBatch();
            }

            ps.executeBatch();
            conn.commit();

            JOptionPane.showMessageDialog(this,
                    "Grades saved.",
                    "Info", JOptionPane.INFORMATION_MESSAGE);

            loadGradesForSelectedSection();

        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this,
                    "Notlar kaydedilirken hata oluştu:\n" + ex.getMessage(),
                    "Veritabanı Hatası", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void stopEditingIfNeeded() {
        if (table != null && table.isEditing()) {
            table.getCellEditor().stopCellEditing();
        }
    }

    private void setNullableDouble(PreparedStatement ps, int idx, Double v) throws SQLException {
        if (v == null) ps.setNull(idx, Types.DECIMAL);
        else ps.setDouble(idx, v);
    }

    private boolean inRange0_100(Double v) {
        if (v == null) return true;
        return v >= 0.0 && v <= 100.0;
    }

    private static String asTrimUpper(Object value) {
        if (value == null) return null;
        String s = value.toString().trim();
        if (s.isEmpty()) return null;
        return s.toUpperCase();
    }

    private static Double gpaWeightOf(String letterUpper) {
        return switch (letterUpper) {
            case "AA" -> 4.00;
            case "BA" -> 3.50;
            case "BB" -> 3.00;
            case "CB" -> 2.50;
            case "CC" -> 2.00;
            case "DC" -> 1.50;
            case "DD" -> 1.00;
            case "FF" -> 0.00;
            default -> throw new IllegalArgumentException("Invalid letter_grade: " + letterUpper);
        };
    }

    private Double parseNullableDouble(Object value) {
        if (value == null) return null;
        if (value instanceof Number) return ((Number) value).doubleValue();
        String s = value.toString().trim();
        if (s.isEmpty()) return null;
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private Double asDoubleOrNull(Object value) {
        return parseNullableDouble(value);
    }

    private static class SectionItem {
        final Integer id;
        final String label;

        SectionItem(Integer id, String label) {
            this.id = id;
            this.label = label;
        }

        @Override
        public String toString() { return label; }
    }

    /**
     * JTable cell editor: sadece 0..100 sayı.
     */
    private static class BoundedNumberEditor extends AbstractCellEditor implements javax.swing.table.TableCellEditor {
        private final JTextField field = new JTextField();
        private final int min, max;

        BoundedNumberEditor(int min, int max) {
            this.min = min;
            this.max = max;
            field.setHorizontalAlignment(SwingConstants.CENTER);
        }

        @Override
        public Object getCellEditorValue() {
            String s = field.getText().trim();
            if (s.isEmpty()) return null;
            return Double.parseDouble(s);
        }

        @Override
        public boolean stopCellEditing() {
            String s = field.getText().trim();
            if (s.isEmpty()) {
                return super.stopCellEditing();
            }
            try {
                double v = Double.parseDouble(s);
                if (v < min || v > max) {
                    Toolkit.getDefaultToolkit().beep();
                    return false;
                }
            } catch (NumberFormatException ex) {
                Toolkit.getDefaultToolkit().beep();
                return false;
            }
            return super.stopCellEditing();
        }

        @Override
        public Component getTableCellEditorComponent(JTable table, Object value, boolean isSelected, int row, int column) {
            field.setText(value == null ? "" : value.toString());
            return field;
        }
    }
}