/* =====================================================================
   ĐỒ ÁN CSDL - QUẢN LÝ BỆNH VIỆN - PHIÊN BẢN POSTGRESQL (14 trở lên)
   Script 2/4: Trigger, Function, View, Procedure, Báo cáo, Phân quyền.
   YÊU CẦU: đã chạy PG_01_TaoBang.sql. Chạy bằng tài khoản có quyền
   tạo role (ví dụ postgres). Có thể chạy lại nhiều lần.

   KHÁC BIỆT SO VỚI BẢN SQL SERVER (để giải thích khi bảo vệ):
   - Trigger viết bằng hàm trigger PL/pgSQL, chạy theo từng dòng
     (FOR EACH ROW); trigger BHYT là BEFORE nên gán thẳng NEW.TyLeBHYT.
   - PostgreSQL không có THROW; dùng RAISE EXCEPTION kèm mã lỗi SQLSTATE
     tự đặt (BV001...). Khi RAISE EXCEPTION, câu lệnh và giao dịch hiện
     tại bị hủy (tương đương ROLLBACK + THROW của SQL Server).
   - PROCEDURE (CALL) không trả được bảng kết quả, nên các thủ tục cần
     trả dữ liệu (đăng nhập, xuất viện, báo cáo) được viết dạng FUNCTION
     và gọi bằng SELECT * FROM ...
   - Mỗi hàm/thủ tục là một khối nguyên tử: lỗi ở bất kỳ bước nào thì
     toàn bộ thay đổi bị hủy (tính ACID), không cần BEGIN/COMMIT riêng.
   - PostgreSQL không có DENY: quyền không được GRANT là bị từ chối.
   - "Chuỗi sở hữu" của SQL Server được thay bằng SECURITY DEFINER:
     hàm chạy với quyền của người tạo, nên bác sĩ gọi được thủ tục
     mà không cần quyền trực tiếp trên bảng.

   Mã lỗi nghiệp vụ (SQLSTATE):
     BV001 giường sai khoa | BV002 giường đang dùng | BV003 kho không đủ
     BV010-BV012 duyệt xuất viện | BV030-BV032 xuất viện
     BV040-BV043 kê đơn | BV050-BV053 chỉ định dịch vụ
   ===================================================================== */

/* =====================================================================
   1. TRIGGER
   ===================================================================== */

-- 1.1 Tự động tính tỷ lệ BHYT theo ký tự đầu của mã thẻ
--     Quy ước đồ án: '1' -> 100%, '2' -> 80%, còn lại / không có thẻ -> 0%
CREATE OR REPLACE FUNCTION trg_fn_benhnhan_tinhbhyt()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
    NEW.TyLeBHYT := CASE LEFT(NEW.MaTheBHYT, 1)
                        WHEN '1' THEN 100
                        WHEN '2' THEN 80
                        ELSE 0
                    END;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_BenhNhan_TinhBHYT ON BENH_NHAN;
CREATE TRIGGER trg_BenhNhan_TinhBHYT
    BEFORE INSERT OR UPDATE OF MaTheBHYT ON BENH_NHAN
    FOR EACH ROW EXECUTE FUNCTION trg_fn_benhnhan_tinhbhyt();

-- 1.2 Trạng thái giường theo đợt nhập viện
-- 1.2a Kiểm tra trước khi ghi (BEFORE): giường đúng khoa, giường chưa có người
CREATE OR REPLACE FUNCTION trg_fn_nhapvien_kiemtra()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
    v_khoa_giuong       INT;
    v_trangthai_giuong  VARCHAR(20);
BEGIN
    SELECT p.MaKhoa, g.TrangThai
      INTO v_khoa_giuong, v_trangthai_giuong
      FROM GIUONG g
      JOIN PHONG  p ON p.MaPhong = g.MaPhong
     WHERE g.MaGiuong = NEW.MaGiuong;

    IF NOT FOUND THEN
        RETURN NEW;      -- giường không tồn tại: để khóa ngoại báo lỗi
    END IF;

    IF v_khoa_giuong <> NEW.MaKhoa THEN
        RAISE EXCEPTION 'Giường được chọn không thuộc khoa điều trị của đợt nhập viện.'
            USING ERRCODE = 'BV001';
    END IF;

    IF NEW.TrangThai <> 'Đã xuất viện'
       AND v_trangthai_giuong = 'Đang sử dụng'
       AND (TG_OP = 'INSERT' OR OLD.MaGiuong <> NEW.MaGiuong) THEN
        RAISE EXCEPTION 'Giường đang được sử dụng, vui lòng chọn giường khác.'
            USING ERRCODE = 'BV002';
    END IF;

    RETURN NEW;
END;
$$;

-- 1.2b Cập nhật trạng thái giường sau khi ghi (AFTER)
CREATE OR REPLACE FUNCTION trg_fn_nhapvien_giuong()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
BEGIN
    -- (c) Giường của đợt đang điều trị -> 'Đang sử dụng'
    IF NEW.TrangThai <> 'Đã xuất viện' THEN
        UPDATE GIUONG
           SET TrangThai = 'Đang sử dụng'
         WHERE MaGiuong = NEW.MaGiuong
           AND TrangThai <> 'Đang sử dụng';
    END IF;

    -- (d) Chuyển giường: giường cũ -> 'Trống' nếu không còn đợt nào dùng
    IF TG_OP = 'UPDATE' AND OLD.MaGiuong <> NEW.MaGiuong THEN
        UPDATE GIUONG g
           SET TrangThai = 'Trống'
         WHERE g.MaGiuong = OLD.MaGiuong
           AND g.TrangThai <> 'Trống'
           AND NOT EXISTS (SELECT 1 FROM NHAP_VIEN nv
                            WHERE nv.MaGiuong = g.MaGiuong
                              AND nv.TrangThai <> 'Đã xuất viện');
    END IF;

    -- (d) Xuất viện: giường -> 'Trống'
    IF NEW.TrangThai = 'Đã xuất viện' THEN
        UPDATE GIUONG g
           SET TrangThai = 'Trống'
         WHERE g.MaGiuong = NEW.MaGiuong
           AND g.TrangThai <> 'Trống'
           AND NOT EXISTS (SELECT 1 FROM NHAP_VIEN nv
                            WHERE nv.MaGiuong = g.MaGiuong
                              AND nv.TrangThai <> 'Đã xuất viện');
    END IF;

    RETURN NULL;
END;
$$;

DROP TRIGGER IF EXISTS trg_NhapVien_KiemTra ON NHAP_VIEN;
CREATE TRIGGER trg_NhapVien_KiemTra
    BEFORE INSERT OR UPDATE ON NHAP_VIEN
    FOR EACH ROW EXECUTE FUNCTION trg_fn_nhapvien_kiemtra();

DROP TRIGGER IF EXISTS trg_NhapVien_TrangThaiGiuong ON NHAP_VIEN;
CREATE TRIGGER trg_NhapVien_TrangThaiGiuong
    AFTER INSERT OR UPDATE ON NHAP_VIEN
    FOR EACH ROW EXECUTE FUNCTION trg_fn_nhapvien_giuong();

-- 1.3 Kho dược: tự trừ kho khi kê đơn, hoàn kho khi sửa/xóa, chặn nếu âm kho
CREATE OR REPLACE FUNCTION trg_fn_donthuoc_khothuoc()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
BEGIN
    -- Hoàn lại số lượng cũ (sửa hoặc xóa dòng đơn thuốc)
    IF TG_OP IN ('UPDATE', 'DELETE') THEN
        UPDATE THUOC
           SET SoLuongTon = SoLuongTon + OLD.SoLuong
         WHERE MaThuoc = OLD.MaThuoc;
    END IF;

    -- Trừ số lượng mới (thêm hoặc sửa dòng đơn thuốc), chặn nếu không đủ tồn
    IF TG_OP IN ('INSERT', 'UPDATE') THEN
        UPDATE THUOC
           SET SoLuongTon = SoLuongTon - NEW.SoLuong
         WHERE MaThuoc = NEW.MaThuoc
           AND SoLuongTon >= NEW.SoLuong;

        IF NOT FOUND THEN
            RAISE EXCEPTION 'Số lượng thuốc trong kho không đủ!'
                USING ERRCODE = 'BV003';
        END IF;
    END IF;

    RETURN NULL;
END;
$$;

DROP TRIGGER IF EXISTS trg_DonThuoc_KhoThuoc ON DON_THUOC;
CREATE TRIGGER trg_DonThuoc_KhoThuoc
    AFTER INSERT OR UPDATE OR DELETE ON DON_THUOC
    FOR EACH ROW EXECUTE FUNCTION trg_fn_donthuoc_khothuoc();

/* =====================================================================
   2. VIEW VÀ FUNCTION
   ===================================================================== */

-- 2.1 View danh sách bệnh nhân (theo từng đợt nhập viện) kèm khoa, phòng, giường
CREATE OR REPLACE VIEW vw_DanhSachBenhNhanTheoKhoa AS
SELECT nv.MaNhapVien, bn.MaBN, bn.HoTen, bn.NgaySinh, bn.GioiTinh,
       bn.MaTheBHYT, bn.TyLeBHYT,
       k.MaKhoa, k.TenKhoa,
       p.MaPhong, p.TenPhong,
       g.MaGiuong, g.TenGiuong,
       nv.NgayNhapVien, nv.NgayXuatVien, nv.TrangThai
  FROM NHAP_VIEN nv
  JOIN BENH_NHAN bn ON bn.MaBN    = nv.MaBN
  JOIN KHOA      k  ON k.MaKhoa   = nv.MaKhoa
  JOIN GIUONG    g  ON g.MaGiuong = nv.MaGiuong
  JOIN PHONG     p  ON p.MaPhong  = g.MaPhong;

-- 2.2 Hàm lọc: bác sĩ chỉ lấy bệnh nhân của khoa mình
--     (ứng dụng truyền MaKhoa của bác sĩ đang đăng nhập)
CREATE OR REPLACE FUNCTION fn_BenhNhanTheoKhoa(p_MaKhoa INT)
RETURNS SETOF vw_DanhSachBenhNhanTheoKhoa
LANGUAGE sql
STABLE
AS $$
    SELECT * FROM vw_DanhSachBenhNhanTheoKhoa WHERE MaKhoa = p_MaKhoa;
$$;

-- 2.3 Tính tiền giường = số ngày nằm (tối thiểu 1) x đơn giá giường/ngày.
--     Chưa xuất viện thì tính đến thời điểm hiện tại.
CREATE OR REPLACE FUNCTION fn_TinhTienGiuong(p_MaNhapVien INT)
RETURNS NUMERIC
LANGUAGE sql
STABLE
AS $$
    SELECT COALESCE((
        SELECT g.DonGiaNgay *
               GREATEST(1, (COALESCE(nv.NgayXuatVien, now())::date - nv.NgayNhapVien::date))
          FROM NHAP_VIEN nv
          JOIN GIUONG g ON g.MaGiuong = nv.MaGiuong
         WHERE nv.MaNhapVien = p_MaNhapVien
    ), 0);
$$;

-- 2.4 View thống kê số bệnh nhân đang điều trị theo khoa (Phân hệ 5)
CREATE OR REPLACE VIEW vw_BenhNhanDangDieuTriTheoKhoa AS
SELECT k.MaKhoa, k.TenKhoa, COUNT(nv.MaNhapVien) AS SoBenhNhanDangDieuTri
  FROM KHOA k
  LEFT JOIN NHAP_VIEN nv ON nv.MaKhoa = k.MaKhoa AND nv.TrangThai <> 'Đã xuất viện'
 GROUP BY k.MaKhoa, k.TenKhoa;

/* =====================================================================
   3. THỦ TỤC / HÀM NGHIỆP VỤ
   ===================================================================== */

-- 3.1 Đăng nhập: ứng dụng gửi tên đăng nhập + chuỗi băm mật khẩu (băm ở Java).
--     Không có dòng trả về = đăng nhập thất bại.
CREATE OR REPLACE FUNCTION sp_DangNhap(p_TenDangNhap VARCHAR, p_MatKhauHash VARCHAR)
RETURNS TABLE (MaTK INT, VaiTro VARCHAR, MaBS INT, HoTen VARCHAR, MaKhoa INT, ChucVu VARCHAR)
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
    SELECT tk.MaTK, tk.VaiTro, tk.MaBS, bs.HoTen, bs.MaKhoa, bs.ChucVu
      FROM TAI_KHOAN tk
      LEFT JOIN BAC_SI bs ON bs.MaBS = tk.MaBS
     WHERE tk.TenDangNhap = p_TenDangNhap
       AND tk.MatKhauHash = p_MatKhauHash
       AND tk.HoatDong;
$$;

-- 3.2 Kê đơn thuốc: tự lấy đơn giá hiện hành của THUOC làm bản chụp giá.
--     Việc trừ kho do trigger trg_DonThuoc_KhoThuoc đảm nhiệm.
CREATE OR REPLACE PROCEDURE sp_KeDonThuoc(
    p_MaPK INT, p_MaThuoc INT, p_SoLuong INT, p_LieuDung VARCHAR DEFAULT NULL)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM PHIEU_KHAM WHERE MaPK = p_MaPK) THEN
        RAISE EXCEPTION 'Không tìm thấy phiếu khám.' USING ERRCODE = 'BV040';
    END IF;
    IF EXISTS (SELECT 1 FROM PHIEU_KHAM pk
                 JOIN NHAP_VIEN nv ON nv.MaNhapVien = pk.MaNhapVien
                WHERE pk.MaPK = p_MaPK AND nv.TrangThai = 'Đã xuất viện') THEN
        RAISE EXCEPTION 'Đợt nhập viện đã kết thúc, không thể kê thêm thuốc.' USING ERRCODE = 'BV041';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM THUOC WHERE MaThuoc = p_MaThuoc) THEN
        RAISE EXCEPTION 'Không tìm thấy thuốc.' USING ERRCODE = 'BV042';
    END IF;
    IF p_SoLuong IS NULL OR p_SoLuong <= 0 THEN
        RAISE EXCEPTION 'Số lượng phải lớn hơn 0.' USING ERRCODE = 'BV043';
    END IF;

    INSERT INTO DON_THUOC (MaPK, MaThuoc, SoLuong, DonGia, LieuDung)
    SELECT p_MaPK, MaThuoc, p_SoLuong, DonGia, p_LieuDung
      FROM THUOC
     WHERE MaThuoc = p_MaThuoc;
END;
$$;

-- 3.3 Chỉ định dịch vụ cận lâm sàng (cũng chụp giá hiện hành)
CREATE OR REPLACE PROCEDURE sp_ChiDinhDichVu(
    p_MaPK INT, p_MaDV INT, p_SoLuong INT DEFAULT 1)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM PHIEU_KHAM WHERE MaPK = p_MaPK) THEN
        RAISE EXCEPTION 'Không tìm thấy phiếu khám.' USING ERRCODE = 'BV050';
    END IF;
    IF EXISTS (SELECT 1 FROM PHIEU_KHAM pk
                 JOIN NHAP_VIEN nv ON nv.MaNhapVien = pk.MaNhapVien
                WHERE pk.MaPK = p_MaPK AND nv.TrangThai = 'Đã xuất viện') THEN
        RAISE EXCEPTION 'Đợt nhập viện đã kết thúc, không thể chỉ định thêm dịch vụ.' USING ERRCODE = 'BV051';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM DICH_VU WHERE MaDV = p_MaDV) THEN
        RAISE EXCEPTION 'Không tìm thấy dịch vụ.' USING ERRCODE = 'BV052';
    END IF;
    IF p_SoLuong IS NULL OR p_SoLuong <= 0 THEN
        RAISE EXCEPTION 'Số lượng phải lớn hơn 0.' USING ERRCODE = 'BV053';
    END IF;

    INSERT INTO CHI_TIET_DICH_VU (MaPK, MaDV, SoLuong, DonGia)
    SELECT p_MaPK, MaDV, p_SoLuong, DonGia
      FROM DICH_VU
     WHERE MaDV = p_MaDV;
END;
$$;

-- 3.4 Trưởng khoa duyệt xuất viện: Đang điều trị -> Chờ xuất viện
CREATE OR REPLACE PROCEDURE sp_DuyetXuatVien(p_MaNhapVien INT, p_MaBS INT)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_trangthai VARCHAR(20);
    v_makhoa    INT;
BEGIN
    SELECT TrangThai, MaKhoa
      INTO v_trangthai, v_makhoa
      FROM NHAP_VIEN
     WHERE MaNhapVien = p_MaNhapVien
       FOR UPDATE;                                   -- khóa dòng, tránh duyệt đồng thời

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Không tìm thấy đợt nhập viện.' USING ERRCODE = 'BV010';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM BAC_SI
                    WHERE MaBS = p_MaBS AND ChucVu = 'Trưởng khoa' AND MaKhoa = v_makhoa) THEN
        RAISE EXCEPTION 'Chỉ Trưởng khoa của khoa đang điều trị mới được duyệt xuất viện.'
            USING ERRCODE = 'BV011';
    END IF;
    IF v_trangthai <> 'Đang điều trị' THEN
        RAISE EXCEPTION 'Đợt nhập viện không ở trạng thái "Đang điều trị".'
            USING ERRCODE = 'BV012';
    END IF;

    UPDATE NHAP_VIEN
       SET TrangThai = 'Chờ xuất viện'
     WHERE MaNhapVien = p_MaNhapVien;
END;
$$;

-- 3.5 Admin chốt xuất viện + lập hóa đơn (một khối nguyên tử, ACID)
--     Việc trả giường về 'Trống' do trigger trg_NhapVien_TrangThaiGiuong lo.
--     Quy ước: BHYT chi trả = Tổng tiền x TyLeBHYT của bệnh nhân.
--     Dùng: SELECT * FROM sp_XuatVien(<MaNhapVien>);
CREATE OR REPLACE FUNCTION sp_XuatVien(p_MaNhapVien INT)
RETURNS SETOF HOA_DON
LANGUAGE plpgsql
AS $$
DECLARE
    v_mabn       INT;
    v_trangthai  VARCHAR(20);
    v_tiengiuong NUMERIC(18,0);
    v_tienthuoc  NUMERIC(18,0);
    v_tiendv     NUMERIC(18,0);
    v_tong       NUMERIC(18,0);
    v_tyle       SMALLINT;
    v_bhyt       NUMERIC(18,0);
    v_mahd       INT;
BEGIN
    SELECT MaBN, TrangThai
      INTO v_mabn, v_trangthai
      FROM NHAP_VIEN
     WHERE MaNhapVien = p_MaNhapVien
       FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Không tìm thấy đợt nhập viện.' USING ERRCODE = 'BV030';
    END IF;
    IF v_trangthai = 'Đã xuất viện' THEN
        RAISE EXCEPTION 'Bệnh nhân đã xuất viện, hóa đơn đã được lập.' USING ERRCODE = 'BV031';
    END IF;
    IF v_trangthai <> 'Chờ xuất viện' THEN
        RAISE EXCEPTION 'Đợt nhập viện chưa được Trưởng khoa duyệt xuất viện.' USING ERRCODE = 'BV032';
    END IF;

    -- Bước 1: chốt xuất viện (trigger sẽ trả giường về Trống)
    UPDATE NHAP_VIEN
       SET TrangThai = 'Đã xuất viện', NgayXuatVien = now()
     WHERE MaNhapVien = p_MaNhapVien;

    -- Bước 2: tính các khoản phí
    v_tiengiuong := fn_TinhTienGiuong(p_MaNhapVien);

    SELECT COALESCE(SUM(dt.SoLuong * dt.DonGia), 0)
      INTO v_tienthuoc
      FROM DON_THUOC dt
      JOIN PHIEU_KHAM pk ON pk.MaPK = dt.MaPK
     WHERE pk.MaNhapVien = p_MaNhapVien;

    SELECT COALESCE(SUM(ct.SoLuong * ct.DonGia), 0)
      INTO v_tiendv
      FROM CHI_TIET_DICH_VU ct
      JOIN PHIEU_KHAM pk ON pk.MaPK = ct.MaPK
     WHERE pk.MaNhapVien = p_MaNhapVien;

    v_tong := v_tiengiuong + v_tienthuoc + v_tiendv;

    SELECT TyLeBHYT INTO v_tyle FROM BENH_NHAN WHERE MaBN = v_mabn;
    v_bhyt := ROUND(v_tong * v_tyle / 100.0, 0);

    -- Bước 3: lập hóa đơn và chi tiết
    INSERT INTO HOA_DON (MaNhapVien, TongTien, TyLeBHYT, SoTienBHYT, SoTienBenhNhanTra)
    VALUES (p_MaNhapVien, v_tong, v_tyle, v_bhyt, v_tong - v_bhyt)
    RETURNING MaHD INTO v_mahd;

    INSERT INTO CHI_TIET_HOA_DON (MaHD, LoaiPhi, SoTien)
    VALUES (v_mahd, 'Tiền giường',  v_tiengiuong),
           (v_mahd, 'Tiền thuốc',   v_tienthuoc),
           (v_mahd, 'Tiền dịch vụ', v_tiendv);

    -- Trả hóa đơn vừa lập cho ứng dụng
    RETURN QUERY SELECT * FROM HOA_DON WHERE MaHD = v_mahd;
END;
$$;

/* =====================================================================
   4. BÁO CÁO (Phân hệ 5)
   ===================================================================== */

-- 4.1 Doanh thu viện phí theo khoa (p_MaKhoa = NULL: toàn viện - dành cho Admin)
CREATE OR REPLACE FUNCTION sp_BaoCaoDoanhThuTheoKhoa(
    p_TuNgay DATE, p_DenNgay DATE, p_MaKhoa INT DEFAULT NULL)
RETURNS TABLE (MaKhoa INT, TenKhoa VARCHAR, SoHoaDon BIGINT,
               TongDoanhThu NUMERIC, BHYTChiTra NUMERIC, BenhNhanTra NUMERIC)
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
    SELECT k.MaKhoa, k.TenKhoa,
           COUNT(hd.MaHD),
           COALESCE(SUM(hd.TongTien), 0),
           COALESCE(SUM(hd.SoTienBHYT), 0),
           COALESCE(SUM(hd.SoTienBenhNhanTra), 0)
      FROM KHOA k
      LEFT JOIN NHAP_VIEN nv ON nv.MaKhoa = k.MaKhoa
      LEFT JOIN HOA_DON  hd ON hd.MaNhapVien = nv.MaNhapVien
                           AND hd.NgayLap >= p_TuNgay
                           AND hd.NgayLap <  p_DenNgay + 1
     WHERE (p_MaKhoa IS NULL OR k.MaKhoa = p_MaKhoa)
     GROUP BY k.MaKhoa, k.TenKhoa
     ORDER BY 4 DESC;
$$;

-- 4.2 Doanh thu theo dịch vụ (p_MaKhoa = NULL: toàn viện)
CREATE OR REPLACE FUNCTION sp_BaoCaoDoanhThuTheoDichVu(
    p_TuNgay DATE, p_DenNgay DATE, p_MaKhoa INT DEFAULT NULL)
RETURNS TABLE (MaDV INT, TenDV VARCHAR, SoLuotSuDung BIGINT, DoanhThu NUMERIC)
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
    SELECT dv.MaDV, dv.TenDV,
           SUM(ct.SoLuong),
           SUM(ct.SoLuong * ct.DonGia)
      FROM CHI_TIET_DICH_VU ct
      JOIN DICH_VU    dv ON dv.MaDV = ct.MaDV
      JOIN PHIEU_KHAM pk ON pk.MaPK = ct.MaPK
      JOIN BAC_SI     bs ON bs.MaBS = pk.MaBS
     WHERE pk.NgayKham >= p_TuNgay
       AND pk.NgayKham <  p_DenNgay + 1
       AND (p_MaKhoa IS NULL OR bs.MaKhoa = p_MaKhoa)
     GROUP BY dv.MaDV, dv.TenDV
     ORDER BY 4 DESC;
$$;

/* =====================================================================
   5. BẢO MẬT VÀ PHÂN QUYỀN
   Role (nhóm quyền) -> Login (tài khoản đăng nhập thuộc role).
   ĐỔI MẬT KHẨU mẫu trước khi dùng thật.
   ===================================================================== */

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'role_admin') THEN
        CREATE ROLE role_admin NOLOGIN;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'role_bacsi') THEN
        CREATE ROLE role_bacsi NOLOGIN;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'role_dangnhap') THEN
        CREATE ROLE role_dangnhap NOLOGIN;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'login_admin') THEN
        CREATE ROLE login_admin LOGIN PASSWORD 'Admin@2026#BV' IN ROLE role_admin;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'login_bacsi') THEN
        CREATE ROLE login_bacsi LOGIN PASSWORD 'BacSi@2026#BV' IN ROLE role_bacsi;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'login_dangnhap') THEN
        CREATE ROLE login_dangnhap LOGIN PASSWORD 'DangNhap@2026#BV' IN ROLE role_dangnhap;
    END IF;
END;
$$;

-- 5.1 Thu hồi quyền mặc định của PUBLIC (PostgreSQL mặc định cho mọi người EXECUTE hàm)
REVOKE ALL ON ALL TABLES    IN SCHEMA public FROM PUBLIC;
REVOKE ALL ON ALL ROUTINES  IN SCHEMA public FROM PUBLIC;
GRANT USAGE ON SCHEMA public TO role_admin, role_bacsi, role_dangnhap;

-- 5.2 role_admin: toàn quyền dữ liệu + thực thi mọi hàm/thủ tục (không có quyền DDL)
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO role_admin;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO role_admin;
GRANT EXECUTE ON ALL ROUTINES IN SCHEMA public TO role_admin;

-- 5.3 role_dangnhap: kết nối ban đầu của ứng dụng, chỉ được gọi sp_DangNhap
GRANT EXECUTE ON FUNCTION sp_DangNhap(VARCHAR, VARCHAR) TO role_dangnhap;

-- 5.4 role_bacsi (dùng chung cho Trưởng khoa và Bác sĩ điều trị)
--     Quyền riêng của Trưởng khoa được kiểm soát trong sp_DuyetXuatVien.
GRANT SELECT ON KHOA, PHONG, GIUONG, BAC_SI, BENH_NHAN, NHAP_VIEN,
                THUOC, DICH_VU, DON_THUOC, CHI_TIET_DICH_VU TO role_bacsi;
GRANT SELECT, INSERT, UPDATE ON PHIEU_KHAM TO role_bacsi;       -- UPDATE để ghi chẩn đoán
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO role_bacsi;

-- Thêm thuốc / dịch vụ đi qua thủ tục (đơn giá luôn lấy đúng giá hiện hành,
-- bác sĩ không thể tự nhập DonGia). Thủ tục và trigger chạy SECURITY DEFINER
-- nên không cần cấp INSERT/UPDATE trực tiếp trên DON_THUOC, THUOC, NHAP_VIEN.
GRANT EXECUTE ON PROCEDURE sp_KeDonThuoc(INT, INT, INT, VARCHAR)     TO role_bacsi;
GRANT EXECUTE ON PROCEDURE sp_ChiDinhDichVu(INT, INT, INT)           TO role_bacsi;
GRANT EXECUTE ON PROCEDURE sp_DuyetXuatVien(INT, INT)                TO role_bacsi;
GRANT EXECUTE ON FUNCTION  sp_BaoCaoDoanhThuTheoKhoa(DATE, DATE, INT)   TO role_bacsi;
GRANT EXECUTE ON FUNCTION  sp_BaoCaoDoanhThuTheoDichVu(DATE, DATE, INT) TO role_bacsi;
GRANT EXECUTE ON FUNCTION  fn_BenhNhanTheoKhoa(INT)                  TO role_bacsi;
GRANT SELECT  ON vw_DanhSachBenhNhanTheoKhoa, vw_BenhNhanDangDieuTriTheoKhoa TO role_bacsi;

-- Cấm tường minh: không có quyền trên tài khoản và hóa đơn
-- (PostgreSQL không có DENY; không cấp quyền hoặc REVOKE là bị từ chối)
REVOKE ALL ON TAI_KHOAN, HOA_DON, CHI_TIET_HOA_DON FROM role_bacsi;
-- Bác sĩ không được xóa dữ liệu nghiệp vụ (không cấp DELETE)
REVOKE DELETE ON BENH_NHAN, NHAP_VIEN, PHIEU_KHAM, DON_THUOC, CHI_TIET_DICH_VU FROM role_bacsi;

SELECT 'Hoàn tất: trigger, function, view, procedure, báo cáo, phân quyền.' AS ketqua;
