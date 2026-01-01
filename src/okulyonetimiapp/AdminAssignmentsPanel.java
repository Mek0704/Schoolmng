package okulyonetimiapp;

import javax.swing.*;
import javax.swing.event.ListSelectionEvent;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import java.sql.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class AdminAssignmentsPanel extends JPanel {

    private DefaultTableModel tableModel;
    private JTable table;

    private JLabel lblSummary;
    private JTextField txtSearch;

    // ADD yok
    private JButton btnEdit, btnDelete, btnRefresh;

    // Table name candidates (DB'de hangisi varsa onu otomatik bulur)
    private static final String[] ASSIGN_TABLES = {"assignment", "assignments", "homework"};
    private static final String[] SUBMISSION_TABLES = {"assignment_submission", "assignment_submissions", "submission", "submissions"};

    // related tables (opsiyonel)
    private static final String T_SECTION = "section";
    private static final String T_COURSE  = "course";
    private static final String T_TERM    = "term";

    public AdminAssignmentsPanel() {
        initUI();
        loadAssignments(null);
    }

    private void initUI() {
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(0, 2, 6, 2));

        JLabel lblTitle = new JLabel("Assignments");
        lblTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
        lblTitle.setForeground(new Color(15, 23, 42));

        lblSummary = new JLabel(" ");
        lblSummary.setHorizontalAlignment(SwingConstants.RIGHT);
        lblSummary.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblSummary.setForeground(new Color(107, 114, 128));

        top.add(lblTitle, BorderLayout.WEST);
        top.add(lblSummary, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        String[] cols = {
                "assignment_id",
                "Course Code", "Course Name", "Section", "Term",
                "Title", "Due", "Status", "Submissions"
        };
        tableModel = new DefaultTableModel(cols, 0);

        table = new JTable(tableModel) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        styleTable(table);
        hideColumn(0);

        DefaultTableCellRenderer center = new DefaultTableCellRenderer();
        center.setHorizontalAlignment(SwingConstants.CENTER);
        setRenderer("Due", center);
        setRenderer("Status", center);
        setRenderer("Submissions", center);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        JPanel wrapper = new DashboardFrame.RoundedPanel(18);
        wrapper.setLayout(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.setBackground(new Color(255, 255, 255, 230));
        wrapper.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);

        JLabel lblTableTitle = new JLabel("Assignments List");
        lblTableTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 15));
        lblTableTitle.setForeground(new Color(15, 23, 42));
        header.add(lblTableTitle, BorderLayout.WEST);

        JPanel right = new JPanel();
        right.setOpaque(false);

        txtSearch = new JTextField(18);
        txtSearch.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        txtSearch.setToolTipText("Search: title/desc/course/section/term");
        txtSearch.addActionListener(e -> loadAssignments(txtSearch.getText()));

        JButton btnSearch = new JButton("Search");
        btnSearch.addActionListener(e -> loadAssignments(txtSearch.getText()));

        // ADD kaldırıldı
        btnEdit = new JButton("Edit");
        btnDelete = new JButton("Delete");
        btnRefresh = new JButton("Refresh");

        btnEdit.addActionListener(this::onEdit);
        btnDelete.addActionListener(this::onDelete);
        btnRefresh.addActionListener(e -> { txtSearch.setText(""); loadAssignments(null); });

        btnEdit.setEnabled(false);
        btnDelete.setEnabled(false);

        right.add(txtSearch);
        right.add(btnSearch);
        right.add(btnEdit);
        right.add(btnDelete);
        right.add(btnRefresh);

        header.add(right, BorderLayout.EAST);

        wrapper.add(header, BorderLayout.NORTH);
        wrapper.add(scroll, BorderLayout.CENTER);

        add(wrapper, BorderLayout.CENTER);

        table.getSelectionModel().addListSelectionListener(this::onSelectionChanged);

        // Çift tıkla edit (UX daha iyi)
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && table.getSelectedRow() >= 0) {
                    onEdit(new ActionEvent(table, ActionEvent.ACTION_PERFORMED, "dblclick"));
                }
            }
        });
    }

    private void loadAssignments(String keyword) {
        tableModel.setRowCount(0);

        int total = 0;
        int totalSubs = 0;

        try (Connection conn = DBConnection.getConnection()) {

            String tAssign = resolveExistingTable(conn, ASSIGN_TABLES);
            if (tAssign == null) throw new SQLException("No assignment table found. Tried: assignment/assignments/homework");

            // assignment columns
            Map<String, ColInfo> aCols = getColumns(conn, tAssign);
            ColInfo aId     = pick(aCols, "assignment_id", "homework_id", "id");
            ColInfo aSecFk  = pick(aCols, "section_id", "sec_id", "class_section_id");
            ColInfo aTitle  = pick(aCols, "title", "name", "subject");
            ColInfo aDesc   = pick(aCols, "description", "details", "content", "body", "text");
            ColInfo aDue    = pick(aCols, "due_date", "due_at", "deadline", "due");
            ColInfo aStatus = pick(aCols, "status", "is_active", "active", "state");
            if (aId == null) throw new SQLException("No PK column found in table: " + tAssign);

            // optional joins
            boolean hasSection = tableExists(conn, T_SECTION) && aSecFk != null;
            Map<String, ColInfo> sCols = hasSection ? getColumns(conn, T_SECTION) : null;
            ColInfo sId   = hasSection ? pick(sCols, "section_id", "id") : null;
            ColInfo sCode = hasSection ? pick(sCols, "section_code", "code", "name") : null;
            ColInfo sCourseFk = hasSection ? pick(sCols, "course_id") : null;
            ColInfo sTermFk   = hasSection ? pick(sCols, "term_id") : null;

            boolean hasCourse = hasSection && sCourseFk != null && tableExists(conn, T_COURSE);
            Map<String, ColInfo> cCols = hasCourse ? getColumns(conn, T_COURSE) : null;
            ColInfo cId   = hasCourse ? pick(cCols, "course_id", "id") : null;
            ColInfo cCode = hasCourse ? pick(cCols, "code", "course_code") : null;
            ColInfo cNameTr = hasCourse ? pick(cCols, "name_tr") : null;
            ColInfo cNameEn = hasCourse ? pick(cCols, "name_en") : null;
            ColInfo cName = hasCourse ? pick(cCols, "name", "course_name") : null;

            boolean hasTerm = hasSection && sTermFk != null && tableExists(conn, T_TERM);
            Map<String, ColInfo> tCols = hasTerm ? getColumns(conn, T_TERM) : null;
            ColInfo tId   = hasTerm ? pick(tCols, "term_id", "id") : null;
            ColInfo tYear = hasTerm ? pick(tCols, "year") : null;
            ColInfo tName = hasTerm ? pick(tCols, "term_name", "name") : null;

            // submissions (optional) via correlated subquery
            String tSub = resolveExistingTable(conn, SUBMISSION_TABLES);
            boolean hasSub = (tSub != null);
            Map<String, ColInfo> subCols = hasSub ? getColumns(conn, tSub) : null;
            ColInfo subFk = hasSub ? pick(subCols, "assignment_id", "homework_id", "task_id") : null;

            String courseCodeExpr = "''";
            String courseNameExpr = "''";
            String sectionExpr = "''";
            String termExpr = "''";

            String join = "";

            if (hasSection && sId != null) {
                join += " LEFT JOIN " + q(T_SECTION) + " sec ON a." + q(aSecFk.name) + " = sec." + q(sId.name) + " ";

                if (sCode != null) sectionExpr = "sec." + q(sCode.name);
                else sectionExpr = "CONCAT('Section#', sec." + q(sId.name) + ")";

                if (hasCourse && cId != null) {
                    join += " LEFT JOIN " + q(T_COURSE) + " c ON sec." + q(sCourseFk.name) + " = c." + q(cId.name) + " ";
                    if (cCode != null) courseCodeExpr = "c." + q(cCode.name);

                    if (cNameEn != null && cNameTr != null) courseNameExpr = "COALESCE(c." + q(cNameEn.name) + ", c." + q(cNameTr.name) + ")";
                    else if (cNameEn != null) courseNameExpr = "c." + q(cNameEn.name);
                    else if (cNameTr != null) courseNameExpr = "c." + q(cNameTr.name);
                    else if (cName != null) courseNameExpr = "c." + q(cName.name);
                }

                if (hasTerm && tId != null) {
                    join += " LEFT JOIN " + q(T_TERM) + " trm ON sec." + q(sTermFk.name) + " = trm." + q(tId.name) + " ";
                    if (tYear != null && tName != null) termExpr = "CONCAT(trm." + q(tYear.name) + ", ' ', trm." + q(tName.name) + ")";
                    else if (tName != null) termExpr = "trm." + q(tName.name);
                    else if (tYear != null) termExpr = "trm." + q(tYear.name);
                }
            }

            String titleExpr = (aTitle != null) ? "a." + q(aTitle.name) : "''";
            String dueExpr = (aDue != null) ? "a." + q(aDue.name) : "NULL";
            String statusExpr = (aStatus != null) ? "a." + q(aStatus.name) : "NULL";

            String subsExpr = "0";
            if (hasSub && subFk != null) {
                subsExpr = "(SELECT COUNT(*) FROM " + q(tSub) + " sm WHERE sm." + q(subFk.name) + " = a." + q(aId.name) + ")";
            }

            boolean hasKey = keyword != null && !keyword.trim().isEmpty();
            java.util.List<String> where = new ArrayList<>();

            if (hasKey) {
                if (aTitle != null) where.add("a." + q(aTitle.name) + " LIKE ?");
                if (aDesc != null) where.add("a." + q(aDesc.name) + " LIKE ?");
                if (hasCourse && cCode != null) where.add("c." + q(cCode.name) + " LIKE ?");
                if (hasCourse) {
                    if (cNameEn != null) where.add("c." + q(cNameEn.name) + " LIKE ?");
                    if (cNameTr != null) where.add("c." + q(cNameTr.name) + " LIKE ?");
                    if (cName != null) where.add("c." + q(cName.name) + " LIKE ?");
                }
                if (hasSection && sCode != null) where.add("sec." + q(sCode.name) + " LIKE ?");
                if (hasTerm && tName != null) where.add("trm." + q(tName.name) + " LIKE ?");
            }

            String sql =
                    "SELECT " +
                            "a." + q(aId.name) + " AS assignment_id, " +
                            courseCodeExpr + " AS course_code, " +
                            courseNameExpr + " AS course_name, " +
                            sectionExpr + " AS section_text, " +
                            termExpr + " AS term_text, " +
                            titleExpr + " AS title_text, " +
                            dueExpr + " AS due_val, " +
                            statusExpr + " AS status_val, " +
                            subsExpr + " AS sub_count " +
                    "FROM " + q(tAssign) + " a " +
                    join +
                    (hasKey && !where.isEmpty() ? " WHERE " + String.join(" OR ", where) : "") +
                    " ORDER BY a." + q(aId.name) + " DESC";

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                if (hasKey && !where.isEmpty()) {
                    String k = "%" + keyword.trim() + "%";
                    int idx = 1;
                    if (aTitle != null) ps.setString(idx++, k);
                    if (aDesc != null) ps.setString(idx++, k);
                    if (hasCourse && cCode != null) ps.setString(idx++, k);
                    if (hasCourse) {
                        if (cNameEn != null) ps.setString(idx++, k);
                        if (cNameTr != null) ps.setString(idx++, k);
                        if (cName != null) ps.setString(idx++, k);
                    }
                    if (hasSection && sCode != null) ps.setString(idx++, k);
                    if (hasTerm && tName != null) ps.setString(idx++, k);
                }

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        total++;

                        int id = rs.getInt("assignment_id");
                        String cc = safe(rs.getString("course_code"));
                        String cn = safe(rs.getString("course_name"));
                        String sec = safe(rs.getString("section_text"));
                        String term = safe(rs.getString("term_text"));
                        String title = safe(rs.getString("title_text"));

                        Object dueObj = rs.getObject("due_val");
                        String due = dueObj == null ? "-" : String.valueOf(dueObj);

                        Object stObj = rs.getObject("status_val");
                        String status = (stObj == null) ? "-" : normalizeStatus(stObj);

                        int subs = 0;
                        try { subs = rs.getInt("sub_count"); } catch (Exception ignored) {}
                        totalSubs += subs;

                        if (cc.isBlank()) cc = "-";
                        if (cn.isBlank()) cn = "-";
                        if (sec.isBlank()) sec = "-";
                        if (term.isBlank()) term = "-";
                        if (title.isBlank()) title = "-";

                        tableModel.addRow(new Object[]{
                                id, cc, cn, sec, term, title, due, status, subs
                        });
                    }
                }
            }

        } catch (SQLException e) {
            showError("DB error while loading assignments.", e);
        }

        // Admin add yok: bunu summary'de netleştir
        lblSummary.setText("Total: " + total + "   •   Submissions: " + totalSubs + "   •   Creation: Instructor");
        btnEdit.setEnabled(false);
        btnDelete.setEnabled(false);
    }

    private void onSelectionChanged(ListSelectionEvent e) {
        if (e.getValueIsAdjusting()) return;
        boolean selected = table.getSelectedRow() >= 0;
        btnEdit.setEnabled(selected);
        btnDelete.setEnabled(selected);
    }

    private void onEdit(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;

        int id = (Integer) table.getValueAt(row, 0);
        AssignmentDialog dlg = new AssignmentDialog(SwingUtilities.getWindowAncestor(this), "Edit Assignment", id);
        dlg.setVisible(true);
        if (dlg.saved) loadAssignments(txtSearch.getText());
    }

    private void onDelete(ActionEvent e) {
        int row = table.getSelectedRow();
        if (row < 0) return;

        int id = (Integer) table.getValueAt(row, 0);

        int ok = JOptionPane.showConfirmDialog(this, "Delete this assignment?", "Confirm", JOptionPane.YES_NO_OPTION);
        if (ok != JOptionPane.YES_OPTION) return;

        try (Connection conn = DBConnection.getConnection()) {
            String tAssign = resolveExistingTable(conn, ASSIGN_TABLES);
            if (tAssign == null) throw new SQLException("No assignment table found.");

            Map<String, ColInfo> aCols = getColumns(conn, tAssign);
            ColInfo aId = pick(aCols, "assignment_id", "homework_id", "id");
            if (aId == null) throw new SQLException("No PK column found in table: " + tAssign);

            String sql = "DELETE FROM " + q(tAssign) + " WHERE " + q(aId.name) + " = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, id);
                ps.executeUpdate();
            }

            loadAssignments(txtSearch.getText());
        } catch (SQLException ex) {
            showError("Failed to delete assignment.", ex);
        }
    }

    // ===================== Dialog (EDIT-ONLY) =====================
    private class AssignmentDialog extends JDialog {
        boolean saved = false;
        final Integer editId;

        JComboBox<ComboItem> cbSection = new JComboBox<>();
        JTextField txtTitle = new JTextField();

        JTextArea txtDesc = new JTextArea(10, 30);
        JTextField txtDue = new JTextField(); // yyyy-MM-dd veya yyyy-MM-dd HH:mm:ss
        JComboBox<String> cbStatus = new JComboBox<>(new String[]{"active", "passive"});

        // resolved schema
        String tAssign;
        ColInfo aId, aSecFk, aTitle, aDesc, aDue, aStatus;

        boolean hasSectionCombo = false;
        String tSection = T_SECTION;
        ColInfo sId;

        AssignmentDialog(Window owner, String title, Integer editId) {
            super(owner, title, ModalityType.APPLICATION_MODAL);
            this.editId = editId;

            // Edit-only güvenlik
            if (this.editId == null) {
                JOptionPane.showMessageDialog(owner, "Admins cannot create assignments. Only instructors can create.");
                dispose();
                return;
            }

            JPanel root = new JPanel(new BorderLayout(0, 10));
            root.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

            JLabel head = new JLabel("Edit Assignment");
            head.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 14));
            root.add(head, BorderLayout.NORTH);

            // Description: düzgün görünüm
            txtDesc.setLineWrap(true);
            txtDesc.setWrapStyleWord(true);
            txtDesc.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            txtDesc.setMargin(new Insets(8, 10, 8, 10));
            txtDesc.setBorder(BorderFactory.createLineBorder(new Color(226, 232, 240)));

            JScrollPane spDesc = new JScrollPane(txtDesc);
            spDesc.setPreferredSize(new Dimension(420, 180));
            spDesc.setBorder(BorderFactory.createEmptyBorder());

            JPanel form = new JPanel(new GridBagLayout());
            GridBagConstraints gc = new GridBagConstraints();
            gc.insets = new Insets(6, 6, 6, 6);
            gc.fill = GridBagConstraints.HORIZONTAL;
            gc.weightx = 1;

            int r = 0;

            addRow(form, gc, r++, "Section", cbSection, false);
            addRow(form, gc, r++, "Title", txtTitle, false);

            // Description satırı: GridBag ile büyüyebilsin
            addRow(form, gc, r++, "Description", spDesc, true);

            addRow(form, gc, r++, "Due (yyyy-MM-dd or yyyy-MM-dd HH:mm:ss)", txtDue, false);
            addRow(form, gc, r++, "Status", cbStatus, false);

            root.add(form, BorderLayout.CENTER);

            JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            JButton btnCancel = new JButton("Cancel");
            JButton btnSave = new JButton("Save");
            btnCancel.addActionListener(ev -> dispose());
            btnSave.addActionListener(ev -> onSave());
            actions.add(btnCancel);
            actions.add(btnSave);

            root.add(actions, BorderLayout.SOUTH);

            setContentPane(root);
            setSize(700, 520);
            setLocationRelativeTo(owner);

            resolveSchemaAndLoadSectionCombo();
            fillEdit();
        }

        private void addRow(JPanel p, GridBagConstraints gc, int row, String label, JComponent comp, boolean multiline) {
            // Label
            GridBagConstraints gl = (GridBagConstraints) gc.clone();
            gl.gridy = row;
            gl.gridx = 0;
            gl.weightx = 0;
            gl.anchor = multiline ? GridBagConstraints.NORTHWEST : GridBagConstraints.WEST;

            JLabel l = new JLabel(label);
            l.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            p.add(l, gl);

            // Component
            GridBagConstraints gv = (GridBagConstraints) gc.clone();
            gv.gridy = row;
            gv.gridx = 1;
            gv.weightx = 1;

            if (multiline) {
                gv.fill = GridBagConstraints.BOTH;
                gv.weighty = 1;
            } else {
                gv.fill = GridBagConstraints.HORIZONTAL;
                gv.weighty = 0;
            }

            comp.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            p.add(comp, gv);
        }

        private void resolveSchemaAndLoadSectionCombo() {
            try (Connection conn = DBConnection.getConnection()) {
                tAssign = resolveExistingTable(conn, ASSIGN_TABLES);
                if (tAssign == null) throw new SQLException("No assignment table found.");

                Map<String, ColInfo> aCols = getColumns(conn, tAssign);
                aId     = pick(aCols, "assignment_id", "homework_id", "id");
                aSecFk  = pick(aCols, "section_id", "sec_id", "class_section_id");
                aTitle  = pick(aCols, "title", "name", "subject");
                aDesc   = pick(aCols, "description", "details", "content", "body", "text");
                aDue    = pick(aCols, "due_date", "due_at", "deadline", "due");
                aStatus = pick(aCols, "status", "is_active", "active", "state");

                hasSectionCombo = tableExists(conn, tSection) && aSecFk != null;
                if (hasSectionCombo) {
                    Map<String, ColInfo> sCols = getColumns(conn, tSection);
                    sId = pick(sCols, "section_id", "id");
                    if (sId == null) hasSectionCombo = false;
                }

                cbSection.removeAllItems();
                if (hasSectionCombo) {
                    loadSectionItems(conn);
                } else {
                    cbSection.setEnabled(false);
                    cbSection.addItem(new ComboItem(0, "-"));
                }

                if (aStatus == null) {
                    cbStatus.setSelectedItem("active");
                    cbStatus.setEnabled(false);
                }

                // description column yoksa edit de yok
                if (aDesc == null) {
                    txtDesc.setEnabled(false);
                    txtDesc.setText("(No description column in DB schema)");
                }

            } catch (SQLException ex) {
                showError("Failed to load assignment schema.", ex);
            }
        }

        private void loadSectionItems(Connection conn) throws SQLException {
            Map<String, ColInfo> sCols = getColumns(conn, T_SECTION);
            ColInfo sCode = pick(sCols, "section_code", "code", "name");
            ColInfo sCourseFk = pick(sCols, "course_id");
            ColInfo sTermFk = pick(sCols, "term_id");

            boolean hasCourse = (sCourseFk != null && tableExists(conn, T_COURSE));
            boolean hasTerm = (sTermFk != null && tableExists(conn, T_TERM));

            Map<String, ColInfo> cCols = hasCourse ? getColumns(conn, T_COURSE) : null;
            ColInfo cId = hasCourse ? pick(cCols, "course_id", "id") : null;
            ColInfo cCode = hasCourse ? pick(cCols, "code", "course_code") : null;

            Map<String, ColInfo> tCols = hasTerm ? getColumns(conn, T_TERM) : null;
            ColInfo tId = hasTerm ? pick(tCols, "term_id", "id") : null;
            ColInfo tYear = hasTerm ? pick(tCols, "year") : null;
            ColInfo tName = hasTerm ? pick(tCols, "term_name", "name") : null;

            String join = "";
            String codeExpr = "''";
            String termExpr = "''";
            String secExpr = (sCode != null) ? "sec." + q(sCode.name) : "CONCAT('Section#', sec." + q(sId.name) + ")";

            if (hasCourse && cId != null) {
                join += " LEFT JOIN " + q(T_COURSE) + " c ON sec." + q(sCourseFk.name) + " = c." + q(cId.name) + " ";
                if (cCode != null) codeExpr = "c." + q(cCode.name);
            }
            if (hasTerm && tId != null) {
                join += " LEFT JOIN " + q(T_TERM) + " trm ON sec." + q(sTermFk.name) + " = trm." + q(tId.name) + " ";
                if (tYear != null && tName != null) termExpr = "CONCAT(trm." + q(tYear.name) + ", ' ', trm." + q(tName.name) + ")";
                else if (tName != null) termExpr = "trm." + q(tName.name);
                else if (tYear != null) termExpr = "trm." + q(tYear.name);
            }

            String labelExpr =
                    "TRIM(CONCAT(" +
                            "IFNULL(" + codeExpr + ", '')," +
                            "IF(" + codeExpr + " <> '' AND " + secExpr + " <> '', ' - ', '')," +
                            "IFNULL(" + secExpr + ", '')," +
                            "IF(" + termExpr + " <> '', CONCAT(' (', " + termExpr + ", ')'), '')" +
                    "))";

            String sql =
                    "SELECT sec." + q(sId.name) + " AS sid, " + labelExpr + " AS label " +
                    "FROM " + q(T_SECTION) + " sec " +
                    join +
                    " ORDER BY sid DESC";

            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery(sql)) {
                while (rs.next()) {
                    cbSection.addItem(new ComboItem(rs.getInt("sid"), safe(rs.getString("label"))));
                }
            }
        }

        private void fillEdit() {
            if (tAssign == null || aId == null) return;

            String sql = "SELECT * FROM " + q(tAssign) + " WHERE " + q(aId.name) + " = ?";
            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, editId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) return;

                    if (aTitle != null) txtTitle.setText(safe(rs.getString(aTitle.name)));
                    if (aDesc != null) txtDesc.setText(safe(rs.getString(aDesc.name)));

                    if (aDue != null) {
                        Object dv = rs.getObject(aDue.name);
                        txtDue.setText(dv == null ? "" : String.valueOf(dv));
                    }

                    if (aStatus != null) {
                        Object sv = rs.getObject(aStatus.name);
                        if (sv != null) cbStatus.setSelectedItem(normalizeStatusValueToUi(sv));
                    }

                    if (hasSectionCombo && aSecFk != null) {
                        int sid = rs.getInt(aSecFk.name);
                        if (!rs.wasNull()) selectComboById(cbSection, sid);
                    }
                }
            } catch (SQLException ignored) {}
        }

        private void selectComboById(JComboBox<ComboItem> combo, int id) {
            for (int i = 0; i < combo.getItemCount(); i++) {
                ComboItem it = combo.getItemAt(i);
                if (it != null && it.id == id) { combo.setSelectedIndex(i); return; }
            }
        }

        private void onSave() {
            if (aId == null || tAssign == null) {
                JOptionPane.showMessageDialog(this, "Schema error: assignment PK not found.");
                return;
            }

            String title = txtTitle.getText().trim();
            String desc = txtDesc.getText().trim();
            String dueText = txtDue.getText().trim();
            String statusUi = String.valueOf(cbStatus.getSelectedItem());

            ComboItem sec = (ComboItem) cbSection.getSelectedItem();

            if (aTitle != null && title.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Title is required.");
                return;
            }
            if (hasSectionCombo && aSecFk != null && (sec == null || sec.id <= 0)) {
                JOptionPane.showMessageDialog(this, "Section is required.");
                return;
            }

            try (Connection conn = DBConnection.getConnection()) {

                // EDIT-ONLY: sadece UPDATE
                java.util.List<String> sets = new ArrayList<>();
                java.util.List<Object> params = new ArrayList<>();
                java.util.List<Integer> types = new ArrayList<>();

                if (aSecFk != null && hasSectionCombo) {
                    sets.add(q(aSecFk.name) + "=?");
                    params.add(sec.id);
                    types.add(Types.INTEGER);
                }
                if (aTitle != null) {
                    sets.add(q(aTitle.name) + "=?");
                    params.add(title);
                    types.add(Types.VARCHAR);
                }
                if (aDesc != null) {
                    sets.add(q(aDesc.name) + "=?");
                    params.add(desc.isEmpty() ? null : desc);
                    types.add(Types.VARCHAR);
                }
                if (aDue != null) {
                    sets.add(q(aDue.name) + "=?");
                    addDueParam(params, types, aDue.jdbcType, dueText);
                }
                if (aStatus != null) {
                    sets.add(q(aStatus.name) + "=?");
                    Object v = normalizeStatusValueForDb(aStatus, statusUi);
                    params.add(v);
                    types.add(jdbcTypeGuess(aStatus.jdbcType, v));
                }

                if (sets.isEmpty()) {
                    JOptionPane.showMessageDialog(this, "No updatable columns found.");
                    return;
                }

                String sql = "UPDATE " + q(tAssign) + " SET " + String.join(", ", sets) +
                             " WHERE " + q(aId.name) + "=?";

                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    bindParams(ps, params, types);
                    ps.setInt(params.size() + 1, editId);
                    ps.executeUpdate();
                }

            } catch (SQLException ex) {
                showError("Failed to save assignment.", ex);
                return;
            }

            saved = true;
            dispose();
        }
    }

    private static class ComboItem {
        final int id;
        final String name;
        ComboItem(int id, String name) { this.id = id; this.name = name; }
        @Override public String toString() { return name; }
    }

    // ===================== helpers (schema/db) =====================
    private static class ColInfo {
        final String name;
        final int jdbcType;
        ColInfo(String name, int jdbcType) { this.name = name; this.jdbcType = jdbcType; }
    }

    private static String resolveExistingTable(Connection conn, String[] candidates) throws SQLException {
        for (String t : candidates) {
            if (tableExists(conn, t)) return t;
            if (tableExists(conn, t.toUpperCase(Locale.ROOT))) return t.toUpperCase(Locale.ROOT);
            if (tableExists(conn, t.toLowerCase(Locale.ROOT))) return t.toLowerCase(Locale.ROOT);
        }
        return null;
    }

    private static boolean tableExists(Connection conn, String table) throws SQLException {
        DatabaseMetaData md = conn.getMetaData();
        try (ResultSet rs = md.getTables(conn.getCatalog(), null, table, new String[]{"TABLE"})) {
            return rs.next();
        }
    }

    private static Map<String, ColInfo> getColumns(Connection conn, String table) throws SQLException {
        Map<String, ColInfo> map = new HashMap<>();
        DatabaseMetaData md = conn.getMetaData();
        try (ResultSet rs = md.getColumns(conn.getCatalog(), null, table, null)) {
            while (rs.next()) {
                String c = rs.getString("COLUMN_NAME");
                int t = rs.getInt("DATA_TYPE");
                map.put(c.toLowerCase(Locale.ROOT), new ColInfo(c, t));
            }
        }
        return map;
    }

    private static ColInfo pick(Map<String, ColInfo> cols, String... candidates) {
        for (String c : candidates) {
            if (c == null) continue;
            ColInfo ci = cols.get(c.toLowerCase(Locale.ROOT));
            if (ci != null) return ci;
        }
        return null;
    }

    private static String q(String ident) { return "`" + ident + "`"; }

    private static String safe(String s) { return s == null ? "" : s; }

    private static String normalizeStatus(Object v) {
        if (v == null) return "-";
        if (v instanceof Number) return ((Number) v).intValue() == 1 ? "Active" : "Passive";
        String s = String.valueOf(v).trim();
        if (s.equalsIgnoreCase("1")) return "Active";
        if (s.equalsIgnoreCase("0")) return "Passive";
        return s;
    }

    private static String normalizeStatusValueToUi(Object v) {
        if (v == null) return "active";
        if (v instanceof Number) return ((Number) v).intValue() == 1 ? "active" : "passive";
        String s = String.valueOf(v).trim().toLowerCase(Locale.ROOT);
        if (s.equals("1") || s.equals("true") || s.equals("active") || s.equals("open") || s.equals("yes")) return "active";
        return "passive";
    }

    private static Object normalizeStatusValueForDb(ColInfo statusCol, String ui) {
        boolean active = "active".equalsIgnoreCase(ui) || "open".equalsIgnoreCase(ui);

        String name = statusCol.name.toLowerCase(Locale.ROOT);
        if (name.contains("status") || statusCol.jdbcType == Types.VARCHAR || statusCol.jdbcType == Types.CHAR) {
            return active ? "active" : "passive";
        }
        return active ? 1 : 0;
    }

    private static int jdbcTypeGuess(int declared, Object v) {
        if (v == null) return declared;
        if (v instanceof Integer) return Types.INTEGER;
        if (v instanceof String) return Types.VARCHAR;
        if (v instanceof java.sql.Date) return Types.DATE;
        if (v instanceof java.sql.Timestamp) return Types.TIMESTAMP;
        return declared;
    }

    private static void bindParams(PreparedStatement ps, java.util.List<Object> params, java.util.List<Integer> types) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            Object v = params.get(i);
            int t = (i < types.size() ? types.get(i) : Types.VARCHAR);
            int idx = i + 1;
            if (v == null) ps.setNull(idx, t);
            else ps.setObject(idx, v, t);
        }
    }

    private static void addDueParam(java.util.List<Object> params, java.util.List<Integer> types, int jdbcType, String dueText) {
        if (dueText == null || dueText.trim().isEmpty()) {
            params.add(null);
            types.add(jdbcType == 0 ? Types.TIMESTAMP : jdbcType);
            return;
        }

        String s = dueText.trim();

        if (jdbcType == Types.DATE) {
            try {
                java.sql.Date d = java.sql.Date.valueOf(s.length() >= 10 ? s.substring(0, 10) : s);
                params.add(d);
                types.add(Types.DATE);
                return;
            } catch (Exception ex) {
                params.add(s);
                types.add(Types.VARCHAR);
                return;
            }
        }

        if (jdbcType == Types.TIMESTAMP || jdbcType == Types.TIMESTAMP_WITH_TIMEZONE) {
            try {
                String ts = s;
                if (ts.length() == 10) ts = ts + " 00:00:00";
                java.sql.Timestamp t = java.sql.Timestamp.valueOf(ts);
                params.add(t);
                types.add(Types.TIMESTAMP);
                return;
            } catch (Exception ex) {
                params.add(s);
                types.add(Types.VARCHAR);
                return;
            }
        }

        params.add(s);
        types.add(Types.VARCHAR);
    }

    // ===================== UI helpers =====================
    private void styleTable(JTable t) {
        t.setRowHeight(26);
        t.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        t.setShowGrid(false);
        t.setIntercellSpacing(new Dimension(0, 0));
        t.setFillsViewportHeight(true);
        t.setSelectionBackground(new Color(219, 234, 254));
        t.setSelectionForeground(new Color(30, 64, 175));

        DefaultTableCellRenderer header = new DefaultTableCellRenderer();
        header.setOpaque(true);
        header.setBackground(new Color(241, 245, 249));
        header.setForeground(new Color(30, 64, 175));
        header.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 13));
        header.setHorizontalAlignment(SwingConstants.LEFT);
        header.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));

        for (int i = 0; i < t.getColumnModel().getColumnCount(); i++) {
            t.getColumnModel().getColumn(i).setHeaderRenderer(header);
        }
        t.getTableHeader().setReorderingAllowed(false);
    }

    private void hideColumn(int viewIndex) {
        var col = table.getColumnModel().getColumn(viewIndex);
        col.setMinWidth(0);
        col.setMaxWidth(0);
        col.setPreferredWidth(0);
    }

    private void setRenderer(String colName, DefaultTableCellRenderer r) {
        int idx = table.getColumnModel().getColumnIndex(colName);
        table.getColumnModel().getColumn(idx).setCellRenderer(r);
    }

    private void showError(String msg, Exception e) {
        e.printStackTrace();
        JOptionPane.showMessageDialog(this, msg + "\n" + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
    }
}
