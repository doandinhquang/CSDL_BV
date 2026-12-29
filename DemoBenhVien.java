package com.mycompany.demobenhvien;

import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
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
import java.sql.Timestamp;
import java.sql.Types;
import java.text.DecimalFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Vector;
import java.util.regex.Pattern;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.FontUIResource;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableModel;
import javax.swing.table.TableRowSorter;
import org.postgresql.util.PSQLException;

/**
 * DEMO QUAN LY BENH VIEN - giao dien nang cap (sidebar, the thong ke, bang
 * zebra, nut bo goc, toast). Logic nghiep vu va cac loi goi CSDL giu nguyen:
 * sp_DangNhap, sp_KeDonThuoc, sp_ChiDinhDichVu, sp_DuyetXuatVien, sp_XuatVien,
 * cac ham bao cao, fn_BenhNhanTheoKhoa...
 *
 * Dang nhap 2 buoc: login_dangnhap (chi goi sp_DangNhap) -> login_admin /
 * login_bacsi theo vai tro. Tuy chon: them thu vien FlatLaf
 * (com.formdev:flatlaf) vao pom.xml de co giao dien phang hien dai hon; neu
 * khong co thi chuong trinh van chay binh thuong bang giao dien mac dinh.
 */
public class DemoBenhVien extends JFrame {

    private static final String PASS_ADMIN = "Admin@2026#BV";
    private static final String PASS_BACSI = "BacSi@2026#BV";
    private static final String PASS_DANGNHAP = "DangNhap@2026#BV";

    // ---- bang mau ----
    private static final Color NAVY = new Color(0x12263F);
    private static final Color XANH = new Color(0x1F5FBF);
    private static final Color XANH_DAM = new Color(0x184C99);
    private static final Color XANH_NHAT = new Color(0xD6E4FF);
    private static final Color NEN = new Color(0xF4F6FA);
    private static final Color CHU = new Color(0x1F2937);
    private static final Color CHU_PHU = new Color(0x64748B);
    private static final Color VIEN = new Color(0xDDE3EC);
    private static final Color LUC = new Color(0x2E7D32);
    private static final Color DO = new Color(0xC62828);
    private static final Color CAM = new Color(0xB26A00);

    private static final Font F_THUONG = new Font("Segoe UI", Font.PLAIN, 13);
    private static final Font F_DAM = new Font("Segoe UI", Font.BOLD, 13);
    private static final Font F_NHO = new Font("Segoe UI", Font.PLAIN, 12);
    private static final Font F_TIEUDE = new Font("Segoe UI", Font.BOLD, 22);
    private static final Font F_MUC = new Font("Segoe UI", Font.BOLD, 15);

    private static final DateTimeFormatter FMT_NGAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FMT_NGAYGIO = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final Set<String> COT_TIEN = new HashSet<>(Arrays.asList(
            "tongtien", "dongia", "dongiangay", "sotien", "sotienbhyt", "sotienbenhnhantra",
            "doanhthu", "tongdoanhthu", "bhytchitra", "benhnhantra"));

    /**
     * Mot lua chon trong combobox: id + nhan hien thi.
     */
    static class Item {

        final int id;
        final String label;

        Item(int id, String label) {
            this.id = id;
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /**
     * Mot thao tac CSDL; tra ve thong bao thanh cong, hoac null neu khong can
     * thong bao (vd: bam Huy).
     */
    interface HanhDong {

        String chay() throws Exception;
    }

    // ---- trang thai dang nhap ----
    private Connection conn;
    private String url;
    private String tenDangNhap, vaiTro, hoTen, chucVu, loginDangDung;
    private Integer maBS, maKhoa;

    // ---- khung giao dien ----
    private final CardLayout goc = new CardLayout();
    private final JPanel gocPanel = new JPanel(goc);
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final JPanel thanhMenu = new JPanel();
    private final JLabel nhanNguoiDung = new JLabel();
    private final JLabel nhanVaiTro = new JLabel();
    private final JLabel nhanTrangThai = new JLabel("Sẵn sàng");
    private final JLabel nhanKetNoi = new JLabel();
    private ButtonGroup nhomMuc = new ButtonGroup();
    private NutMenu nutDau;
    private final Map<String, Runnable> cacNap = new HashMap<>();
    private String hienTai = "";

    // ---- man hinh dang nhap ----
    private final JTextField txtUser = new JTextField("admin", 14);
    private final JPasswordField txtPass = new JPasswordField(14);
    private final JTextField txtHost = new JTextField("localhost", 14);
    private final JTextField txtPort = new JTextField("5432", 14);
    private final JTextField txtDb = new JTextField("quanlybenhvien", 14);

    public DemoBenhVien() {
        super("Quản lý bệnh viện");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1280, 780);
        setMinimumSize(new Dimension(1100, 680));
        setLocationRelativeTo(null);
        gocPanel.add(taoManDangNhap(), "login");
        gocPanel.add(taoKhungChinh(), "main");
        setContentPane(gocPanel);
        goc.show(gocPanel, "login");
    }

    /* ============================================================
       THANH PHAN GIAO DIEN TUY CHINH
       ============================================================ */
    /**
     * Nut bo goc: CHINH (xanh), PHU (vien xam), NGUY_HIEM (do), TRONG (chi
     * chu).
     */
    static class NutBam extends JButton {

        enum Loai {
            CHINH, PHU, NGUY_HIEM, TRONG
        }
        private final Loai loai;
        private boolean hover, nhan;

        NutBam(String ten, Loai loai) {
            super(ten);
            this.loai = loai;
            setFont(F_DAM);
            setFocusPainted(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(8, 16, 8, 16));
            setForeground(loai == Loai.CHINH || loai == Loai.NGUY_HIEM ? Color.WHITE
                    : loai == Loai.TRONG ? XANH : CHU);
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    nhan = false;
                    repaint();
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    nhan = true;
                    repaint();
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    nhan = false;
                    repaint();
                }
            });
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            return new Dimension(d.width, Math.max(d.height, 36));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color bg;
            Color vien = null;
            switch (loai) {
                case CHINH:
                    bg = nhan ? XANH_DAM : hover ? new Color(0x2A6FD6) : XANH;
                    break;
                case NGUY_HIEM:
                    bg = nhan ? new Color(0x9E1F1F) : hover ? new Color(0xD93636) : DO;
                    break;
                case TRONG:
                    bg = hover ? new Color(0xEAF1FD) : new Color(0, 0, 0, 0);
                    break;
                default:
                    bg = nhan ? new Color(0xE2E8F0) : hover ? new Color(0xF1F5F9) : Color.WHITE;
                    vien = new Color(0xC5CEDB);
            }
            if (!isEnabled()) {
                bg = new Color(0xE5E7EB);
            }
            g2.setColor(bg);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
            if (vien != null) {
                g2.setColor(vien);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /**
     * Muc menu ben trai.
     */
    static class NutMenu extends JToggleButton {

        private static final Color CHU_MENU = new Color(0xC9D6EA);
        private boolean hover;

        NutMenu(String ten) {
            super(ten);
            setFont(F_THUONG.deriveFont(14f));
            setForeground(CHU_MENU);
            setHorizontalAlignment(SwingConstants.LEFT);
            setFocusPainted(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
            setBorder(new EmptyBorder(0, 28, 0, 12));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
            setPreferredSize(new Dimension(200, 42));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }
            });
            addItemListener(e -> {
                setForeground(isSelected() ? Color.WHITE : CHU_MENU);
                setFont(isSelected() ? F_DAM.deriveFont(14f) : F_THUONG.deriveFont(14f));
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (isSelected()) {
                g2.setColor(new Color(255, 255, 255, 32));
                g2.fillRoundRect(10, 3, getWidth() - 20, getHeight() - 6, 10, 10);
                g2.setColor(new Color(0x4DA3FF));
                g2.fillRoundRect(10, 11, 4, getHeight() - 22, 4, 4);
            } else if (hover) {
                g2.setColor(new Color(255, 255, 255, 16));
                g2.fillRoundRect(10, 3, getWidth() - 20, getHeight() - 6, 10, 10);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /**
     * The (card) trang bo goc.
     */
    static class The extends JPanel {

        The(LayoutManager lm) {
            super(lm);
            setOpaque(false);
            setBorder(new EmptyBorder(4, 4, 4, 4));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(Color.WHITE);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
            g2.setColor(VIEN);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /**
     * The thong ke: tieu de nho, con so lon, ghi chu.
     */
    static class TheSo extends The {

        private final JLabel giaTri = new JLabel("–");

        TheSo(String tieuDe, String ghiChu, Color mau) {
            super(new BorderLayout(0, 4));
            setBorder(new EmptyBorder(14, 18, 14, 18));
            JLabel t = new JLabel(tieuDe.toUpperCase());
            t.setFont(F_NHO.deriveFont(Font.BOLD, 11.5f));
            t.setForeground(CHU_PHU);
            giaTri.setFont(new Font("Segoe UI", Font.BOLD, 30));
            giaTri.setForeground(mau);
            JLabel g = new JLabel(ghiChu);
            g.setFont(F_NHO);
            g.setForeground(CHU_PHU);
            add(t, BorderLayout.NORTH);
            add(giaTri, BorderLayout.CENTER);
            add(g, BorderLayout.SOUTH);
        }

        void datGiaTri(String s) {
            giaTri.setText(s);
        }
    }

    /**
     * O tim kiem co chu goi y.
     */
    static class OTim extends JTextField {

        private final String goiY;

        OTim(String goiY, int cot) {
            super(cot);
            this.goiY = goiY;
            kieuO(this);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (getText().isEmpty() && !isFocusOwner()) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setColor(new Color(0x94A3B8));
                g2.setFont(getFont());
                Insets in = getInsets();
                g2.drawString(goiY, in.left, getHeight() / 2 + g2.getFontMetrics().getAscent() / 2 - 2);
                g2.dispose();
            }
        }
    }

    /**
     * Logo chu thap tren nen trang bo goc.
     */
    static class Logo extends JComponent {

        Logo() {
            setPreferredSize(new Dimension(56, 56));
            setMaximumSize(new Dimension(56, 56));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(Color.WHITE);
            g2.fillRoundRect(0, 0, 55, 55, 16, 16);
            g2.setColor(XANH);
            g2.fillRoundRect(23, 11, 10, 33, 4, 4);
            g2.fillRoundRect(11, 23, 33, 10, 4, 4);
            g2.dispose();
        }
    }

    /**
     * Thong bao nhanh (toast) goc duoi ben phai.
     */
    static class Toast {

        static void hien(JFrame f, String msg, boolean ok) {
            if (!f.isShowing()) {
                return;
            }
            JWindow w = new JWindow(f);
            w.setFocusableWindowState(false);
            JPanel p = new JPanel(new BorderLayout(10, 0));
            p.setBackground(Color.WHITE);
            Color mau = ok ? LUC : DO;
            p.setBorder(BorderFactory.createCompoundBorder(
                    new LineBorder(VIEN, 1),
                    BorderFactory.createCompoundBorder(
                            BorderFactory.createMatteBorder(0, 5, 0, 0, mau),
                            new EmptyBorder(12, 14, 12, 18))));
            JLabel l = new JLabel("<html><div style='width:280px'>" + esc(msg) + "</div></html>");
            l.setFont(F_THUONG);
            l.setForeground(CHU);
            p.add(l, BorderLayout.CENTER);
            w.setContentPane(p);
            w.pack();
            Point lc = f.getLocationOnScreen();
            w.setLocation(lc.x + f.getWidth() - w.getWidth() - 28, lc.y + f.getHeight() - w.getHeight() - 56);
            w.setVisible(true);
            javax.swing.Timer t = new javax.swing.Timer(2800, e -> w.dispose());
            t.setRepeats(false);
            t.start();
        }
    }

    static String esc(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
    }

    /**
     * Ke vien bo goc + doi mau khi duoc chon, dung cho o nhap lieu.
     */
    static void kieuO(JTextField t) {
        t.setFont(F_THUONG.deriveFont(14f));
        t.setBorder(boVien(VIEN));
        t.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                t.setBorder(boVien(XANH));
            }

            @Override
            public void focusLost(FocusEvent e) {
                t.setBorder(boVien(VIEN));
            }
        });
    }

    private static javax.swing.border.Border boVien(Color c) {
        return BorderFactory.createCompoundBorder(new LineBorder(c, 1, true), new EmptyBorder(7, 11, 7, 11));
    }

    /**
     * Hien thi o bang: zebra, can le theo kieu du lieu, dinh dang tien/ngay,
     * mau trang thai.
     */
    static class RendererO extends DefaultTableCellRenderer {

        private final DecimalFormat tien = new DecimalFormat("#,###");

        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c) {
            String col = t.getColumnName(c).toLowerCase();
            String text;
            int can = SwingConstants.LEFT;
            Color fg = CHU;
            Font f = F_THUONG;
            if (v == null) {
                text = "–";
                fg = new Color(0x94A3B8);
                can = SwingConstants.CENTER;
            } else if (v instanceof Timestamp) {
                text = ((Timestamp) v).toLocalDateTime().format(FMT_NGAYGIO);
            } else if (v instanceof java.sql.Date) {
                text = ((java.sql.Date) v).toLocalDate().format(FMT_NGAY);
            } else if (v instanceof Boolean) {
                text = (Boolean) v ? "Có" : "Không";
                can = SwingConstants.CENTER;
            } else if (v instanceof Number) {
                if (COT_TIEN.contains(col)) {
                    text = tien.format(v);
                    can = SwingConstants.RIGHT;
                } else {
                    text = v.toString();
                    can = SwingConstants.CENTER;
                }
            } else {
                text = v.toString();
            }
            if (v != null && col.equals("trangthai")) {
                f = F_DAM;
                switch (text) {
                    case "Đang điều trị":
                        fg = XANH;
                        break;
                    case "Chờ xuất viện":
                    case "Chưa thanh toán":
                        fg = CAM;
                        break;
                    case "Đã xuất viện":
                        fg = new Color(0x607080);
                        break;
                    case "Trống":
                    case "Đã thanh toán":
                        fg = LUC;
                        break;
                    case "Đang sử dụng":
                        fg = DO;
                        break;
                    default:
                        break;
                }
            }
            super.getTableCellRendererComponent(t, text, sel, foc, r, c);
            setHorizontalAlignment(can);
            setBorder(new EmptyBorder(0, 10, 0, 10));
            setFont(f);
            if (sel) {
                setBackground(XANH_NHAT);
                setForeground(CHU);
            } else {
                setBackground(r % 2 == 0 ? Color.WHITE : new Color(0xF8FAFD));
                setForeground(fg);
            }
            return this;
        }
    }

    /* ============================================================
       DANG NHAP / DANG XUAT
       ============================================================ */
    private JPanel taoManDangNhap() {
        JPanel p = new JPanel(new GridLayout(1, 2));
        p.add(taoPanelThuongHieu());
        p.add(taoPanelForm());
        return p;
    }

    private JPanel taoPanelThuongHieu() {
        JPanel trai = new JPanel(new GridBagLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(0, 0, new Color(0x0B1B30), getWidth(), getHeight(), new Color(0x1F5FBF)));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(new Color(255, 255, 255, 18));
                g2.fillOval(-90, getHeight() - 280, 340, 340);
                g2.fillOval(getWidth() - 190, -100, 300, 300);
                g2.dispose();
            }
        };
        JPanel box = new JPanel();
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        Logo logo = new Logo();
        logo.setAlignmentX(Component.LEFT_ALIGNMENT);
        box.add(logo);
        box.add(Box.createVerticalStrut(26));
        box.add(nhanTrang("QUẢN LÝ", 34, Font.BOLD, Color.WHITE));
        box.add(nhanTrang("BỆNH VIỆN", 34, Font.BOLD, Color.WHITE));
        box.add(Box.createVerticalStrut(10));
        box.add(nhanTrang("Hệ thống quản lý khám và điều trị nội trú", 15, Font.PLAIN, new Color(0xC9D6EA)));
        box.add(Box.createVerticalStrut(34));
        String[] y = {"Trigger tự động: giường, kho thuốc, BHYT",
            "Giao dịch an toàn: duyệt xuất viện, lập hóa đơn",
            "Phân quyền theo vai trò trên PostgreSQL"};
        for (String s : y) {
            box.add(nhanTrang("●  " + s, 14, Font.PLAIN, Color.WHITE));
            box.add(Box.createVerticalStrut(10));
        }
        box.add(Box.createVerticalStrut(40));
        box.add(nhanTrang("Nhóm 3 – Đề 1  ·  Đồ án Cơ sở dữ liệu", 12, Font.PLAIN, new Color(0x9FB4D3)));
        trai.add(box);
        return trai;
    }

    private JLabel nhanTrang(String s, int co, int kieu, Color mau) {
        JLabel l = new JLabel(s);
        l.setFont(new Font("Segoe UI", kieu, co));
        l.setForeground(mau);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private JPanel taoPanelForm() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBackground(Color.WHITE);
        JPanel f = new JPanel();
        f.setOpaque(false);
        f.setLayout(new BoxLayout(f, BoxLayout.Y_AXIS));
        f.setPreferredSize(new Dimension(380, 520));

        JLabel t = new JLabel("Đăng nhập");
        t.setFont(new Font("Segoe UI", Font.BOLD, 28));
        t.setForeground(NAVY);
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel st = new JLabel("Nhập tài khoản được cấp để tiếp tục");
        st.setFont(F_THUONG.deriveFont(14f));
        st.setForeground(CHU_PHU);
        st.setAlignmentX(Component.LEFT_ALIGNMENT);
        f.add(t);
        f.add(Box.createVerticalStrut(4));
        f.add(st);
        f.add(Box.createVerticalStrut(26));

        f.add(oNhap("Tên đăng nhập", txtUser));
        f.add(Box.createVerticalStrut(14));
        f.add(oNhap("Mật khẩu", txtPass));
        f.add(Box.createVerticalStrut(22));

        NutBam nut = new NutBam("Đăng nhập", NutBam.Loai.CHINH);
        nut.setFont(F_DAM.deriveFont(14f));
        nut.setAlignmentX(Component.LEFT_ALIGNMENT);
        nut.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        nut.setPreferredSize(new Dimension(380, 42));
        f.add(nut);
        f.add(Box.createVerticalStrut(8));

        // cai dat ket noi (thu gon)
        JPanel kn = new JPanel();
        kn.setOpaque(false);
        kn.setLayout(new BoxLayout(kn, BoxLayout.Y_AXIS));
        kn.setAlignmentX(Component.LEFT_ALIGNMENT);
        kn.add(oNhap("Máy chủ (host)", txtHost));
        kn.add(Box.createVerticalStrut(8));
        kn.add(oNhap("Cổng (port)", txtPort));
        kn.add(Box.createVerticalStrut(8));
        kn.add(oNhap("Database", txtDb));
        kn.setVisible(false);
        NutBam cd = new NutBam("Cài đặt kết nối ▾", NutBam.Loai.TRONG);
        cd.setAlignmentX(Component.LEFT_ALIGNMENT);
        cd.addActionListener(e -> {
            kn.setVisible(!kn.isVisible());
            cd.setText(kn.isVisible() ? "Cài đặt kết nối ▴" : "Cài đặt kết nối ▾");
            f.revalidate();
        });
        f.add(cd);
        f.add(kn);
        f.add(Box.createVerticalStrut(14));

        JLabel goiY = new JLabel("<html><div style='width:330px'><b>Tài khoản mẫu</b> (mật khẩu 123456)<br>"
                + "admin: Admin<br>bs_quan: Trưởng khoa Nội<br>bs_ha: Bác sĩ điều trị khoa Nội</div></html>");
        goiY.setFont(F_NHO);
        goiY.setForeground(CHU_PHU);
        goiY.setOpaque(true);
        goiY.setBackground(new Color(0xF1F5F9));
        goiY.setBorder(new EmptyBorder(10, 12, 10, 12));
        goiY.setAlignmentX(Component.LEFT_ALIGNMENT);
        f.add(goiY);

        nut.addActionListener(e -> dangNhap());
        txtPass.addActionListener(e -> dangNhap());
        txtUser.addActionListener(e -> txtPass.requestFocusInWindow());
        p.add(f);
        return p;
    }

    private JPanel oNhap(String nhan, JTextField o) {
        kieuO(o);
        o.setPreferredSize(new Dimension(380, 40));
        o.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        JLabel l = new JLabel(nhan);
        l.setFont(F_DAM);
        l.setForeground(CHU);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        o.setAlignmentX(Component.LEFT_ALIGNMENT);
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(l);
        p.add(Box.createVerticalStrut(5));
        p.add(o);
        return p;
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
            try (Connection c = DriverManager.getConnection(url, "login_dangnhap", PASS_DANGNHAP); PreparedStatement ps = c.prepareStatement("SELECT * FROM sp_DangNhap(?,?)")) {
                ps.setString(1, user);
                ps.setString(2, bam(pass));
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        JOptionPane.showMessageDialog(this, "Sai tên đăng nhập hoặc mật khẩu\n(hoặc tài khoản đã bị khóa).",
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
            loginDangDung = admin ? "login_admin" : "login_bacsi";
            conn = DriverManager.getConnection(url, loginDangDung, admin ? PASS_ADMIN : PASS_BACSI);
            vaoHeThong();
        } catch (SQLException ex) {
            hienLoi(ex);
        }
    }

    private void dangXuat() {
        try {
            if (conn != null) {
                conn.close();
            }
        } catch (SQLException ignored) {
        }
        conn = null;
        txtPass.setText("");
        goc.show(gocPanel, "login");
    }

    private String bam(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] b = md.digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte x : b) {
                sb.append(String.format("%02x", x));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /* ============================================================
       KHUNG CHINH: SIDEBAR + NOI DUNG + THANH TRANG THAI
       ============================================================ */
    private JPanel taoKhungChinh() {
        JPanel main = new JPanel(new BorderLayout());

        // ---- sidebar ----
        JPanel side = new JPanel(new BorderLayout());
        side.setBackground(NAVY);
        side.setPreferredSize(new Dimension(236, 100));

        JPanel dau = new JPanel();
        dau.setOpaque(false);
        dau.setLayout(new BoxLayout(dau, BoxLayout.Y_AXIS));
        dau.setBorder(new EmptyBorder(22, 22, 18, 12));
        JLabel ten = new JLabel("QUẢN LÝ BỆNH VIỆN");
        ten.setFont(new Font("Segoe UI", Font.BOLD, 16));
        ten.setForeground(Color.WHITE);
        JLabel phu = new JLabel("Hệ thống nội trú");
        phu.setFont(F_NHO);
        phu.setForeground(new Color(0x8FA6C7));
        dau.add(ten);
        dau.add(Box.createVerticalStrut(2));
        dau.add(phu);

        thanhMenu.setLayout(new BoxLayout(thanhMenu, BoxLayout.Y_AXIS));
        thanhMenu.setOpaque(false);

        JPanel duoi = new JPanel();
        duoi.setOpaque(false);
        duoi.setLayout(new BoxLayout(duoi, BoxLayout.Y_AXIS));
        duoi.setBorder(new EmptyBorder(14, 18, 18, 18));
        nhanNguoiDung.setFont(F_DAM.deriveFont(14f));
        nhanNguoiDung.setForeground(Color.WHITE);
        nhanVaiTro.setFont(F_NHO);
        nhanVaiTro.setForeground(new Color(0x8FA6C7));
        NutBam dx = new NutBam("Đăng xuất", NutBam.Loai.PHU);
        dx.addActionListener(e -> dangXuat());
        dx.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        dx.setAlignmentX(Component.LEFT_ALIGNMENT);
        nhanNguoiDung.setAlignmentX(Component.LEFT_ALIGNMENT);
        nhanVaiTro.setAlignmentX(Component.LEFT_ALIGNMENT);
        duoi.add(nhanNguoiDung);
        duoi.add(Box.createVerticalStrut(2));
        duoi.add(nhanVaiTro);
        duoi.add(Box.createVerticalStrut(12));
        duoi.add(dx);

        side.add(dau, BorderLayout.NORTH);
        side.add(thanhMenu, BorderLayout.CENTER);
        side.add(duoi, BorderLayout.SOUTH);

        // ---- noi dung + thanh trang thai ----
        content.setBackground(NEN);
        JPanel tt = new JPanel(new BorderLayout());
        tt.setBackground(Color.WHITE);
        tt.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, VIEN), new EmptyBorder(6, 18, 6, 18)));
        nhanTrangThai.setFont(F_NHO);
        nhanTrangThai.setForeground(CHU_PHU);
        nhanKetNoi.setFont(F_NHO);
        nhanKetNoi.setForeground(CHU_PHU);
        tt.add(nhanTrangThai, BorderLayout.WEST);
        tt.add(nhanKetNoi, BorderLayout.EAST);

        JPanel phai = new JPanel(new BorderLayout());
        phai.add(content, BorderLayout.CENTER);
        phai.add(tt, BorderLayout.SOUTH);

        main.add(side, BorderLayout.WEST);
        main.add(phai, BorderLayout.CENTER);
        return main;
    }

    private void themMuc(String ten, String ma, JComponent p, Runnable nap) {
        content.add(p, ma);
        if (nap != null) {
            cacNap.put(ma, nap);
        }
        NutMenu b = new NutMenu(ten);
        nhomMuc.add(b);
        thanhMenu.add(b);
        b.addActionListener(e -> hien(ma));
        if (nutDau == null) {
            nutDau = b;
        }
    }

    private void hien(String ma) {
        hienTai = ma;
        Runnable r = cacNap.get(ma);
        if (r != null) {
            r.run();
        }
        cards.show(content, ma);
    }

    private void datTrangThai(String s) {
        nhanTrangThai.setText(s);
    }

    private void vaoHeThong() {
        thanhMenu.removeAll();
        content.removeAll();
        cacNap.clear();
        nhomMuc = new ButtonGroup();
        nutDau = null;

        boolean admin = "Admin".equals(vaiTro);
        nhanKetNoi.setText("Kết nối: " + loginDangDung + " @ " + txtHost.getText().trim() + ":"
                + txtPort.getText().trim() + "/" + txtDb.getText().trim());
        datTrangThai("Sẵn sàng");
        if (admin) {
            nhanNguoiDung.setText("Quản trị viên");
            nhanVaiTro.setText("Tài khoản: " + tenDangNhap + "  ·  Admin");

            themMuc("Tổng quan", "tq", manHinhTongQuan(true), cacNap.get("tq"));

            TrangDanhSach bn = new TrangDanhSach("Quản lý bệnh nhân", SQL_DS_BENH_NHAN);
            bn.themNut("+ Thêm bệnh nhân", NutBam.Loai.CHINH, () -> thucHien(() -> formBenhNhan(bn, false)));
            bn.themNut("Sửa", () -> thucHien(() -> formBenhNhan(bn, true)));
            bn.themNut("Xóa", NutBam.Loai.NGUY_HIEM, () -> thucHien(() -> xoaBenhNhan(bn)));
            themMuc("Bệnh nhân", "bn", bn, bn::napLai);

            TrangDanhSach nv = new TrangDanhSach("Nhập viện / xuất viện",
                    "SELECT * FROM vw_DanhSachBenhNhanTheoKhoa ORDER BY MaNhapVien DESC");
            nv.themNut("+ Nhập viện mới", NutBam.Loai.CHINH, () -> thucHien(this::formNhapVien));
            nv.themNut("Chuyển giường", () -> thucHien(() -> formChuyenGiuong(nv)));
            nv.themNut("Chốt xuất viện + lập hóa đơn", NutBam.Loai.NGUY_HIEM, () -> thucHien(() -> chotXuatVien(nv)));
            themMuc("Nhập viện", "nv", nv, nv::napLai);

            themMuc("Hóa đơn", "hd", manHinhHoaDon(), cacNap.get("hd"));

            TrangDanhSach thuoc = new TrangDanhSach("Thuốc và kho", "SELECT * FROM THUOC ORDER BY MaThuoc");
            thuoc.themNut("+ Thêm thuốc", NutBam.Loai.CHINH, () -> thucHien(this::formThemThuoc));
            thuoc.themNut("Nhập kho", () -> thucHien(() -> formNhapKho(thuoc)));
            themMuc("Thuốc & kho", "thuoc", thuoc, thuoc::napLai);
            TrangDanhSach giuong = new TrangDanhSach("Giường bệnh",
                    "SELECT g.MaGiuong, g.TenGiuong, p.TenPhong, k.TenKhoa, "
                    + "g.DonGiaNgay, g.TrangThai "
                    + "FROM GIUONG g "
                    + "JOIN PHONG p ON p.MaPhong = g.MaPhong "
                    + "JOIN KHOA k ON k.MaKhoa = p.MaKhoa "
                    + "ORDER BY g.MaGiuong");
            giuong.themNut("+ Thêm giường", NutBam.Loai.CHINH, () -> thucHien(() -> formThemGiuong(giuong)));
            giuong.themNut("Sửa", () -> thucHien(() -> formSuaGiuong(giuong)));
            giuong.themNut("Xóa", NutBam.Loai.NGUY_HIEM, () -> thucHien(() -> xoaGiuong(giuong)));
            themMuc("Giường", "giuong", giuong, giuong::napLai);

            themMuc("Danh mục", "dm", manHinhDanhMuc(), cacNap.get("dm"));
            themMuc("Báo cáo", "bc", manHinhBaoCao(null), null);
        } else {
            nhanNguoiDung.setText(hoTen);
            nhanVaiTro.setText(chucVu + "  ·  " + tenDangNhap);

            themMuc("Tổng quan", "tq", manHinhTongQuan(false), cacNap.get("tq"));

            TrangDanhSach bn = new TrangDanhSach("Bệnh nhân khoa tôi",
                    "SELECT * FROM fn_BenhNhanTheoKhoa(?) ORDER BY MaNhapVien DESC", maKhoa);
            bn.themNut("Duyệt xuất viện (Trưởng khoa)", NutBam.Loai.CHINH, () -> thucHien(() -> duyetXuatVien(bn)));
            themMuc("Bệnh nhân khoa tôi", "bn", bn, bn::napLai);

            themMuc("Phiếu khám", "pk", manHinhPhieuKham(), cacNap.get("pk"));

            TrangDanhSach thuoc = new TrangDanhSach("Tra cứu thuốc và tồn kho",
                    "SELECT * FROM THUOC ORDER BY MaThuoc");
            themMuc("Thuốc", "thuoc", thuoc, thuoc::napLai);

            themMuc("Báo cáo khoa", "bc", manHinhBaoCao(maKhoa), null);
        }

        thanhMenu.revalidate();
        thanhMenu.repaint();
        goc.show(gocPanel, "main");
        if (nutDau != null) {
            nutDau.doClick();
        }
    }

    /* ============================================================
       TIEN ICH CHUNG
       ============================================================ */
    /**
     * Chay 1 thao tac: hien THANH CONG hoac LOI (do rang buoc / trigger / phan
     * quyen chan).
     */
    private void thucHien(HanhDong hd) {
        if (conn == null) {
            JOptionPane.showMessageDialog(this, "Chưa kết nối CSDL.", "Thông báo", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            String kq = hd.chay();
            if (kq != null) {
                baoThanhCong(kq);
                Runnable r = cacNap.get(hienTai);
                if (r != null) {
                    r.run();
                }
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

    private void baoThanhCong(String kq) {
        datTrangThai("✔ " + kq.split("\n")[0]);
        if (kq.length() <= 90 && !kq.contains("\n")) {
            Toast.hien(this, kq, true);
        } else {
            JLabel l = new JLabel("<html><div style='width:380px'>" + esc(kq) + "</div></html>");
            l.setFont(F_THUONG.deriveFont(14f));
            JOptionPane.showMessageDialog(this, l, "Thành công", JOptionPane.INFORMATION_MESSAGE);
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
        StringBuilder sb = new StringBuilder("<html><div style='width:420px'>");
        sb.append("<b style='color:#C62828;font-size:14px'>Thao tác bị CSDL từ chối</b><br><br>");
        sb.append("<b>Loại lỗi:</b> ").append(esc(giaiThich(state))).append("<br>");
        sb.append("<b>Mã lỗi (SQLSTATE):</b> ").append(esc(state)).append("<br>");
        sb.append("<b>Chi tiết:</b> ").append(esc(msg));
        if (rangBuoc != null) {
            sb.append("<br><b>Ràng buộc:</b> ").append(esc(rangBuoc));
        }
        sb.append("</div></html>");
        datTrangThai("✘ Bị chặn: " + giaiThich(state));
        JLabel l = new JLabel(sb.toString());
        l.setFont(F_THUONG);
        JOptionPane.showMessageDialog(this, l, "Bị chặn", JOptionPane.ERROR_MESSAGE);
    }

    private String giaiThich(String s) {
        if (s == null) {
            return "Lỗi CSDL";
        }
        switch (s) {
            case "BV001":
                return "Trigger: giường không thuộc khoa điều trị";
            case "BV002":
                return "Trigger: giường đang có người sử dụng";
            case "BV003":
                return "Trigger: kho thuốc không đủ số lượng";
            case "BV010":
                return "Không tìm thấy đợt nhập viện";
            case "BV011":
                return "Chỉ Trưởng khoa đúng khoa mới được duyệt xuất viện";
            case "BV012":
                return "Đợt nhập viện không ở trạng thái 'Đang điều trị'";
            case "BV030":
                return "Không tìm thấy đợt nhập viện";
            case "BV031":
                return "Bệnh nhân đã xuất viện, hóa đơn đã lập";
            case "BV032":
                return "Đợt nhập viện chưa được Trưởng khoa duyệt xuất viện";
            case "BV033":
                return "Chỉ lập hóa đơn khi đợt đã xuất viện";
            case "BV040":
                return "Không tìm thấy phiếu khám";
            case "BV041":
                return "Đợt đã kết thúc, không thể kê thêm thuốc/dịch vụ";
            case "BV042":
                return "Không tìm thấy thuốc";
            case "BV043":
                return "Số lượng phải lớn hơn 0";
            case "BV050":
                return "Không tìm thấy phiếu khám";
            case "BV051":
                return "Đợt đã kết thúc, không thể chỉ định dịch vụ";
            case "BV052":
                return "Không tìm thấy dịch vụ";
            case "BV053":
                return "Số lượng phải lớn hơn 0";
            case "BV060":
                return "Bệnh nhân trên phiếu khám không khớp đợt nhập viện";
            case "BV061":
                return "Nhảy trạng thái nhập viện không hợp lệ";
            case "BV062":
                return "Đợt đã xuất viện, không thể sửa";
            case "BV063":
                return "Ngày khám trước ngày nhập viện";
            case "BV064":
                return "Ngày khám không được ở tương lai";
            case "BV065":
                return "Ngày nhập viện không được ở tương lai";
            case "BV066":
                return "Ngày xuất viện không được ở tương lai";
            case "23505":
                return "Vi phạm UNIQUE / khóa chính (trùng dữ liệu)";
            case "23503":
                return "Vi phạm khóa ngoại (đang có dữ liệu liên quan)";
            case "23502":
                return "Vi phạm NOT NULL (thiếu dữ liệu bắt buộc)";
            case "23514":
                return "Vi phạm CHECK";
            case "42501":
                return "Không đủ quyền (phân quyền chặn)";
            case "22001":
                return "Dữ liệu quá dài so với kiểu cột";
            case "28P01":
                return "Sai mật khẩu kết nối";
            default:
                return s.startsWith("BV") ? "Quy tắc nghiệp vụ (thủ tục) từ chối" : "Lỗi CSDL";
        }
    }

    private JTable taoBang() {
        JTable t = new JTable();
        t.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        t.setRowHeight(32);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        t.setShowVerticalLines(false);
        t.setShowHorizontalLines(true);
        t.setGridColor(new Color(0xE8ECF2));
        t.setIntercellSpacing(new Dimension(0, 1));
        t.setFillsViewportHeight(true);
        t.setFont(F_THUONG);
        t.setBackground(Color.WHITE);
        t.setSelectionBackground(XANH_NHAT);
        t.setSelectionForeground(CHU);
        t.setDefaultRenderer(Object.class, new RendererO());
        javax.swing.table.JTableHeader h = t.getTableHeader();
        h.setReorderingAllowed(false);
        h.setPreferredSize(new Dimension(100, 36));
        DefaultTableCellRenderer hr = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tb, Object v, boolean s, boolean f, int r, int c) {
                super.getTableCellRendererComponent(tb, v, s, f, r, c);
                setBackground(new Color(0xEEF2F8));
                setForeground(new Color(0x334155));
                setFont(F_DAM);
                setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, VIEN), new EmptyBorder(0, 10, 0, 10)));
                setHorizontalAlignment(SwingConstants.LEFT);
                return this;
            }
        };
        h.setDefaultRenderer(hr);
        return t;
    }

    private JScrollPane cuon(JTable t) {
        JScrollPane sp = new JScrollPane(t);
        sp.setBorder(null);
        sp.getViewport().setBackground(Color.WHITE);
        return sp;
    }

    /**
     * Chay truy van co tham so va do ket qua vao bang.
     */
    private boolean nap(JTable t, String sql, Object... tham) {
        if (conn == null) {
            return false;
        }
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < tham.length; i++) {
                if (tham[i] == null) {
                    ps.setNull(i + 1, Types.NULL);
                } else {
                    ps.setObject(i + 1, tham[i]);
                }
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
        for (int i = 1; i <= md.getColumnCount(); i++) {
            cot.add(md.getColumnLabel(i));
        }
        Vector<Vector<Object>> dong = new Vector<>();
        while (rs.next()) {
            Vector<Object> r = new Vector<>();
            for (int i = 1; i <= cot.size(); i++) {
                r.add(rs.getObject(i));
            }
            dong.add(r);
        }
        DefaultTableModel m = new DefaultTableModel(dong, cot) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        t.setRowSorter(null);
        t.setModel(m);
        TableRowSorter<TableModel> sorter = new TableRowSorter<TableModel>(m);
        t.setRowSorter(sorter);
        t.putClientProperty("sorter", sorter);
        for (int c = 0; c < cot.size(); c++) {
            int w = cot.get(c).length() * 9 + 30;
            for (int r = 0; r < Math.min(dong.size(), 30); r++) {
                Object v = dong.get(r).get(c);
                if (v == null) {
                    continue;
                }
                int len = (v instanceof Timestamp) ? 17 : v.toString().length();
                w = Math.max(w, Math.min(len * 8 + 28, 340));
            }
            t.getColumnModel().getColumn(c).setPreferredWidth(Math.max(w, 70));
        }
    }

    private void xoaBang(JTable t) {
        t.setRowSorter(null);
        t.setModel(new DefaultTableModel());
    }

    /**
     * Lay gia tri o cot (khong phan biet hoa thuong) cua dong dang chon.
     */
    private Object layGiaTri(JTable t, String tenCot) {
        int r = t.getSelectedRow();
        if (r < 0) {
            throw new IllegalArgumentException("Hãy chọn một dòng trong bảng trước.");
        }
        r = t.convertRowIndexToModel(r);
        TableModel m = t.getModel();
        for (int c = 0; c < m.getColumnCount(); c++) {
            if (m.getColumnName(c).equalsIgnoreCase(tenCot)) {
                return m.getValueAt(r, c);
            }
        }
        throw new IllegalArgumentException("Không tìm thấy cột " + tenCot + ".");
    }

    private int soNguyen(Object o) {
        if (o instanceof Number) {
            return ((Number) o).intValue();
        }
        throw new IllegalArgumentException("Giá trị không hợp lệ.");
    }

    private String chuoi(Object o) {
        return o == null ? "" : o.toString();
    }

    private List<Item> layDanhSach(String sql) {
        List<Item> ds = new ArrayList<>();
        if (conn == null) {
            return ds;
        }
        try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                ds.add(new Item(rs.getInt(1), rs.getString(2)));
            }
        } catch (SQLException ex) {
            // thieu quyen doc bang: de danh sach trong
        }
        return ds;
    }

    private void napCombo(JComboBox<Item> cb, String sql, boolean coRong) {
        cb.removeAllItems();
        if (coRong) {
            cb.addItem(new Item(0, "(Không - khám ngoại trú)"));
        }
        for (Item i : layDanhSach(sql)) {
            cb.addItem(i);
        }
    }

    private int id(JComboBox<Item> cb, String ten) {
        Item i = (Item) cb.getSelectedItem();
        if (i == null) {
            throw new IllegalArgumentException("Chưa chọn " + ten + ".");
        }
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
        if (s.isEmpty()) {
            return null;
        }
        try {
            return java.sql.Date.valueOf(s);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(ten + " phải đúng dạng yyyy-MM-dd (ví dụ 1990-05-20).");
        }
    }

    private java.sql.Date ngayBatBuoc(JTextField t, String ten) {
        java.sql.Date d = ngay(t, ten);
        if (d == null) {
            throw new IllegalArgumentException("Hãy nhập " + ten + ".");
        }
        return d;
    }

    /**
     * Hop thoai nhap lieu: tra ve true neu bam OK.
     */
    private boolean hoi(String tieuDe, String[] nhan, JComponent[] o) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(new EmptyBorder(8, 8, 4, 8));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 4, 6, 10);
        c.anchor = GridBagConstraints.WEST;
        for (int i = 0; i < nhan.length; i++) {
            JLabel l = new JLabel(nhan[i]);
            l.setFont(F_DAM);
            c.gridx = 0;
            c.gridy = i;
            c.weightx = 0;
            c.fill = GridBagConstraints.NONE;
            p.add(l, c);
            if (o[i] instanceof JTextField) {
                kieuO((JTextField) o[i]);
            }
            o[i].setPreferredSize(new Dimension(320, 38));
            c.gridx = 1;
            c.weightx = 1;
            c.fill = GridBagConstraints.HORIZONTAL;
            p.add(o[i], c);
        }
        return JOptionPane.showConfirmDialog(this, p, tieuDe,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION;
    }

    /**
     * The co tieu de + bang cuon (dung cho cac bang chi tiet).
     */
    private JComponent boc(String tieuDe, JTable t) {
        The the = new The(new BorderLayout(0, 4));
        JLabel l = new JLabel(tieuDe);
        l.setFont(F_MUC);
        l.setForeground(NAVY);
        l.setBorder(new EmptyBorder(8, 10, 4, 0));
        the.add(l, BorderLayout.NORTH);
        the.add(cuon(t), BorderLayout.CENTER);
        return the;
    }

    /**
     * Boc mot thanh phan voi le hai ben (de dat duoi trang danh sach).
     */
    private JComponent leBen(JComponent c) {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(0, 24, 16, 24));
        p.add(c, BorderLayout.CENTER);
        return p;
    }

    private JSplitPane chia(JComponent tren, JComponent duoi, double tiLe) {
        JSplitPane sp = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tren, duoi);
        sp.setResizeWeight(tiLe);
        sp.setBorder(null);
        sp.setDividerSize(6);
        sp.setBackground(NEN);
        sp.setOpaque(true);
        return sp;
    }

    /* ============================================================
       THANH PHAN: TRANG DANH SACH (bang + tim kiem + nut chuc nang)
       ============================================================ */
    private class TrangDanhSach extends JPanel {

        final JTable bang = taoBang();
        final OTim tim = new OTim("Tìm kiếm trong bảng...", 18);
        final JPanel hang = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        private String sql;
        private final Object[] tham;

        TrangDanhSach(String tieuDe, String sql, Object... tham) {
            super(new BorderLayout(0, 12));
            this.sql = sql;
            this.tham = tham;
            setOpaque(false);
            setBorder(new EmptyBorder(20, 24, 16, 24));

            JLabel tt = new JLabel(tieuDe);
            tt.setFont(F_TIEUDE);
            tt.setForeground(NAVY);

            hang.setOpaque(false);
            tim.setPreferredSize(new Dimension(240, 36));
            hang.add(tim);
            NutBam lm = new NutBam("Làm mới", NutBam.Loai.PHU);
            lm.addActionListener(e -> napLai());
            hang.add(lm);

            JPanel tren = new JPanel(new BorderLayout(0, 12));
            tren.setOpaque(false);
            tren.add(tt, BorderLayout.NORTH);
            tren.add(hang, BorderLayout.CENTER);

            The the = new The(new BorderLayout());
            the.add(cuon(bang), BorderLayout.CENTER);
            add(tren, BorderLayout.NORTH);
            add(the, BorderLayout.CENTER);

            tim.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    loc();
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    loc();
                }

                @Override
                public void changedUpdate(DocumentEvent e) {
                    loc();
                }
            });
        }

        void datSql(String s) {
            this.sql = s;
        }

        void themNut(String ten, Runnable r) {
            themNut(ten, NutBam.Loai.PHU, r);
        }

        void themNut(String ten, NutBam.Loai loai, Runnable r) {
            NutBam b = new NutBam(ten, loai);
            b.addActionListener(e -> r.run());
            hang.add(b);
        }

        void them(JComponent c) {
            hang.add(c);
        }

        Object giaTri(String cot) {
            return layGiaTri(bang, cot);
        }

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

        /**
         * Tai lai du lieu, giu nguyen dong dang chon (theo gia tri cot dau
         * tien).
         */
        void napLai() {
            Object khoa = null;
            int r = bang.getSelectedRow();
            if (r >= 0) {
                khoa = bang.getValueAt(r, 0);
            }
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
       TRANG TONG QUAN (the thong ke + bang gan day)
       ============================================================ */
    private String soLieu(String sql, Object... tham) {
        if (conn == null) {
            return "–";
        }
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < tham.length; i++) {
                ps.setObject(i + 1, tham[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Object v = rs.getObject(1);
                    if (v instanceof Number) {
                        return new DecimalFormat("#,###").format(v).isEmpty()
                                ? "0" : new DecimalFormat("#,###").format(v);
                    }
                    return v == null ? "–" : v.toString();
                }
            }
        } catch (SQLException ex) {
            // khong du quyen hoac loi: hien dau gach
        }
        return "–";
    }

    private JComponent manHinhTongQuan(boolean admin) {
        JPanel p = new JPanel(new BorderLayout(0, 16));
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(20, 24, 16, 24));

        JLabel ch = new JLabel(admin ? "Xin chào, Quản trị viên" : "Xin chào, " + hoTen);
        ch.setFont(F_TIEUDE);
        ch.setForeground(NAVY);
        JLabel ph = new JLabel(admin ? "Tổng quan hoạt động toàn viện"
                : chucVu + "  ·  Tổng quan khoa của bạn");
        ph.setFont(F_THUONG.deriveFont(14f));
        ph.setForeground(CHU_PHU);
        JPanel tieu = new JPanel();
        tieu.setOpaque(false);
        tieu.setLayout(new BoxLayout(tieu, BoxLayout.Y_AXIS));
        tieu.add(ch);
        tieu.add(Box.createVerticalStrut(4));
        tieu.add(ph);

        JPanel luoi = new JPanel(new GridLayout(1, 4, 14, 0));
        luoi.setOpaque(false);
        TheSo t1, t2, t3, t4;
        if (admin) {
            t1 = new TheSo("Bệnh nhân", "Hồ sơ đã đăng ký", XANH);
            t2 = new TheSo("Đang điều trị", "Đợt nhập viện chưa xuất viện", CAM);
            t3 = new TheSo("Giường trống", "Trống / tổng số giường", LUC);
            t4 = new TheSo("Doanh thu", "Tổng các hóa đơn đã lập", new Color(0x6A1B9A));
        } else {
            t1 = new TheSo("Đang điều trị", "Bệnh nhân của khoa", XANH);
            t2 = new TheSo("Chờ xuất viện", "Đã duyệt, chờ Admin chốt", CAM);
            t3 = new TheSo("Phiếu khám của tôi", "Do bạn lập", LUC);
            t4 = new TheSo("Thuốc sắp hết", "Tồn kho dưới 50", DO);
        }
        luoi.add(t1);
        luoi.add(t2);
        luoi.add(t3);
        luoi.add(t4);

        JTable bang = taoBang();
        JComponent ds = boc(admin ? "Bệnh nhân đang điều trị (10 đợt gần nhất)"
                : "Bệnh nhân đang điều trị của khoa", bang);

        JPanel giua = new JPanel(new BorderLayout(0, 16));
        giua.setOpaque(false);
        giua.add(luoi, BorderLayout.NORTH);
        giua.add(ds, BorderLayout.CENTER);
        p.add(tieu, BorderLayout.NORTH);
        p.add(giua, BorderLayout.CENTER);

        final String loaiDuLieuMau = " AND HoTen NOT LIKE 'Bệnh nhân %'";
        cacNap.put("tq", () -> {
            if (admin) {
                t1.datGiaTri(soLieu("SELECT COUNT(*) FROM BENH_NHAN WHERE HoTen NOT LIKE 'Bệnh nhân %'"));
                t2.datGiaTri(soLieu("SELECT COUNT(*) FROM NHAP_VIEN WHERE TrangThai <> 'Đã xuất viện'"));
                t3.datGiaTri(soLieu("SELECT COUNT(*) FILTER (WHERE TrangThai = 'Trống') || ' / ' || COUNT(*) FROM GIUONG"));
                String dt = soLieu("SELECT COALESCE(SUM(TongTien), 0) FROM HOA_DON");
                t4.datGiaTri(dt + " đ");
                nap(bang, "SELECT MaNhapVien, HoTen, TenKhoa, TenPhong, TenGiuong, NgayNhapVien, TrangThai "
                        + "FROM vw_DanhSachBenhNhanTheoKhoa WHERE TrangThai <> 'Đã xuất viện'" + loaiDuLieuMau
                        + " ORDER BY MaNhapVien DESC LIMIT 10");
            } else {
                t1.datGiaTri(soLieu("SELECT COUNT(*) FROM fn_BenhNhanTheoKhoa(?) WHERE TrangThai = 'Đang điều trị'", maKhoa));
                t2.datGiaTri(soLieu("SELECT COUNT(*) FROM fn_BenhNhanTheoKhoa(?) WHERE TrangThai = 'Chờ xuất viện'", maKhoa));
                t3.datGiaTri(soLieu("SELECT COUNT(*) FROM PHIEU_KHAM WHERE MaBS = ? "
                        + "AND ChanDoan IS DISTINCT FROM 'Dữ liệu mẫu hiệu năng'", maBS));
                t4.datGiaTri(soLieu("SELECT COUNT(*) FROM THUOC WHERE SoLuongTon < 50"));
                nap(bang, "SELECT MaNhapVien, HoTen, TenPhong, TenGiuong, NgayNhapVien, TrangThai "
                        + "FROM fn_BenhNhanTheoKhoa(?) WHERE TrangThai <> 'Đã xuất viện'" + loaiDuLieuMau
                        + " ORDER BY MaNhapVien DESC LIMIT 10", maKhoa);
            }
        });
        return p;
    }

    /* ============================================================
       ADMIN: BENH NHAN
       ============================================================ */
    private String formBenhNhan(TrangDanhSach tr, boolean sua) throws SQLException {
        JTextField hoTenF = new JTextField(20);
        JTextField ngaySinh = new JTextField("1990-01-01");
        JComboBox<String> gt = new JComboBox<>(new String[]{"Nam", "Nữ", "Khác"});
        JTextField diaChi = new JTextField();
        JTextField sdt = new JTextField();
        JTextField bhyt = new JTextField();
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
                    "Số điện thoại (10 số, đầu 0):",
                    "Mã thẻ BHYT (15 số, đầu 1=100%, 2=80%):"},
                new JComponent[]{hoTenF, ngaySinh, gt, diaChi, sdt, bhyt});
        if (!ok) {
            return null;
        }

// Validate trước khi gửi xuống CSDL
        String hoTenVal = rong(hoTenF);
        if (hoTenVal == null) {
            throw new IllegalArgumentException("Hãy nhập họ tên bệnh nhân.");
        }
        String sdtVal = rong(sdt);
        if (sdtVal != null && !sdtVal.matches("^0[0-9]{9}$")) {
            throw new IllegalArgumentException("Số điện thoại phải gồm 10 chữ số, bắt đầu bằng 0.");
        }
        String bhytVal = rong(bhyt);
        if (bhytVal != null && !bhytVal.matches("^[1-9][0-9]{14}$")) {
            throw new IllegalArgumentException("Mã thẻ BHYT phải gồm 15 chữ số, bắt đầu từ 1 đến 9.");
        }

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
            if (sua) {
                ps.setInt(7, ma);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return "Không tìm thấy bệnh nhân để cập nhật.";
                }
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
        if (xn != JOptionPane.YES_OPTION) {
            return null;
        }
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

// Lọc giường trống của khoa đang chọn (tránh vi phạm BV001/BV002)
        Runnable locGiuong = () -> {
            Item chon = (Item) khoa.getSelectedItem();
            giuong.removeAllItems();
            if (chon == null) {
                return;
            }
            String sql = "SELECT g.MaGiuong, g.MaGiuong || ' - ' || p.TenPhong || ' / ' || g.TenGiuong "
                    + "FROM GIUONG g JOIN PHONG p ON p.MaPhong = g.MaPhong "
                    + "WHERE p.MaKhoa = ? AND g.TrangThai = 'Trống' ORDER BY g.MaGiuong";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, chon.id);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        giuong.addItem(new Item(rs.getInt(1), rs.getString(2)));
                    }
                }
            } catch (SQLException ignored) {
            }
        };
        khoa.addActionListener(e -> locGiuong.run());
        locGiuong.run();

        if (!hoi("Nhập viện mới", new String[]{"Bệnh nhân:", "Khoa điều trị:", "Giường:"},
                new JComponent[]{bn, khoa, giuong})) {
            return null;
        }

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
                new JComponent[]{giuong})) {
            return null;
        }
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
       ADMIN: HOA DON (danh sach + chi tiet) / THUOC / DANH MUC
       ============================================================ */
    private JComponent manHinhHoaDon() {
        TrangDanhSach tr = new TrangDanhSach("Hóa đơn",
                "SELECT hd.MaHD, hd.MaNhapVien, bn.HoTen AS BenhNhan, hd.NgayLap, hd.TongTien, hd.TyLeBHYT, "
                + "hd.SoTienBHYT, hd.SoTienBenhNhanTra, hd.TrangThai "
                + "FROM HOA_DON hd JOIN NHAP_VIEN nv ON nv.MaNhapVien = hd.MaNhapVien "
                + "JOIN BENH_NHAN bn ON bn.MaBN = nv.MaBN ORDER BY hd.MaHD DESC");
        JTable ct = taoBang();

        tr.bang.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) {
                return;
            }
            int r = tr.bang.getSelectedRow();
            if (r < 0) {
                xoaBang(ct);
                return;
            }
            nap(ct, "SELECT LoaiPhi, SoTien FROM CHI_TIET_HOA_DON WHERE MaHD = ? ORDER BY MaCTHD",
                    tr.bang.getValueAt(r, 0));
        });
        tr.themNut("Thanh toán", NutBam.Loai.CHINH, () -> thucHien(() -> {
            int hd = soNguyen(tr.giaTri("MaHD"));
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE HOA_DON SET TrangThai = 'Đã thanh toán' WHERE MaHD = ?")) {
                ps.setInt(1, hd);
                ps.executeUpdate();
            }
            return "Đã ghi nhận thanh toán hóa đơn " + hd + ".";
        }));

        JSplitPane sp = chia(tr, leBen(boc("Chi tiết hóa đơn đang chọn", ct)), 0.62);
        cacNap.put("hd", tr::napLai);
        return sp;
    }

    private String formThemThuoc() throws SQLException {
        JTextField ten = new JTextField(20);
        JTextField dvt = new JTextField("Viên");
        JTextField gia = new JTextField("1000");
        JTextField ton = new JTextField("100");
        if (!hoi("Thêm thuốc", new String[]{"Tên thuốc:", "Đơn vị tính:", "Đơn giá:", "Số lượng tồn:"},
                new JComponent[]{ten, dvt, gia, ton})) {
            return null;
        }
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO THUOC (TenThuoc, DonViTinh, DonGia, SoLuongTon) VALUES (?,?,?,?)")) {
            String tenVal = rong(ten);
            String dvtVal = rong(dvt);
            if (tenVal == null) {
                throw new IllegalArgumentException("Hãy nhập tên thuốc.");
            }
            if (dvtVal == null) {
                throw new IllegalArgumentException("Hãy nhập đơn vị tính.");
            }
            int giaVal = so(gia, "Đơn giá");
            int tonVal = so(ton, "Số lượng tồn");
            if (giaVal <= 0) {
                throw new IllegalArgumentException("Đơn giá phải lớn hơn 0.");
            }
            if (tonVal < 0) {
                throw new IllegalArgumentException("Tồn kho phải lớn hơn hoặc bằng 0.");
            }

            ps.setString(1, tenVal);
            ps.setString(2, dvtVal);
            ps.setInt(3, giaVal);
            ps.setInt(4, tonVal);
            ps.executeUpdate();
            return "Đã thêm thuốc mới.";
        }
    }

    private String formNhapKho(TrangDanhSach tr) throws SQLException {
        int ma = soNguyen(tr.giaTri("MaThuoc"));
        JTextField sl = new JTextField("100");
        if (!hoi("Nhập kho: " + chuoi(tr.giaTri("TenThuoc")),
                new String[]{"Số lượng nhập thêm (số âm để trừ):"}, new JComponent[]{sl})) {
            return null;
        }
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE THUOC SET SoLuongTon = SoLuongTon + ? WHERE MaThuoc = ?")) {
            ps.setInt(1, so(sl, "Số lượng"));
            ps.setInt(2, ma);
            ps.executeUpdate();
        }
        return "Đã cập nhật tồn kho.";
    }

    private String formThemGiuong(TrangDanhSach tr) throws SQLException {
        JComboBox<Item> phong = new JComboBox<>();
        napCombo(phong,
                "SELECT p.MaPhong, p.MaPhong || ' - ' || k.TenKhoa || ' / ' || p.TenPhong "
                + "FROM PHONG p JOIN KHOA k ON k.MaKhoa = p.MaKhoa ORDER BY p.MaPhong",
                false);
        if (phong.getItemCount() == 0) {
            throw new IllegalArgumentException("Chưa có phòng nào. Hãy tạo phòng trước.");
        }

        JTextField ten = new JTextField("G01");
        JTextField gia = new JTextField("300000");

        if (!hoi("Thêm giường mới",
                new String[]{"Phòng:", "Tên giường:", "Đơn giá/ngày (VNĐ):"},
                new JComponent[]{phong, ten, gia})) {
            return null;
        }

        String tenVal = rong(ten);
        if (tenVal == null) {
            throw new IllegalArgumentException("Hãy nhập tên giường.");
        }
        int giaVal = so(gia, "Đơn giá");
        if (giaVal <= 0) {
            throw new IllegalArgumentException("Đơn giá phải lớn hơn 0.");
        }

        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO GIUONG (MaPhong, TenGiuong, DonGiaNgay) VALUES (?,?,?) RETURNING MaGiuong")) {
            ps.setInt(1, id(phong, "phòng"));
            ps.setString(2, tenVal);
            ps.setInt(3, giaVal);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return "Đã thêm giường '" + tenVal + "', mã = " + rs.getInt(1)
                        + ", trạng thái mặc định 'Trống'.";
            }
        }
    }

    private String formSuaGiuong(TrangDanhSach tr) throws SQLException {
        int ma = soNguyen(tr.giaTri("MaGiuong"));
        String ten = chuoi(tr.giaTri("TenGiuong"));
        String gia = chuoi(tr.giaTri("DonGiaNgay"));

        JTextField tenF = new JTextField(ten, 20);
        JTextField giaF = new JTextField(gia, 10);

        if (!hoi("Sửa giường #" + ma,
                new String[]{"Tên giường:", "Đơn giá/ngày (VNĐ):"},
                new JComponent[]{tenF, giaF})) {
            return null;
        }

        String tenVal = rong(tenF);
        if (tenVal == null) {
            throw new IllegalArgumentException("Hãy nhập tên giường.");
        }
        int giaVal = so(giaF, "Đơn giá");
        if (giaVal <= 0) {
            throw new IllegalArgumentException("Đơn giá phải lớn hơn 0.");
        }

        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE GIUONG SET TenGiuong=?, DonGiaNgay=? WHERE MaGiuong=?")) {
            ps.setString(1, tenVal);
            ps.setInt(2, giaVal);
            ps.setInt(3, ma);
            ps.executeUpdate();
        }
        return "Đã cập nhật giường #" + ma + ".";
    }

    private String xoaGiuong(TrangDanhSach tr) throws SQLException {
        int ma = soNguyen(tr.giaTri("MaGiuong"));
        String ten = chuoi(tr.giaTri("TenGiuong"));
        String trangThai = chuoi(tr.giaTri("TrangThai"));

        if ("Đang sử dụng".equals(trangThai)) {
            throw new IllegalArgumentException(
                    "Không thể xóa giường đang sử dụng. Hãy chuyển bệnh nhân trước.");
        }

        int xn = JOptionPane.showConfirmDialog(this,
                "Xóa giường " + ten + " (mã " + ma + ")?",
                "Xác nhận xóa", JOptionPane.YES_NO_OPTION);
        if (xn != JOptionPane.YES_OPTION) {
            return null;
        }

        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM GIUONG WHERE MaGiuong=?")) {
            ps.setInt(1, ma);
            ps.executeUpdate();
        }
        return "Đã xóa giường " + ten + ".";
    }

    private JComponent manHinhDanhMuc() {
        final String[][] ds = {
            {"Khoa", "SELECT * FROM KHOA ORDER BY MaKhoa"},
            {"Bác sĩ", "SELECT * FROM BAC_SI ORDER BY MaBS"},
            {"Phòng", "SELECT * FROM PHONG ORDER BY MaPhong"},
            {"Giường", "SELECT * FROM GIUONG ORDER BY MaGiuong"},
            {"Dịch vụ", "SELECT * FROM DICH_VU ORDER BY MaDV"},
            {"Tài khoản", "SELECT MaTK, TenDangNhap, VaiTro, MaBS, HoatDong FROM TAI_KHOAN ORDER BY MaTK"}
        };
        String[] ten = new String[ds.length];
        for (int i = 0; i < ds.length; i++) {
            ten[i] = ds[i][0];
        }

        TrangDanhSach tr = new TrangDanhSach("Danh mục", ds[0][1]);
        JComboBox<String> chon = new JComboBox<>(ten);
        chon.setPreferredSize(new Dimension(150, 36));
        chon.addActionListener(e -> {
            tr.datSql(ds[chon.getSelectedIndex()][1]);
            tr.napLai();
        });
        JLabel nhan = new JLabel("Danh mục:");
        nhan.setFont(F_DAM);
        tr.them(nhan);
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
            if (e.getValueIsAdjusting()) {
                return;
            }
            int r = tr.bang.getSelectedRow();
            if (r < 0) {
                xoaBang(dt);
                xoaBang(dv);
                return;
            }
            Object pk = tr.bang.getValueAt(r, 0);
            nap(dt, "SELECT dt.MaDon, t.TenThuoc, dt.SoLuong, dt.DonGia, dt.LieuDung FROM DON_THUOC dt "
                    + "JOIN THUOC t ON t.MaThuoc = dt.MaThuoc WHERE dt.MaPK = ? ORDER BY dt.MaDon", pk);
            nap(dv, "SELECT ct.MaCT, d.TenDV, ct.SoLuong, ct.DonGia FROM CHI_TIET_DICH_VU ct "
                    + "JOIN DICH_VU d ON d.MaDV = ct.MaDV WHERE ct.MaPK = ? ORDER BY ct.MaCT", pk);
        });

        tr.themNut("+ Tạo phiếu khám", NutBam.Loai.CHINH, () -> thucHien(this::formTaoPhieu));
        tr.themNut("Sửa chẩn đoán", () -> thucHien(() -> formSuaChanDoan(tr)));
        tr.themNut("Kê đơn thuốc", () -> thucHien(() -> formKeDon(tr)));
        tr.themNut("Chỉ định dịch vụ", () -> thucHien(() -> formDichVu(tr)));

        JPanel duoi = new JPanel(new GridLayout(1, 2, 14, 0));
        duoi.setOpaque(false);
        duoi.add(boc("Đơn thuốc của phiếu đang chọn", dt));
        duoi.add(boc("Dịch vụ đã chỉ định", dv));
        JSplitPane sp = chia(tr, leBen(duoi), 0.55);
        cacNap.put("pk", tr::napLai);
        return sp;
    }

    private String formTaoPhieu() throws SQLException {
        JComboBox<Item> bn = new JComboBox<>();
        JComboBox<Item> nv = new JComboBox<>();
        JTextField chanDoan = new JTextField(20);
        napCombo(bn, SQL_BENH_NHAN, false);

// Lọc đợt nhập viện theo bệnh nhân đang chọn (tránh vi phạm BV060)
        Runnable locNv = () -> {
            Item chon = (Item) bn.getSelectedItem();
            nv.removeAllItems();
            nv.addItem(new Item(0, "(Không - khám ngoại trú)"));
            if (chon == null) {
                return;
            }
            String sql = "SELECT nv.MaNhapVien, 'NV' || nv.MaNhapVien || ' - khoa ' || k.TenKhoa "
                    + "|| ' [' || nv.TrangThai || ']' "
                    + "FROM NHAP_VIEN nv JOIN KHOA k ON k.MaKhoa = nv.MaKhoa "
                    + "WHERE nv.MaBN = ? ORDER BY nv.MaNhapVien DESC";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, chon.id);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        nv.addItem(new Item(rs.getInt(1), rs.getString(2)));
                    }
                }
            } catch (SQLException ignored) {
            }
        };
        bn.addActionListener(e -> locNv.run());
        locNv.run();

        if (!hoi("Tạo phiếu khám", new String[]{"Bệnh nhân:", "Đợt nhập viện:", "Chẩn đoán:"},
                new JComponent[]{bn, nv, chanDoan})) {
            return null;
        }
        String sql = "INSERT INTO PHIEU_KHAM (MaBN, MaBS, MaNhapVien, ChanDoan) VALUES (?,?,?,?) RETURNING MaPK";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id(bn, "bệnh nhân"));
            ps.setInt(2, maBS);
            int maNV = id(nv, "đợt nhập viện");
            if (maNV == 0) {
                ps.setNull(3, Types.INTEGER);
            } else {
                ps.setInt(3, maNV);
            }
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
        if (!hoi("Sửa chẩn đoán phiếu PK" + pk, new String[]{"Chẩn đoán:"}, new JComponent[]{cd})) {
            return null;
        }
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
                new JComponent[]{thuoc, sl, lieu})) {
            return null;
        }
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
                new JComponent[]{dv, sl})) {
            return null;
        }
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
        JTextField tu = new JTextField("2000-01-01", 9);
        JTextField den = new JTextField(LocalDate.now().toString(), 9);
        kieuO(tu);
        kieuO(den);
        tu.setPreferredSize(new Dimension(120, 36));
        den.setPreferredSize(new Dimension(120, 36));
        JTable bang = taoBang();

        JPanel tren = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        tren.setOpaque(false);
        JLabel l1 = new JLabel("Từ ngày:");
        JLabel l2 = new JLabel("Đến ngày:");
        l1.setFont(F_DAM);
        l2.setFont(F_DAM);
        tren.add(l1);
        tren.add(tu);
        tren.add(l2);
        tren.add(den);

        NutBam b1 = new NutBam("Doanh thu theo khoa", NutBam.Loai.CHINH);
        b1.addActionListener(e -> thucHien(() -> {
            nap(bang, "SELECT * FROM sp_BaoCaoDoanhThuTheoKhoa(?,?,CAST(? AS INT))",
                    ngayBatBuoc(tu, "Từ ngày"), ngayBatBuoc(den, "Đến ngày"), khoaLoc);
            return null;
        }));
        NutBam b2 = new NutBam("Doanh thu theo dịch vụ", NutBam.Loai.PHU);
        b2.addActionListener(e -> thucHien(() -> {
            nap(bang, "SELECT * FROM sp_BaoCaoDoanhThuTheoDichVu(?,?,CAST(? AS INT))",
                    ngayBatBuoc(tu, "Từ ngày"), ngayBatBuoc(den, "Đến ngày"), khoaLoc);
            return null;
        }));
        NutBam b3 = new NutBam("Bệnh nhân đang điều trị", NutBam.Loai.PHU);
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
        tt.setFont(F_TIEUDE);
        tt.setForeground(NAVY);

        JPanel dau = new JPanel(new BorderLayout(0, 12));
        dau.setOpaque(false);
        dau.add(tt, BorderLayout.NORTH);
        dau.add(tren, BorderLayout.CENTER);

        The the = new The(new BorderLayout());
        the.add(cuon(bang), BorderLayout.CENTER);

        JPanel p = new JPanel(new BorderLayout(0, 12));
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(20, 24, 16, 24));
        p.add(dau, BorderLayout.NORTH);
        p.add(the, BorderLayout.CENTER);
        return p;
    }

    /* ============================================================
       CAU SQL DUNG CHUNG
       (an du lieu "hieu nang" nap o file 4: HoTen 'Bệnh nhân %', ChanDoan 'Dữ liệu mẫu hiệu năng')
       ============================================================ */
    private static final String SQL_DS_BENH_NHAN
            = "SELECT MaBN, HoTen, NgaySinh, GioiTinh, DiaChi, SoDienThoai, MaTheBHYT, TyLeBHYT FROM BENH_NHAN "
            + "WHERE HoTen NOT LIKE 'Bệnh nhân %' ORDER BY MaBN LIMIT 1000";

    private static final String SQL_DS_PHIEU
            = "SELECT pk.MaPK, pk.NgayKham, bn.HoTen AS BenhNhan, bs.HoTen AS BacSi, pk.MaNhapVien, pk.ChanDoan "
            + "FROM PHIEU_KHAM pk JOIN BENH_NHAN bn ON bn.MaBN = pk.MaBN JOIN BAC_SI bs ON bs.MaBS = pk.MaBS "
            + "WHERE pk.ChanDoan IS DISTINCT FROM 'Dữ liệu mẫu hiệu năng' ORDER BY pk.MaPK DESC LIMIT 500";

    private static final String SQL_BENH_NHAN
            = "SELECT MaBN, MaBN || ' - ' || HoTen || ' (BHYT ' || TyLeBHYT || '%)' FROM BENH_NHAN "
            + "WHERE HoTen NOT LIKE 'Bệnh nhân %' ORDER BY MaBN LIMIT 500";

    private static final String SQL_KHOA
            = "SELECT MaKhoa, MaKhoa || ' - ' || TenKhoa FROM KHOA ORDER BY MaKhoa";

    private static final String SQL_GIUONG
            = "SELECT g.MaGiuong, g.MaGiuong || ' - Khoa ' || k.TenKhoa || ' / ' || p.TenPhong || ' / ' "
            + "|| g.TenGiuong || ' [' || g.TrangThai || ']' "
            + "FROM GIUONG g JOIN PHONG p ON p.MaPhong = g.MaPhong JOIN KHOA k ON k.MaKhoa = p.MaKhoa "
            + "ORDER BY g.MaGiuong";

    private static final String SQL_NHAP_VIEN
            = "SELECT nv.MaNhapVien, 'NV' || nv.MaNhapVien || ' - ' || bn.HoTen || ' - khoa ' || k.TenKhoa "
            + "|| ' [' || nv.TrangThai || ']' "
            + "FROM NHAP_VIEN nv JOIN BENH_NHAN bn ON bn.MaBN = nv.MaBN JOIN KHOA k ON k.MaKhoa = nv.MaKhoa "
            + "WHERE bn.HoTen NOT LIKE 'Bệnh nhân %' ORDER BY nv.MaNhapVien LIMIT 500";

    private static final String SQL_THUOC
            = "SELECT MaThuoc, MaThuoc || ' - ' || TenThuoc || ' (tồn ' || SoLuongTon || ')' FROM THUOC ORDER BY MaThuoc";

    private static final String SQL_DICH_VU
            = "SELECT MaDV, MaDV || ' - ' || TenDV || ' (' || DonGia || 'đ)' FROM DICH_VU ORDER BY MaDV";

    /* ============================================================ */
    public static void main(String[] args) {
        boolean flat = false;
        try {
            // Neu da them thu vien FlatLaf vao pom.xml thi dung giao dien phang hien dai
            Class.forName("com.formdev.flatlaf.FlatLightLaf");
            UIManager.put("Component.arc", 10);
            UIManager.put("Button.arc", 10);
            UIManager.put("TextComponent.arc", 10);
            UIManager.put("ScrollBar.thumbArc", 999);
            UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));
            UIManager.put("defaultFont", F_THUONG);
            UIManager.setLookAndFeel("com.formdev.flatlaf.FlatLightLaf");
            flat = true;
        } catch (Exception ignored) {
            // khong co FlatLaf: dung giao dien he dieu hanh
        }
        if (!flat) {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
            }
            Enumeration<Object> keys = UIManager.getDefaults().keys();
            while (keys.hasMoreElements()) {
                Object k = keys.nextElement();
                if (UIManager.get(k) instanceof FontUIResource) {
                    UIManager.put(k, new FontUIResource("Segoe UI", Font.PLAIN, 13));
                }
            }
        }
        UIManager.put("OptionPane.messageFont", new FontUIResource(F_THUONG));
        UIManager.put("OptionPane.buttonFont", new FontUIResource(F_DAM));
        SwingUtilities.invokeLater(() -> new DemoBenhVien().setVisible(true));
    }
}
