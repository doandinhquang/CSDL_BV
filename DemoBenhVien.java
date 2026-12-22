package com.mycompany.demobenhvien;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Vector;
import java.util.regex.Pattern;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.border.TitledBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.FontUIResource;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableModel;
import javax.swing.table.TableRowSorter;
import org.postgresql.util.PSQLException;

/**
 * DEMO QUAN LY BENH VIEN - kiem thu rang buoc / trigger / phan quyen CSDL quanlybenhvien.
 *
 * Dang nhap bang bang TAI_KHOAN (qua ham sp_DangNhap), vi du: admin / bs_quan / bs_ha (mat khau 123456).
 *  - Buoc 1: ket noi bang role login_dangnhap (chi duoc goi sp_DangNhap).
 *  - Buoc 2: dang nhap dung -> ket noi lai bang login_admin (Admin) hoac login_bacsi (Bac si).
 *    Nhu vay phan quyen cua PostgreSQL that su ap dung len tung vai tro.
 */
public class DemoBenhVien extends JFrame {

    // ============ THEME ============
    private static final Color C_PRIMARY       = new Color(25, 118, 210);
    private static final Color C_PRIMARY_DARK  = new Color(13, 71, 161);
    private static final Color C_PRIMARY_LIGHT = new Color(227, 242, 253);
    private static final Color C_SIDEBAR       = new Color(30, 34, 42);
    private static final Color C_SIDEBAR_HOVER = new Color(52, 58, 70);
    private static final Color C_FOOTER        = new Color(22, 26, 33);
    private static final Color C_BG            = new Color(245, 247, 250);
    private static final Color C_BORDER        = new Color(222, 226, 230);
    private static final Color C_TEXT          = new Color(33, 37, 41);
    private static final Color C_TEXT_MUTED    = new Color(108, 117, 125);
    private static final Color C_TEXT_LIGHT    = new Color(200, 200, 200);
    private static final Color C_ZEBRA         = new Color(248, 250, 252);

    private static final Font F_BASE    = new Font("Segoe UI", Font.PLAIN, 13);
    private static final Font F_BOLD    = new Font("Segoe UI", Font.BOLD, 13);
    private static final Font F_SMALL   = new Font("Segoe UI", Font.PLAIN, 12);
    private static final Font F_TITLE   = new Font("Segoe UI", Font.BOLD, 22);
    private static final Font F_SECTION = new Font("Segoe UI", Font.BOLD, 17);
    private static final Font F_BRAND   = new Font("Segoe UI", Font.BOLD, 18);

    // ============ MAT KHAU (khong doi) ============
    private static final String PASS_ADMIN    = "Admin@2026#BV";
    private static final String PASS_BACSI    = "BacSi@2026#BV";
    private static final String PASS_DANGNHAP = "DangNhap@2026#BV";

    /** Mot lua chon trong combobox: id + nhan hien thi. */
    static class Item {
        final int id;
        final String label;
        Item(int id, String label) { this.id = id; this.label = label; }
        @Override public String toString() { return label; }
    }

    /** Mot thao tac CSDL; tra ve thong bao thanh cong, hoac null neu khong can thong bao (vd: bam Huy). */
    interface HanhDong { String chay() throws Exception; }

    // ============ TRANG THAI DANG NHAP ============
    private Connection conn;
    private String url;
    private String tenDangNhap, vaiTro, hoTen, chucVu;
    private Integer maBS, maKhoa;

    // ============ KHUNG GIAO DIEN ============
    private final CardLayout goc = new CardLayout();
    private final JPanel gocPanel = new JPanel(goc);
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final JPanel thanhMenu = new JPanel();
    private final JLabel nhanNguoiDung = new JLabel();
    private ButtonGroup nhomMuc = new ButtonGroup();
    private JToggleButton nutDau;
    private final Map<String, Runnable> cacNap = new HashMap<>();
    private String hienTai = "";

    // ============ MAN HINH DANG NHAP ============
    private final JTextField    txtUser = new JTextField("admin", 14);
    private final JPasswordField txtPass = new JPasswordField(14);
    private final JTextField    txtHost = new JTextField("localhost", 14);
    private final JTextField    txtPort = new JTextField("5432", 14);
    private final JTextField    txtDb   = new JTextField("quanlybenhvien", 14);

    public DemoBenhVien() {
        super("Quản lý bệnh viện - Demo");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1180, 720);
        setMinimumSize(new Dimension(1000, 600));
        setLocationRelativeTo(null);
        content.setBackground(C_BG);
        gocPanel.add(taoManDangNhap(), "login");
        gocPanel.add(taoKhungChinh(), "main");
        setContentPane(gocPanel);
        goc.show(gocPanel, "login");
    }

    /* ============================================================
       DANG NHAP / DANG XUAT
       ============================================================ */

    private JPanel taoManDangNhap() {
        JPanel bg = new JPanel(new GridBagLayout()) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                GradientPaint gp = new GradientPaint(0, 0, new Color(15, 32, 67),
                        getWidth(), getHeight(), new Color(35, 82, 150));
                g2.setPaint(gp);
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.dispose();
            }
        };

        JPanel card = new JPanel(new GridBagLayout());
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createEmptyBorder(32, 44, 32, 44));

        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 6, 6, 6);
        c.fill = GridBagConstraints.HORIZONTAL;
        c.gridx = 0; c.gridy = 0; c.gridwidth = 2;

        JLabel t = new JLabel("QUẢN LÝ BỆNH VIỆN");
        t.setFont(F_TITLE);
        t.setForeground(C_PRIMARY_DARK);
        t.setHorizontalAlignment(SwingConstants.CENTER);
        card.add(t, c);

        c.gridy++;
        JLabel sub = new JLabel("Đăng nhập hệ thống");
        sub.setFont(F_BASE);
        sub.setForeground(C_TEXT_MUTED);
        sub.setHorizontalAlignment(SwingConstants.CENTER);
        card.add(sub, c);

        c.gridy++; c.insets = new Insets(18, 0, 4, 0);
        card.add(Box.createVerticalStrut(10), c);

        c.insets = new Insets(6, 6, 6, 6);
        themDong(card, c, "Tên đăng nhập:", txtUser);
        themDong(card, c, "Mật khẩu:", txtPass);
        themDong(card, c, "Máy chủ (host):", txtHost);
        themDong(card, c, "Cổng (port):", txtPort);
        themDong(card, c, "Database:", txtDb);

        c.gridx = 0; c.gridy++; c.gridwidth = 2;
        c.insets = new Insets(18, 6, 6, 6);
        JButton nut = primaryButton("Đăng nhập");
        nut.setFont(new Font("Segoe UI", Font.BOLD, 14));
        nut.setPreferredSize(new Dimension(0, 42));
        card.add(nut, c);

        c.gridy++;
        c.insets = new Insets(14, 6, 0, 6);
        JLabel goiY = new JLabel("<html><div style='text-align:center;color:#6c757d;font-size:11px;'>"
                + "<b>Tài khoản mẫu</b> (mật khẩu: 123456)<br>"
                + "admin = Admin<br>bs_quan = Trưởng khoa Nội<br>bs_ha = Bác sĩ điều trị khoa Nội"
                + "</div></html>");
        goiY.setHorizontalAlignment(SwingConstants.CENTER);
        card.add(goiY, c);

        nut.addActionListener(e -> dangNhap());
        txtPass.addActionListener(e -> dangNhap());

        bg.add(card);
        return bg;
    }

    private void themDong(JPanel p, GridBagConstraints c, String nhan, JComponent o) {
        c.gridy++;
        c.gridx = 0; c.gridwidth = 1; c.weightx = 0;
        JLabel l = new JLabel(nhan);
        l.setFont(F_BASE);
        l.setForeground(C_TEXT);
        p.add(l, c);
        c.gridx = 1; c.weightx = 1;
        p.add(o, c);
    }

    private void dangNhap() {
        String user = txtUser.getText().trim();
        String pass = new String(txtPass.getPassword());
        if (user.isEmpty() || pass.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Hãy nhập tên đăng nhập và mật khẩu.", "Thông báo",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }
        url = "jdbc:postgresql://" + txtHost.getText().trim() + ":" + txtPort.getText().trim()
                + "/" + txtDb.getText().trim();
        try {
            // Buoc 1: ket noi bang role chi duoc goi sp_DangNhap
            try (Connection c = DriverManager.getConnection(url, "login_dangnhap", PASS_DANGNHAP);
                 PreparedStatement ps = c.prepareStatement("SELECT * FROM sp_DangNhap(?,?)")) {
                ps.setString(1, user);
                ps.setString(2, bam(pass));
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        JOptionPane.showMessageDialog(this,
                                "Sai tên đăng nhập hoặc mật khẩu\n(hoặc tài khoản đã bị khóa).",
                                "Đăng nhập thất bại", JOptionPane.ERROR_MESSAGE);
                        return;
                    }
                    tenDangNhap = user;
                    vaiTro = rs.getString("VaiTro");
                    hoTen = rs.getString("HoTen");
                    chucVu = rs.getString("ChucVu");
                    int b = rs.getInt("MaBS");
                    maBS = rs.wasNull() ? null : Integer.valueOf(b);
                    int k = rs.getInt("MaKhoa");
                    maKhoa = rs.wasNull() ? null : Integer.valueOf(k);
                }
            }
            // Buoc 2: ket noi lai bang role tuong ung vai tro
            boolean admin = "Admin".equals(vaiTro);
            conn = DriverManager.getConnection(url, admin ? "login_admin" : "login_bacsi",
                    admin ? PASS_ADMIN : PASS_BACSI);
            vaoHeThong();
        } catch (SQLException ex) {
            hienLoi(ex);
        }
    }

    private void dangXuat() {
        try { if (conn != null) conn.close(); } catch (SQLException ignored) { }
        conn = null;
        txtPass.setText("");
        goc.show(gocPanel, "login");
    }

    private String bam(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] b = md.digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte x : b) sb.append(String.format("%02x", x));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /* ============================================================
       KHUNG CHINH (sidebar + noi dung)
       ============================================================ */

    private JPanel taoKhungChinh() {
        JPanel main = new JPanel(new BorderLayout());

        // -------- SIDEBAR --------
        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setBackground(C_SIDEBAR);
        sidebar.setPreferredSize(new Dimension(240, 0));

        JPanel brandPanel = new JPanel(new BorderLayout());
        brandPanel.setBackground(C_PRIMARY_DARK);
        brandPanel.setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));
        JLabel brand = new JLabel("BỆNH VIỆN");
        brand.setFont(F_BRAND);
        brand.setForeground(Color.WHITE);
        brandPanel.add(brand, BorderLayout.CENTER);
        sidebar.add(brandPanel, BorderLayout.NORTH);

        thanhMenu.setLayout(new BoxLayout(thanhMenu, BoxLayout.Y_AXIS));
        thanhMenu.setBackground(C_SIDEBAR);
        JScrollPane menuScroll = new JScrollPane(thanhMenu);
        menuScroll.setBorder(BorderFactory.createEmptyBorder());
        menuScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        menuScroll.getViewport().setBackground(C_SIDEBAR);
        menuScroll.getVerticalScrollBar().setUnitIncrement(16);
        sidebar.add(menuScroll, BorderLayout.CENTER);

        JPanel footer = new JPanel();
        footer.setLayout(new BoxLayout(footer, BoxLayout.Y_AXIS));
        footer.setBackground(C_FOOTER);
        footer.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        nhanNguoiDung.setForeground(C_TEXT_LIGHT);
        nhanNguoiDung.setFont(F_SMALL);
        nhanNguoiDung.setAlignmentX(Component.LEFT_ALIGNMENT);
        footer.add(nhanNguoiDung);
        footer.add(Box.createVerticalStrut(10));

        JButton dx = new JButton("Đăng xuất");
        dx.setFont(F_BOLD);
        dx.setForeground(Color.WHITE);
        dx.setBackground(new Color(60, 66, 78));
        dx.setBorderPainted(false);
        dx.setFocusPainted(false);
        dx.setOpaque(true);
        dx.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        dx.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        dx.setAlignmentX(Component.LEFT_ALIGNMENT);
        dx.addActionListener(e -> dangXuat());
        dx.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { dx.setBackground(new Color(220, 53, 69)); }
            @Override public void mouseExited (MouseEvent e) { dx.setBackground(new Color(60, 66, 78)); }
        });
        footer.add(dx);
        sidebar.add(footer, BorderLayout.SOUTH);

        main.add(sidebar, BorderLayout.WEST);
        main.add(content, BorderLayout.CENTER);
        return main;
    }

    private void themMuc(String ten, String ma, JComponent p, Runnable nap) {
        content.add(p, ma);
        if (nap != null) cacNap.put(ma, nap);
        JToggleButton b = new JToggleButton(ten);
        styleNavButton(b);
        nhomMuc.add(b);
        thanhMenu.add(b);
        b.addActionListener(e -> hien(ma));
        if (nutDau == null) nutDau = b;
    }

    private void hien(String ma) {
        hienTai = ma;
        Runnable r = cacNap.get(ma);
        if (r != null) r.run();
        cards.show(content, ma);
    }

    private void vaoHeThong() {
        thanhMenu.removeAll();
        content.removeAll();
        cacNap.clear();
        nhomMuc = new ButtonGroup();
        nutDau = null;

        boolean admin = "Admin".equals(vaiTro);
        if (admin) {
            nhanNguoiDung.setText("<html>Tài khoản: <b>" + tenDangNhap + "</b><br>Vai trò: Admin</html>");

            TrangDanhSach bn = new TrangDanhSach("Quản lý bệnh nhân", SQL_DS_BENH_NHAN);
            bn.themNut("Thêm", () -> thucHien(() -> formBenhNhan(bn, false)));
            bn.themNut("Sửa",  () -> thucHien(() -> formBenhNhan(bn, true)));
            bn.themNut("Xóa",  () -> thucHien(() -> xoaBenhNhan(bn)));
            themMuc("Bệnh nhân", "bn", bn, bn::napLai);

            TrangDanhSach nv = new TrangDanhSach("Nhập viện / xuất viện",
                    "SELECT * FROM vw_DanhSachBenhNhanTheoKhoa ORDER BY MaNhapVien DESC");
            nv.themNut("Nhập viện mới", () -> thucHien(this::formNhapVien));
            nv.themNut("Chuyển giường", () -> thucHien(() -> formChuyenGiuong(nv)));
            nv.themNut("Chốt xuất viện + lập hóa đơn", () -> thucHien(() -> chotXuatVien(nv)));
            themMuc("Nhập viện", "nv", nv, nv::napLai);

            themMuc("Hóa đơn", "hd", manHinhHoaDon(), cacNap.get("hd"));

            TrangDanhSach thuoc = new TrangDanhSach("Thuốc và kho", "SELECT * FROM THUOC ORDER BY MaThuoc");
            thuoc.themNut("Thêm thuốc", () -> thucHien(this::formThemThuoc));
            thuoc.themNut("Nhập kho", () -> thucHien(() -> formNhapKho(thuoc)));
            themMuc("Thuốc & kho", "thuoc", thuoc, thuoc::napLai);

            themMuc("Danh mục", "dm", manHinhDanhMuc(), cacNap.get("dm"));
            themMuc("Báo cáo", "bc", manHinhBaoCao(null), null);
        } else {
            nhanNguoiDung.setText("<html>Bác sĩ: <b>" + hoTen + "</b><br>" + chucVu + "</html>");

            TrangDanhSach bn = new TrangDanhSach("Bệnh nhân khoa tôi",
                    "SELECT * FROM fn_BenhNhanTheoKhoa(?) ORDER BY MaNhapVien DESC", maKhoa);
            bn.themNut("Duyệt xuất viện (Trưởng khoa)", () -> thucHien(() -> duyetXuatVien(bn)));
            themMuc("Bệnh nhân khoa tôi", "bn", bn, bn::napLai);

            themMuc("Phiếu khám & điều trị", "pk", manHinhPhieuKham(), cacNap.get("pk"));

            TrangDanhSach thuoc = new TrangDanhSach("Tra cứu thuốc và tồn kho",
                    "SELECT * FROM THUOC ORDER BY MaThuoc");
            themMuc("Thuốc", "thuoc", thuoc, thuoc::napLai);

            themMuc("Báo cáo khoa", "bc", manHinhBaoCao(maKhoa), null);
        }

        thanhMenu.revalidate();
        thanhMenu.repaint();
        goc.show(gocPanel, "main");
        if (nutDau != null) nutDau.doClick();
    }

    /* ============================================================
       TIEN ICH GIAO DIEN
       ============================================================ */

    private void styleNavButton(JToggleButton b) {
        b.setFocusPainted(false);
        b.setBorderPainted(false);
        b.setContentAreaFilled(true);
        b.setOpaque(true);
        b.setFont(F_BASE);
        b.setForeground(C_TEXT_LIGHT);
        b.setBackground(C_SIDEBAR);
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setBorder(BorderFactory.createEmptyBorder(12, 20, 12, 20));
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        b.setPreferredSize(new Dimension(240, 44));
        b.setAlignmentX(Component.LEFT_ALIGNMENT);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        b.addItemListener(e -> {
            boolean sel = b.isSelected();
            b.setBackground(sel ? C_PRIMARY : C_SIDEBAR);
            b.setForeground(sel ? Color.WHITE : C_TEXT_LIGHT);
            b.setFont(sel ? F_BOLD : F_BASE);
            b.setBorder(BorderFactory.createCompoundBorder(
                    sel ? BorderFactory.createMatteBorder(0, 4, 0, 0, new Color(255, 255, 255, 100))
                        : BorderFactory.createEmptyBorder(),
                    BorderFactory.createEmptyBorder(12, sel ? 16 : 20, 12, 20)));
        });
        b.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) {
                if (!b.isSelected()) b.setBackground(C_SIDEBAR_HOVER);
            }
            @Override public void mouseExited(MouseEvent e) {
                if (!b.isSelected()) b.setBackground(C_SIDEBAR);
            }
        });
    }

    private JButton primaryButton(String text) {
        JButton b = new JButton(text);
        b.setFont(F_BOLD);
        b.setForeground(Color.WHITE);
        b.setBackground(C_PRIMARY);
        b.setFocusPainted(false);
        b.setBorderPainted(false);
        b.setOpaque(true);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        b.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { if (b.isEnabled()) b.setBackground(C_PRIMARY_DARK); }
            @Override public void mouseExited (MouseEvent e) { b.setBackground(C_PRIMARY); }
        });
        return b;
    }

    private JButton secondaryButton(String text) {
        JButton b = new JButton(text);
        b.setFont(F_BOLD);
        b.setForeground(C_TEXT);
        b.setBackground(Color.WHITE);
        b.setFocusPainted(false);
        b.setOpaque(true);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(C_BORDER),
                BorderFactory.createEmptyBorder(7, 14, 7, 14)));
        b.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { b.setBackground(new Color(240, 242, 245)); }
            @Override public void mouseExited (MouseEvent e) { b.setBackground(Color.WHITE); }
        });
        return b;
    }

    /* ============================================================
       TIEN ICH CHUNG (logic khong doi)
       ============================================================ */

    /** Chay 1 thao tac: hien THANH CONG hoac LOI (do rang buoc / trigger / phan quyen chan). */
    private void thucHien(HanhDong hd) {
        if (conn == null) {
            JOptionPane.showMessageDialog(this, "Chưa kết nối CSDL.", "Thông báo", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            String kq = hd.chay();
            if (kq != null) {
                JOptionPane.showMessageDialog(this, kq, "THÀNH CÔNG", JOptionPane.INFORMATION_MESSAGE);
                Runnable r = cacNap.get(hienTai);
                if (r != null) r.run();
            }
        } catch (SQLException ex) {
            hienLoi(ex);
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Dữ liệu nhập chưa đúng",
                    JOptionPane.WARNING_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.toString(), "LỖI", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void hienLoi(SQLException ex) {
        String state = ex.getSQLState();
        String msg = ex.getMessage();
        String rangBuoc = null;
        if (ex instanceof PSQLException) {
            PSQLException pe = (PSQLException) ex;
            if (pe.getServerErrorMessage() != null) {
                msg = pe.getServerErrorMessage().getMessage();
                rangBuoc = pe.getServerErrorMessage().getConstraint();
            }
        }
        String nd = "Thao tác bị CSDL từ chối.\n\nLoại lỗi: " + giaiThich(state)
                + "\nMã lỗi (SQLSTATE): " + state
                + "\nChi tiết: " + msg;
        if (rangBuoc != null) nd += "\nRàng buộc: " + rangBuoc;
        JOptionPane.showMessageDialog(this, nd, "LỖI - BỊ CHẶN", JOptionPane.ERROR_MESSAGE);
    }

    private String giaiThich(String s) {
        if (s == null) return "Lỗi CSDL";
        switch (s) {
            case "BV001": return "Trigger: giường không thuộc khoa điều trị";
            case "BV002": return "Trigger: giường đang có người sử dụng";
            case "BV003": return "Trigger: kho thuốc không đủ số lượng";
            case "23505": return "Vi phạm UNIQUE / khóa chính (trùng dữ liệu)";
            case "23503": return "Vi phạm khóa ngoại (đang có dữ liệu liên quan)";
            case "23502": return "Vi phạm NOT NULL (thiếu dữ liệu bắt buộc)";
            case "23514": return "Vi phạm CHECK";
            case "42501": return "Không đủ quyền (phân quyền chặn)";
            case "22001": return "Dữ liệu quá dài so với kiểu cột";
            case "28P01": return "Sai mật khẩu kết nối";
            default:
                if (s.startsWith("BV")) return "Quy tắc nghiệp vụ (thủ tục) từ chối";
                return "Lỗi CSDL";
        }
    }

    private JTable taoBang() {
        JTable t = new JTable() {
            @Override public Component prepareRenderer(TableCellRenderer r, int row, int col) {
                Component comp = super.prepareRenderer(r, row, col);
                if (!isRowSelected(row)) {
                    comp.setBackground(row % 2 == 0 ? Color.WHITE : C_ZEBRA);
                } else {
                    comp.setBackground(C_PRIMARY_LIGHT);
                }
                return comp;
            }
        };
        t.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        t.setRowHeight(28);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        t.setFont(F_BASE);
        t.setForeground(C_TEXT);
        t.setShowGrid(true);
        t.setGridColor(new Color(230, 234, 238));
        t.setIntercellSpacing(new Dimension(1, 1));
        t.setFillsViewportHeight(true);
        t.getTableHeader().setReorderingAllowed(false);
        t.getTableHeader().setFont(F_BOLD);
        t.getTableHeader().setBackground(new Color(240, 242, 245));
        t.getTableHeader().setForeground(C_TEXT);
        t.getTableHeader().setPreferredSize(new Dimension(0, 32));
        return t;
    }

    /** Chay truy van co tham so va do ket qua vao bang. */
    private boolean nap(JTable t, String sql, Object... tham) {
        if (conn == null) return false;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < tham.length; i++) {
                if (tham[i] == null) ps.setNull(i + 1, Types.NULL);
                else ps.setObject(i + 1, tham[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                hienKetQua(t, rs);
            }
            return true;
        } catch (SQLException ex) {
            hienLoi(ex);
            return false;
        }
    }

    private void hienKetQua(JTable t, ResultSet rs) throws SQLException {
        ResultSetMetaData md = rs.getMetaData();
        Vector<String> cot = new Vector<>();
        for (int i = 1; i <= md.getColumnCount(); i++) cot.add(md.getColumnLabel(i));
        Vector<Vector<Object>> dong = new Vector<>();
        while (rs.next()) {
            Vector<Object> r = new Vector<>();
            for (int i = 1; i <= cot.size(); i++) r.add(rs.getObject(i));
            dong.add(r);
        }
        DefaultTableModel m = new DefaultTableModel(dong, cot) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        t.setRowSorter(null);
        t.setModel(m);
        TableRowSorter<TableModel> sorter = new TableRowSorter<TableModel>(m);
        t.setRowSorter(sorter);
        t.putClientProperty("sorter", sorter);
        for (int c = 0; c < cot.size(); c++) {
            int w = cot.get(c).length() * 9 + 24;
            for (int r = 0; r < Math.min(dong.size(), 30); r++) {
                Object v = dong.get(r).get(c);
                if (v != null) w = Math.max(w, Math.min(v.toString().length() * 8 + 20, 320));
            }
            t.getColumnModel().getColumn(c).setPreferredWidth(Math.max(w, 60));
        }
    }

    private void xoaBang(JTable t) {
        t.setRowSorter(null);
        t.setModel(new DefaultTableModel());
    }

    /** Lay gia tri o cot (khong phan biet hoa thuong) cua dong dang chon. */
    private Object layGiaTri(JTable t, String tenCot) {
        int r = t.getSelectedRow();
        if (r < 0) throw new IllegalArgumentException("Hãy chọn một dòng trong bảng trước.");
        r = t.convertRowIndexToModel(r);
        TableModel m = t.getModel();
        for (int c = 0; c < m.getColumnCount(); c++) {
            if (m.getColumnName(c).equalsIgnoreCase(tenCot)) return m.getValueAt(r, c);
        }
        throw new IllegalArgumentException("Không tìm thấy cột " + tenCot + ".");
    }

    private int soNguyen(Object o) {
        if (o instanceof Number) return ((Number) o).intValue();
        throw new IllegalArgumentException("Giá trị không hợp lệ.");
    }

    private String chuoi(Object o) { return o == null ? "" : o.toString(); }

    private List<Item> layDanhSach(String sql) {
        List<Item> ds = new ArrayList<>();
        if (conn == null) return ds;
        try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) ds.add(new Item(rs.getInt(1), rs.getString(2)));
        } catch (SQLException ex) {
            // thieu quyen doc bang: de danh sach trong
        }
        return ds;
    }

    private void napCombo(JComboBox<Item> cb, String sql, boolean coRong) {
        cb.removeAllItems();
        if (coRong) cb.addItem(new Item(0, "(Không - khám ngoại trú)"));
        for (Item i : layDanhSach(sql)) cb.addItem(i);
    }

    private int id(JComboBox<Item> cb, String ten) {
        Item i = (Item) cb.getSelectedItem();
        if (i == null) throw new IllegalArgumentException("Chưa chọn " + ten + ".");
        return i.id;
    }

    private String rong(JTextField t) {
        String s = t.getText().trim();
        return s.isEmpty() ? null : s;
    }

    private int so(JTextField t, String ten) {
        try {
            return Integer.parseInt(t.getText().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(ten + " phải là số nguyên.");
        }
    }

    private java.sql.Date ngay(JTextField t, String ten) {
        String s = t.getText().trim();
        if (s.isEmpty()) return null;
        try {
            return java.sql.Date.valueOf(s);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(ten + " phải đúng dạng yyyy-MM-dd (ví dụ 1990-05-20).");
        }
    }

    private java.sql.Date ngayBatBuoc(JTextField t, String ten) {
        java.sql.Date d = ngay(t, ten);
        if (d == null) throw new IllegalArgumentException("Hãy nhập " + ten + ".");
        return d;
    }

    /** Hop thoai nhap lieu co gian: tra ve true neu bam OK. */
    private boolean hoi(String tieuDe, String[] nhan, JComponent[] o) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBackground(Color.WHITE);
        p.setBorder(BorderFactory.createEmptyBorder(10, 6, 10, 6));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(8, 8, 8, 8);
        c.fill = GridBagConstraints.HORIZONTAL;
        for (int i = 0; i < nhan.length; i++) {
            c.gridx = 0; c.gridy = i; c.weightx = 0;
            JLabel l = new JLabel(nhan[i]);
            l.setFont(F_BASE);
            p.add(l, c);
            c.gridx = 1; c.weightx = 1;
            p.add(o[i], c);
        }
        return JOptionPane.showConfirmDialog(this, p, tieuDe,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION;
    }

    private JScrollPane boc(String tieuDe, JTable t) {
        JScrollPane sp = new JScrollPane(t);
        sp.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder(
                        BorderFactory.createLineBorder(C_BORDER),
                        tieuDe, TitledBorder.LEFT, TitledBorder.TOP,
                        F_BOLD, C_TEXT),
                BorderFactory.createEmptyBorder(4, 4, 4, 4)));
        sp.getViewport().setBackground(Color.WHITE);
        return sp;
    }

    /* ============================================================
       THANH PHAN: TRANG DANH SACH (bang + tim kiem + nut chuc nang)
       ============================================================ */

    private class TrangDanhSach extends JPanel {
        final JTable bang = taoBang();
        final JTextField tim = new JTextField(16);
        final JPanel hang = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        private String sql;
        private final Object[] tham;

        TrangDanhSach(String tieuDe, String sql, Object... tham) {
            super(new BorderLayout(0, 8));
            setBackground(C_BG);
            setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
            this.sql = sql;
            this.tham = tham;

            JLabel tt = new JLabel(tieuDe);
            tt.setFont(F_SECTION);
            tt.setForeground(C_TEXT);
            tt.setBorder(BorderFactory.createEmptyBorder(0, 4, 6, 0));

            hang.setBackground(C_BG);
            JLabel lTim = new JLabel("Tìm:");
            lTim.setFont(F_BASE);
            hang.add(lTim);
            tim.setPreferredSize(new Dimension(220, 32));
            hang.add(tim);
            JButton lm = secondaryButton("Làm mới");
            lm.addActionListener(e -> napLai());
            hang.add(lm);

            JPanel tren = new JPanel(new BorderLayout());
            tren.setBackground(C_BG);
            tren.add(tt, BorderLayout.NORTH);
            tren.add(hang, BorderLayout.CENTER);

            add(tren, BorderLayout.NORTH);

            JScrollPane sp = new JScrollPane(bang);
            sp.setBorder(BorderFactory.createLineBorder(C_BORDER));
            sp.getViewport().setBackground(Color.WHITE);
            add(sp, BorderLayout.CENTER);

            tim.getDocument().addDocumentListener(new DocumentListener() {
                @Override public void insertUpdate(DocumentEvent e)  { loc(); }
                @Override public void removeUpdate(DocumentEvent e)  { loc(); }
                @Override public void changedUpdate(DocumentEvent e) { loc(); }
            });
        }

        void datSql(String s) { this.sql = s; }

        void themNut(String ten, Runnable r) {
            JButton b = primaryButton(ten);
            b.addActionListener(e -> r.run());
            hang.add(b);
        }

        void them(JComponent c) { hang.add(c); }

        Object giaTri(String cot) { return layGiaTri(bang, cot); }

        @SuppressWarnings("unchecked")
        void loc() {
            Object s = bang.getClientProperty("sorter");
            if (s instanceof TableRowSorter) {
                String t = tim.getText().trim();
                RowFilter<TableModel, Integer> f = t.isEmpty() ? null
                        : RowFilter.<TableModel, Integer>regexFilter("(?i)" + Pattern.quote(t));
                ((TableRowSorter<TableModel>) s).setRowFilter(f);
            }
        }

        /** Tai lai du lieu, giu nguyen dong dang chon (theo gia tri cot dau tien). */
        void napLai() {
            Object khoa = null;
            int r = bang.getSelectedRow();
            if (r >= 0) khoa = bang.getValueAt(r, 0);
            nap(bang, sql, tham);
            loc();
            if (khoa != null) {
                for (int i = 0; i < bang.getRowCount(); i++) {
                    if (khoa.equals(bang.getValueAt(i, 0))) {
                        bang.setRowSelectionInterval(i, i);
                        break;
                    }
                }
            }
        }
    }

    /* ============================================================
       ADMIN: BENH NHAN (logic khong doi)
       ============================================================ */

    private String formBenhNhan(TrangDanhSach tr, boolean sua) throws SQLException {
        JTextField hoTenF   = new JTextField(20);
        JTextField ngaySinh = new JTextField("1990-01-01");
        JComboBox<String> gt = new JComboBox<>(new String[]{"Nam", "Nữ", "Khác"});
        JTextField diaChi   = new JTextField();
        JTextField sdt      = new JTextField();
        JTextField bhyt     = new JTextField();
        int ma = 0;
        if (sua) {
            ma = soNguyen(tr.giaTri("MaBN"));
            hoTenF.setText(chuoi(tr.giaTri("HoTen")));
            ngaySinh.setText(chuoi(tr.giaTri("NgaySinh")));
            gt.setSelectedItem(chuoi(tr.giaTri("GioiTinh")));
            diaChi.setText(chuoi(tr.giaTri("DiaChi")));
            sdt.setText(chuoi(tr.giaTri("SoDienThoai")));
            bhyt.setText(chuoi(tr.giaTri("MaTheBHYT")));
        }
        boolean ok = hoi(sua ? "Sửa bệnh nhân" : "Thêm bệnh nhân",
                new String[]{"Họ tên:", "Ngày sinh (yyyy-MM-dd):", "Giới tính:", "Địa chỉ:",
                        "Số điện thoại:", "Mã thẻ BHYT (1xxx=100%, 2xxx=80%):"},
                new JComponent[]{hoTenF, ngaySinh, gt, diaChi, sdt, bhyt});
        if (!ok) return null;

        String sql = sua
                ? "UPDATE BENH_NHAN SET HoTen=?, NgaySinh=?, GioiTinh=?, DiaChi=?, SoDienThoai=?, MaTheBHYT=? "
                  + "WHERE MaBN=? RETURNING MaBN, TyLeBHYT"
                : "INSERT INTO BENH_NHAN (HoTen, NgaySinh, GioiTinh, DiaChi, SoDienThoai, MaTheBHYT) "
                  + "VALUES (?,?,?,?,?,?) RETURNING MaBN, TyLeBHYT";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, rong(hoTenF));
            ps.setDate(2, ngay(ngaySinh, "Ngày sinh"));
            ps.setString(3, (String) gt.getSelectedItem());
            ps.setString(4, rong(diaChi));
            ps.setString(5, rong(sdt));
            ps.setString(6, rong(bhyt));
            if (sua) ps.setInt(7, ma);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return "Không tìm thấy bệnh nhân để cập nhật.";
                return (sua ? "Đã cập nhật" : "Đã thêm") + " bệnh nhân, mã BN = " + rs.getInt(1)
                        + ".\nTrigger tự tính tỷ lệ BHYT = " + rs.getInt(2) + "%";
            }
        }
    }

    private String xoaBenhNhan(TrangDanhSach tr) throws SQLException {
        int ma = soNguyen(tr.giaTri("MaBN"));
        String ten = chuoi(tr.giaTri("HoTen"));
        int xn = JOptionPane.showConfirmDialog(this, "Xóa bệnh nhân " + ten + " (mã " + ma + ")?",
                "Xác nhận xóa", JOptionPane.YES_NO_OPTION);
        if (xn != JOptionPane.YES_OPTION) return null;
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM BENH_NHAN WHERE MaBN=?")) {
            ps.setInt(1, ma);
            ps.executeUpdate();
        }
        return "Đã xóa bệnh nhân " + ten + ".";
    }

    /* ============================================================
       ADMIN: NHAP VIEN / CHUYEN GIUONG / CHOT XUAT VIEN
       ============================================================ */

    private String formNhapVien() throws SQLException {
        JComboBox<Item> bn = new JComboBox<>();
        JComboBox<Item> khoa = new JComboBox<>();
        JComboBox<Item> giuong = new JComboBox<>();
        napCombo(bn, SQL_BENH_NHAN, false);
        napCombo(khoa, SQL_KHOA, false);
        napCombo(giuong, SQL_GIUONG, false);
        if (!hoi("Nhập viện mới", new String[]{"Bệnh nhân:", "Khoa điều trị:", "Giường:"},
                new JComponent[]{bn, khoa, giuong})) return null;

        String sql = "INSERT INTO NHAP_VIEN (MaBN, MaKhoa, MaGiuong) VALUES (?,?,?) RETURNING MaNhapVien";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id(bn, "bệnh nhân"));
            ps.setInt(2, id(khoa, "khoa"));
            ps.setInt(3, id(giuong, "giường"));
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return "Nhập viện thành công, mã đợt = " + rs.getInt(1)
                        + ".\nTrigger đã chuyển giường sang 'Đang sử dụng'.";
            }
        }
    }

    private String formChuyenGiuong(TrangDanhSach tr) throws SQLException {
        int nv = soNguyen(tr.giaTri("MaNhapVien"));
        JComboBox<Item> giuong = new JComboBox<>();
        napCombo(giuong, SQL_GIUONG, false);
        if (!hoi("Chuyển giường cho đợt NV" + nv, new String[]{"Giường mới:"},
                new JComponent[]{giuong})) return null;
        try (PreparedStatement ps = conn.prepareStatement("UPDATE NHAP_VIEN SET MaGiuong=? WHERE MaNhapVien=?")) {
            ps.setInt(1, id(giuong, "giường"));
            ps.setInt(2, nv);
            ps.executeUpdate();
        }
        return "Đã chuyển giường.\nTrigger trả giường cũ về 'Trống' và đặt giường mới 'Đang sử dụng'.";
    }

    private String chotXuatVien(TrangDanhSach tr) throws SQLException {
        int nv = soNguyen(tr.giaTri("MaNhapVien"));
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM sp_XuatVien(?)")) {
            ps.setInt(1, nv);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                DecimalFormat f = new DecimalFormat("#,###");
                return "Đã xuất viện và lập hóa đơn số " + rs.getInt("MaHD") + ":\n"
                        + "- Tổng tiền: " + f.format(rs.getLong("TongTien")) + " đ\n"
                        + "- BHYT chi trả (" + rs.getInt("TyLeBHYT") + "%): "
                        + f.format(rs.getLong("SoTienBHYT")) + " đ\n"
                        + "- Bệnh nhân trả: " + f.format(rs.getLong("SoTienBenhNhanTra")) + " đ\n"
                        + "Giường đã được trả về 'Trống'.";
            }
        }
    }

    /* ============================================================
       ADMIN: HOA DON / THUOC / DANH MUC
       ============================================================ */

    private JComponent manHinhHoaDon() {
        TrangDanhSach tr = new TrangDanhSach("Hóa đơn",
                "SELECT hd.MaHD, hd.MaNhapVien, bn.HoTen AS BenhNhan, hd.NgayLap, hd.TongTien, hd.TyLeBHYT, "
                + "hd.SoTienBHYT, hd.SoTienBenhNhanTra, hd.TrangThai "
                + "FROM HOA_DON hd JOIN NHAP_VIEN nv ON nv.MaNhapVien = hd.MaNhapVien "
                + "JOIN BENH_NHAN bn ON bn.MaBN = nv.MaBN ORDER BY hd.MaHD DESC");
        JTable ct = taoBang();

        tr.bang.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            int r = tr.bang.getSelectedRow();
            if (r < 0) { xoaBang(ct); return; }
            nap(ct, "SELECT LoaiPhi, SoTien FROM CHI_TIET_HOA_DON WHERE MaHD = ? ORDER BY MaCTHD",
                    tr.bang.getValueAt(r, 0));
        });
        tr.themNut("Thanh toán", () -> thucHien(() -> {
            int hd = soNguyen(tr.giaTri("MaHD"));
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE HOA_DON SET TrangThai = 'Đã thanh toán' WHERE MaHD = ?")) {
                ps.setInt(1, hd);
                ps.executeUpdate();
            }
            return "Đã ghi nhận thanh toán hóa đơn " + hd + ".";
        }));

        JSplitPane sp = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tr,
                boc("Chi tiết hóa đơn đang chọn", ct));
        sp.setResizeWeight(0.65);
        sp.setBorder(null);
        sp.setDividerSize(8);
        sp.setBackground(C_BG);
        cacNap.put("hd", tr::napLai);
        return sp;
    }

    private String formThemThuoc() throws SQLException {
        JTextField ten = new JTextField(20);
        JTextField dvt = new JTextField("Viên");
        JTextField gia = new JTextField("1000");
        JTextField ton = new JTextField("100");
        if (!hoi("Thêm thuốc", new String[]{"Tên thuốc:", "Đơn vị tính:", "Đơn giá:", "Số lượng tồn:"},
                new JComponent[]{ten, dvt, gia, ton})) return null;
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO THUOC (TenThuoc, DonViTinh, DonGia, SoLuongTon) VALUES (?,?,?,?)")) {
            ps.setString(1, rong(ten));
            ps.setString(2, rong(dvt));
            ps.setInt(3, so(gia, "Đơn giá"));
            ps.setInt(4, so(ton, "Số lượng tồn"));
            ps.executeUpdate();
        }
        return "Đã thêm thuốc mới.";
    }

    private String formNhapKho(TrangDanhSach tr) throws SQLException {
        int ma = soNguyen(tr.giaTri("MaThuoc"));
        JTextField sl = new JTextField("100");
        if (!hoi("Nhập kho: " + chuoi(tr.giaTri("TenThuoc")),
                new String[]{"Số lượng nhập thêm (số âm để trừ):"}, new JComponent[]{sl})) return null;
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE THUOC SET SoLuongTon = SoLuongTon + ? WHERE MaThuoc = ?")) {
            ps.setInt(1, so(sl, "Số lượng"));
            ps.setInt(2, ma);
            ps.executeUpdate();
        }
        return "Đã cập nhật tồn kho.";
    }

    private JComponent manHinhDanhMuc() {
        final String[][] ds = {
            {"Khoa",     "SELECT * FROM KHOA ORDER BY MaKhoa"},
            {"Bác sĩ",   "SELECT * FROM BAC_SI ORDER BY MaBS"},
            {"Phòng",    "SELECT * FROM PHONG ORDER BY MaPhong"},
            {"Giường",   "SELECT * FROM GIUONG ORDER BY MaGiuong"},
            {"Dịch vụ",  "SELECT * FROM DICH_VU ORDER BY MaDV"},
            {"Tài khoản","SELECT MaTK, TenDangNhap, VaiTro, MaBS, HoatDong FROM TAI_KHOAN ORDER BY MaTK"}
        };
        String[] ten = new String[ds.length];
        for (int i = 0; i < ds.length; i++) ten[i] = ds[i][0];

        TrangDanhSach tr = new TrangDanhSach("Danh mục", ds[0][1]);
        JComboBox<String> chon = new JComboBox<>(ten);
        chon.setPreferredSize(new Dimension(180, 32));
        chon.addActionListener(e -> {
            tr.datSql(ds[chon.getSelectedIndex()][1]);
            tr.napLai();
        });
        tr.them(new JLabel("Chọn danh mục:"));
        tr.them(chon);
        cacNap.put("dm", tr::napLai);
        return tr;
    }

    /* ============================================================
       BAC SI: DUYET XUAT VIEN / PHIEU KHAM / KE DON / DICH VU
       ============================================================ */

    private String duyetXuatVien(TrangDanhSach tr) throws SQLException {
        int nv = soNguyen(tr.giaTri("MaNhapVien"));
        try (PreparedStatement ps = conn.prepareStatement("CALL sp_DuyetXuatVien(?,?)")) {
            ps.setInt(1, nv);
            ps.setInt(2, maBS);
            ps.execute();
        }
        return "Đã duyệt.\nTrạng thái đợt nhập viện chuyển sang 'Chờ xuất viện' (chờ Admin chốt).";
    }

    private JComponent manHinhPhieuKham() {
        TrangDanhSach tr = new TrangDanhSach("Phiếu khám và điều trị", SQL_DS_PHIEU);
        JTable dt = taoBang();
        JTable dv = taoBang();

        tr.bang.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            int r = tr.bang.getSelectedRow();
            if (r < 0) { xoaBang(dt); xoaBang(dv); return; }
            Object pk = tr.bang.getValueAt(r, 0);
            nap(dt, "SELECT dt.MaDon, t.TenThuoc, dt.SoLuong, dt.DonGia, dt.LieuDung FROM DON_THUOC dt "
                    + "JOIN THUOC t ON t.MaThuoc = dt.MaThuoc WHERE dt.MaPK = ? ORDER BY dt.MaDon", pk);
            nap(dv, "SELECT ct.MaCT, d.TenDV, ct.SoLuong, ct.DonGia FROM CHI_TIET_DICH_VU ct "
                    + "JOIN DICH_VU d ON d.MaDV = ct.MaDV WHERE ct.MaPK = ? ORDER BY ct.MaCT", pk);
        });

        tr.themNut("Tạo phiếu khám", () -> thucHien(this::formTaoPhieu));
        tr.themNut("Sửa chẩn đoán", () -> thucHien(() -> formSuaChanDoan(tr)));
        tr.themNut("Kê đơn thuốc",  () -> thucHien(() -> formKeDon(tr)));
        tr.themNut("Chỉ định dịch vụ", () -> thucHien(() -> formDichVu(tr)));

        JPanel duoi = new JPanel(new GridLayout(1, 2, 8, 0));
        duoi.setBackground(C_BG);
        duoi.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        duoi.add(boc("Đơn thuốc của phiếu đang chọn", dt));
        duoi.add(boc("Dịch vụ đã chỉ định", dv));

        JSplitPane sp = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tr, duoi);
        sp.setResizeWeight(0.55);
        sp.setBorder(null);
        sp.setDividerSize(8);
        sp.setBackground(C_BG);
        cacNap.put("pk", tr::napLai);
        return sp;
    }

    private String formTaoPhieu() throws SQLException {
        JComboBox<Item> bn = new JComboBox<>();
        JComboBox<Item> nv = new JComboBox<>();
        JTextField chanDoan = new JTextField(20);
        napCombo(bn, SQL_BENH_NHAN, false);
        napCombo(nv, SQL_NHAP_VIEN, true);
        if (!hoi("Tạo phiếu khám", new String[]{"Bệnh nhân:", "Đợt nhập viện:", "Chẩn đoán:"},
                new JComponent[]{bn, nv, chanDoan})) return null;
        String sql = "INSERT INTO PHIEU_KHAM (MaBN, MaBS, MaNhapVien, ChanDoan) VALUES (?,?,?,?) RETURNING MaPK";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id(bn, "bệnh nhân"));
            ps.setInt(2, maBS);
            int maNV = id(nv, "đợt nhập viện");
            if (maNV == 0) ps.setNull(3, Types.INTEGER); else ps.setInt(3, maNV);
            ps.setString(4, rong(chanDoan));
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return "Đã tạo phiếu khám, mã PK = " + rs.getInt(1);
            }
        }
    }

    private String formSuaChanDoan(TrangDanhSach tr) throws SQLException {
        int pk = soNguyen(tr.giaTri("MaPK"));
        JTextField cd = new JTextField(chuoi(tr.giaTri("ChanDoan")), 25);
        if (!hoi("Sửa chẩn đoán phiếu PK" + pk, new String[]{"Chẩn đoán:"}, new JComponent[]{cd})) return null;
        try (PreparedStatement ps = conn.prepareStatement("UPDATE PHIEU_KHAM SET ChanDoan = ? WHERE MaPK = ?")) {
            ps.setString(1, rong(cd));
            ps.setInt(2, pk);
            ps.executeUpdate();
        }
        return "Đã cập nhật chẩn đoán.";
    }

    private String formKeDon(TrangDanhSach tr) throws SQLException {
        int pk = soNguyen(tr.giaTri("MaPK"));
        JComboBox<Item> thuoc = new JComboBox<>();
        napCombo(thuoc, SQL_THUOC, false);
        JTextField sl = new JTextField("1");
        JTextField lieu = new JTextField();
        if (!hoi("Kê đơn cho phiếu PK" + pk, new String[]{"Thuốc:", "Số lượng:", "Liều dùng:"},
                new JComponent[]{thuoc, sl, lieu})) return null;
        try (PreparedStatement ps = conn.prepareStatement("CALL sp_KeDonThuoc(?,?,?,?)")) {
            ps.setInt(1, pk);
            ps.setInt(2, id(thuoc, "thuốc"));
            ps.setInt(3, so(sl, "Số lượng"));
            ps.setString(4, rong(lieu));
            ps.execute();
        }
        return "Đã kê đơn thuốc.\nTrigger đã trừ số lượng tồn trong kho.";
    }

    private String formDichVu(TrangDanhSach tr) throws SQLException {
        int pk = soNguyen(tr.giaTri("MaPK"));
        JComboBox<Item> dv = new JComboBox<>();
        napCombo(dv, SQL_DICH_VU, false);
        JTextField sl = new JTextField("1");
        if (!hoi("Chỉ định dịch vụ cho phiếu PK" + pk, new String[]{"Dịch vụ:", "Số lượng:"},
                new JComponent[]{dv, sl})) return null;
        try (PreparedStatement ps = conn.prepareStatement("CALL sp_ChiDinhDichVu(?,?,?)")) {
            ps.setInt(1, pk);
            ps.setInt(2, id(dv, "dịch vụ"));
            ps.setInt(3, so(sl, "Số lượng"));
            ps.execute();
        }
        return "Đã chỉ định dịch vụ.";
    }

    /* ============================================================
       BAO CAO (khoaLoc = null: toan vien - Admin; co gia tri: chi khoa cua bac si)
       ============================================================ */

    private JComponent manHinhBaoCao(Integer khoaLoc) {
        JTextField tu  = new JTextField("2000-01-01", 10);
        JTextField den = new JTextField(java.time.LocalDate.now().toString(), 10);
        JTable bang = taoBang();

        JPanel tren = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        tren.setBackground(C_BG);
        tren.add(new JLabel("Từ ngày:"));
        tren.add(tu);
        tren.add(new JLabel("Đến ngày:"));
        tren.add(den);

        JButton b1 = secondaryButton("Doanh thu theo khoa");
        b1.addActionListener(e -> thucHien(() -> {
            nap(bang, "SELECT * FROM sp_BaoCaoDoanhThuTheoKhoa(?,?,CAST(? AS INT))",
                    ngayBatBuoc(tu, "Từ ngày"), ngayBatBuoc(den, "Đến ngày"), khoaLoc);
            return null;
        }));
        JButton b2 = secondaryButton("Doanh thu theo dịch vụ");
        b2.addActionListener(e -> thucHien(() -> {
            nap(bang, "SELECT * FROM sp_BaoCaoDoanhThuTheoDichVu(?,?,CAST(? AS INT))",
                    ngayBatBuoc(tu, "Từ ngày"), ngayBatBuoc(den, "Đến ngày"), khoaLoc);
            return null;
        }));
        JButton b3 = secondaryButton("Bệnh nhân đang điều trị");
        b3.addActionListener(e -> thucHien(() -> {
            if (khoaLoc == null) {
                nap(bang, "SELECT * FROM vw_BenhNhanDangDieuTriTheoKhoa ORDER BY MaKhoa");
            } else {
                nap(bang, "SELECT * FROM vw_BenhNhanDangDieuTriTheoKhoa WHERE MaKhoa = ?", khoaLoc);
            }
            return null;
        }));
        tren.add(b1);
        tren.add(b2);
        tren.add(b3);

        JLabel tt = new JLabel(khoaLoc == null ? "Báo cáo toàn viện" : "Báo cáo khoa của tôi");
        tt.setFont(F_SECTION);
        tt.setForeground(C_TEXT);
        tt.setBorder(BorderFactory.createEmptyBorder(0, 4, 4, 0));

        JPanel dau = new JPanel(new BorderLayout());
        dau.setBackground(C_BG);
        dau.add(tt, BorderLayout.NORTH);
        dau.add(tren, BorderLayout.CENTER);

        JScrollPane sp = new JScrollPane(bang);
        sp.setBorder(BorderFactory.createLineBorder(C_BORDER));
        sp.getViewport().setBackground(Color.WHITE);

        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(C_BG);
        p.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        p.add(dau, BorderLayout.NORTH);
        p.add(sp, BorderLayout.CENTER);
        return p;
    }

    /* ============================================================
       CAU SQL DUNG CHUNG (khong doi)
       ============================================================ */

    private static final String SQL_DS_BENH_NHAN =
            "SELECT MaBN, HoTen, NgaySinh, GioiTinh, DiaChi, SoDienThoai, MaTheBHYT, TyLeBHYT FROM BENH_NHAN "
            + "WHERE HoTen NOT LIKE 'Bệnh nhân %' ORDER BY MaBN LIMIT 1000";

    private static final String SQL_DS_PHIEU =
            "SELECT pk.MaPK, pk.NgayKham, bn.HoTen AS BenhNhan, bs.HoTen AS BacSi, pk.MaNhapVien, pk.ChanDoan "
            + "FROM PHIEU_KHAM pk JOIN BENH_NHAN bn ON bn.MaBN = pk.MaBN JOIN BAC_SI bs ON bs.MaBS = pk.MaBS "
            + "WHERE pk.ChanDoan IS DISTINCT FROM 'Dữ liệu mẫu hiệu năng' ORDER BY pk.MaPK DESC LIMIT 500";

    private static final String SQL_BENH_NHAN =
            "SELECT MaBN, MaBN || ' - ' || HoTen || ' (BHYT ' || TyLeBHYT || '%)' FROM BENH_NHAN "
            + "WHERE HoTen NOT LIKE 'Bệnh nhân %' ORDER BY MaBN LIMIT 500";

    private static final String SQL_KHOA =
            "SELECT MaKhoa, MaKhoa || ' - ' || TenKhoa FROM KHOA ORDER BY MaKhoa";

    private static final String SQL_GIUONG =
            "SELECT g.MaGiuong, g.MaGiuong || ' - Khoa ' || k.TenKhoa || ' / ' || p.TenPhong || ' / ' "
            + "|| g.TenGiuong || ' [' || g.TrangThai || ']' "
            + "FROM GIUONG g JOIN PHONG p ON p.MaPhong = g.MaPhong JOIN KHOA k ON k.MaKhoa = p.MaKhoa "
            + "ORDER BY g.MaGiuong";

    private static final String SQL_NHAP_VIEN =
            "SELECT nv.MaNhapVien, 'NV' || nv.MaNhapVien || ' - ' || bn.HoTen || ' - khoa ' || k.TenKhoa "
            + "|| ' [' || nv.TrangThai || ']' "
            + "FROM NHAP_VIEN nv JOIN BENH_NHAN bn ON bn.MaBN = nv.MaBN JOIN KHOA k ON k.MaKhoa = nv.MaKhoa "
            + "WHERE bn.HoTen NOT LIKE 'Bệnh nhân %' ORDER BY nv.MaNhapVien LIMIT 500";

    private static final String SQL_THUOC =
            "SELECT MaThuoc, MaThuoc || ' - ' || TenThuoc || ' (tồn ' || SoLuongTon || ')' FROM THUOC ORDER BY MaThuoc";

    private static final String SQL_DICH_VU =
            "SELECT MaDV, MaDV || ' - ' || TenDV || ' (' || DonGia || 'đ)' FROM DICH_VU ORDER BY MaDV";

    /* ============================================================ */

    private static void applyTheme() {
        Enumeration<Object> keys = UIManager.getDefaults().keys();
        while (keys.hasMoreElements()) {
            Object k = keys.nextElement();
            if (UIManager.get(k) instanceof FontUIResource) {
                UIManager.put(k, new FontUIResource(F_BASE));
            }
        }
        Border fieldBorder = BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(C_BORDER),
                BorderFactory.createEmptyBorder(6, 10, 6, 10));
        UIManager.put("TextField.border", fieldBorder);
        UIManager.put("PasswordField.border", fieldBorder);
        UIManager.put("FormattedTextField.border", fieldBorder);
        UIManager.put("ComboBox.background", Color.WHITE);
        UIManager.put("Panel.background", Color.WHITE);
        UIManager.put("Label.foreground", C_TEXT);
        UIManager.put("ScrollPane.border", BorderFactory.createEmptyBorder());
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) { }
        applyTheme();
        SwingUtilities.invokeLater(() -> new DemoBenhVien().setVisible(true));
    }
}
