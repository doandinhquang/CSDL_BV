/* =====================================================================
   ĐỒ ÁN CSDL - QUẢN LÝ BỆNH VIỆN - PHIÊN BẢN POSTGRESQL
   Script 3/4: DỮ LIỆU MẪU + KỊCH BẢN TEST
   Chạy SAU PG_01_TaoBang.sql và PG_02_LapTrinh.sql, trên CSDL mới.
   Chạy PHẦN A một lần, rồi chạy lần lượt từng phần T1..T7 (bôi đen từng
   phần, nhấn F5 trong pgAdmin / Execute). Thông báo "Đã chặn đúng..."
   nằm ở tab Messages (pgAdmin) hoặc hiện thẳng trong psql (NOTICE).
   ===================================================================== */

/* =====================================================================
   PHẦN A: DỮ LIỆU MẪU
   ===================================================================== */
INSERT INTO KHOA (TenKhoa) VALUES ('Nội'), ('Ngoại'), ('Nhi');

INSERT INTO BAC_SI (HoTen, MaKhoa, ChucVu, SoDienThoai) VALUES
 ('Trần Minh Quân', (SELECT MaKhoa FROM KHOA WHERE TenKhoa = 'Nội'),   'Trưởng khoa', '0901000001'),
 ('Lê Thu Hà',      (SELECT MaKhoa FROM KHOA WHERE TenKhoa = 'Nội'),   'Điều trị',    '0901000002'),
 ('Phạm Văn Đức',   (SELECT MaKhoa FROM KHOA WHERE TenKhoa = 'Ngoại'), 'Trưởng khoa', '0901000003'),
 ('Nguyễn Thị Lan', (SELECT MaKhoa FROM KHOA WHERE TenKhoa = 'Nhi'),   'Trưởng khoa', '0901000004');

-- Mật khẩu demo: '123456' (SHA-256). Thực tế do ứng dụng Java băm trước khi lưu.
INSERT INTO TAI_KHOAN (TenDangNhap, MatKhauHash, VaiTro, MaBS) VALUES
 ('admin',   '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', 'Admin', NULL),
 ('bs_quan', '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', 'BacSi',
            (SELECT MaBS FROM BAC_SI WHERE HoTen = 'Trần Minh Quân')),
 ('bs_ha',   '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', 'BacSi',
            (SELECT MaBS FROM BAC_SI WHERE HoTen = 'Lê Thu Hà'));

INSERT INTO PHONG (MaKhoa, TenPhong) VALUES
 ((SELECT MaKhoa FROM KHOA WHERE TenKhoa = 'Nội'),   'P101'),
 ((SELECT MaKhoa FROM KHOA WHERE TenKhoa = 'Nội'),   'P102'),
 ((SELECT MaKhoa FROM KHOA WHERE TenKhoa = 'Ngoại'), 'P201'),
 ((SELECT MaKhoa FROM KHOA WHERE TenKhoa = 'Nhi'),   'P301');

INSERT INTO GIUONG (MaPhong, TenGiuong, DonGiaNgay) VALUES
 ((SELECT MaPhong FROM PHONG WHERE TenPhong = 'P101'), 'G01', 300000),
 ((SELECT MaPhong FROM PHONG WHERE TenPhong = 'P101'), 'G02', 300000),
 ((SELECT MaPhong FROM PHONG WHERE TenPhong = 'P102'), 'G01', 350000),
 ((SELECT MaPhong FROM PHONG WHERE TenPhong = 'P201'), 'G01', 400000),
 ((SELECT MaPhong FROM PHONG WHERE TenPhong = 'P301'), 'G01', 250000);

INSERT INTO THUOC (TenThuoc, DonViTinh, DonGia, SoLuongTon) VALUES
 ('Paracetamol 500mg', 'Viên', 2000, 500),
 ('Amoxicillin 500mg', 'Viên', 3500, 200),
 ('Omeprazole 20mg',   'Viên', 5000, 100),
 ('Vitamin C 500mg',   'Viên', 1000, 50);

INSERT INTO DICH_VU (TenDV, DonGia) VALUES
 ('Xét nghiệm máu',  150000),
 ('Siêu âm ổ bụng', 200000),
 ('X-quang ngực',    180000);

-- TyLeBHYT không nhập tay: trigger tự tính từ ký tự đầu của mã thẻ
INSERT INTO BENH_NHAN (HoTen, NgaySinh, GioiTinh, DiaChi, SoDienThoai, MaTheBHYT) VALUES
 ('Nguyễn Văn An',  '1985-03-12', 'Nam', 'Hà Nội',    '0912000001', '100000000000001'),
 ('Trần Thị Bình',  '1990-07-25', 'Nữ',  'Hà Nội',    '0912000002', '200000000000002'),
 ('Lê Hoàng Cường', '2001-11-02', 'Nam', 'Hải Phòng', '0912000003', NULL);

/* =====================================================================
   T1: TRIGGER BHYT
   Kỳ vọng: An = 100, Bình = 80, Cường = 0
   ===================================================================== */
SELECT HoTen, MaTheBHYT, TyLeBHYT FROM BENH_NHAN ORDER BY MaBN;

/* =====================================================================
   T2: NHẬP VIỆN + TRIGGER GIƯỜNG
   Bình nhập viện khoa Nội, giường đầu tiên của khoa (300.000đ/ngày),
   nhập viện từ 3 ngày trước.
   Kỳ vọng: giường chuyển 'Đang sử dụng'; 2 lần thử sau đều bị chặn.
   ===================================================================== */
DO $$
DECLARE
    v_noi INT; v_ngoai INT; v_binh INT; v_an INT; v_gnoi INT; v_gngoai INT;
BEGIN
    SELECT MaKhoa INTO v_noi   FROM KHOA WHERE TenKhoa = 'Nội';
    SELECT MaKhoa INTO v_ngoai FROM KHOA WHERE TenKhoa = 'Ngoại';
    SELECT MaBN INTO v_binh FROM BENH_NHAN WHERE HoTen = 'Trần Thị Bình';
    SELECT MaBN INTO v_an   FROM BENH_NHAN WHERE HoTen = 'Nguyễn Văn An';

    SELECT g.MaGiuong INTO v_gnoi FROM GIUONG g JOIN PHONG p ON p.MaPhong = g.MaPhong
     WHERE p.MaKhoa = v_noi ORDER BY g.MaGiuong LIMIT 1;
    SELECT g.MaGiuong INTO v_gngoai FROM GIUONG g JOIN PHONG p ON p.MaPhong = g.MaPhong
     WHERE p.MaKhoa = v_ngoai ORDER BY g.MaGiuong LIMIT 1;

    INSERT INTO NHAP_VIEN (MaBN, MaKhoa, MaGiuong, NgayNhapVien)
    VALUES (v_binh, v_noi, v_gnoi, now() - interval '3 days');
    RAISE NOTICE 'Đã cho Trần Thị Bình nhập viện khoa Nội.';

    RAISE NOTICE '--- Xếp An vào giường đang có người (kỳ vọng: bị chặn) ---';
    BEGIN
        INSERT INTO NHAP_VIEN (MaBN, MaKhoa, MaGiuong) VALUES (v_an, v_noi, v_gnoi);
        RAISE NOTICE 'LỖI: không chặn được!';
    EXCEPTION WHEN OTHERS THEN
        RAISE NOTICE 'Đã chặn đúng [%]: %', SQLSTATE, SQLERRM;
    END;

    RAISE NOTICE '--- Xếp An khoa Nội vào giường khoa Ngoại (kỳ vọng: bị chặn, BV001) ---';
    BEGIN
        INSERT INTO NHAP_VIEN (MaBN, MaKhoa, MaGiuong) VALUES (v_an, v_noi, v_gngoai);
        RAISE NOTICE 'LỖI: không chặn được!';
    EXCEPTION WHEN OTHERS THEN
        RAISE NOTICE 'Đã chặn đúng [%]: %', SQLSTATE, SQLERRM;
    END;
END;
$$;

-- Kỳ vọng: giường G01 của P101 là 'Đang sử dụng', các giường khác 'Trống'
SELECT MaGiuong, TenGiuong, TrangThai FROM GIUONG ORDER BY MaGiuong;

/* =====================================================================
   T3: KHÁM, KÊ ĐƠN, CHỈ ĐỊNH DỊCH VỤ + TRIGGER KHO DƯỢC
   Kỳ vọng: Paracetamol 500 -> 490; Amoxicillin 200 -> 180;
            kê Vitamin C 9999 viên bị chặn (BV003), tồn kho vẫn 50.
   ===================================================================== */
DO $$
DECLARE
    v_binh INT; v_nv INT; v_bs INT; v_pk INT;
    v_para INT; v_amox INT; v_vitc INT; v_xn INT; v_sa INT;
BEGIN
    SELECT MaBN INTO v_binh FROM BENH_NHAN WHERE HoTen = 'Trần Thị Bình';
    SELECT MaNhapVien INTO v_nv FROM NHAP_VIEN WHERE MaBN = v_binh AND TrangThai <> 'Đã xuất viện';
    SELECT MaBS INTO v_bs FROM BAC_SI WHERE HoTen = 'Lê Thu Hà';

    INSERT INTO PHIEU_KHAM (MaBN, MaBS, MaNhapVien, ChanDoan)
    VALUES (v_binh, v_bs, v_nv, 'Viêm dạ dày cấp')
    RETURNING MaPK INTO v_pk;

    SELECT MaThuoc INTO v_para FROM THUOC WHERE TenThuoc LIKE 'Paracetamol%';
    SELECT MaThuoc INTO v_amox FROM THUOC WHERE TenThuoc LIKE 'Amoxicillin%';
    SELECT MaThuoc INTO v_vitc FROM THUOC WHERE TenThuoc LIKE 'Vitamin C%';
    SELECT MaDV INTO v_xn FROM DICH_VU WHERE TenDV = 'Xét nghiệm máu';
    SELECT MaDV INTO v_sa FROM DICH_VU WHERE TenDV LIKE 'Siêu âm%';

    CALL sp_KeDonThuoc(v_pk, v_para, 10, '2 viên/lần, 2 lần/ngày');
    CALL sp_KeDonThuoc(v_pk, v_amox, 20, '1 viên/lần, 3 lần/ngày');
    CALL sp_ChiDinhDichVu(v_pk, v_xn, 1);
    CALL sp_ChiDinhDichVu(v_pk, v_sa, 1);
    RAISE NOTICE 'Đã lập phiếu khám %, kê 2 loại thuốc và chỉ định 2 dịch vụ.', v_pk;

    RAISE NOTICE '--- Kê vượt tồn kho (kỳ vọng: bị chặn, BV003) ---';
    BEGIN
        CALL sp_KeDonThuoc(v_pk, v_vitc, 9999);
        RAISE NOTICE 'LỖI: không chặn được!';
    EXCEPTION WHEN OTHERS THEN
        RAISE NOTICE 'Đã chặn đúng [%]: %', SQLSTATE, SQLERRM;
    END;
END;
$$;

SELECT TenThuoc, SoLuongTon FROM THUOC ORDER BY MaThuoc;
SELECT * FROM DON_THUOC ORDER BY MaDon;
SELECT * FROM CHI_TIET_DICH_VU ORDER BY MaCT;

/* =====================================================================
   T4: DUYỆT XUẤT VIỆN (TRƯỞNG KHOA)
   Kỳ vọng: xuất viện khi chưa duyệt -> lỗi BV032; bác sĩ điều trị duyệt
            -> lỗi BV011; Trưởng khoa Ngoại duyệt khoa Nội -> lỗi BV011;
            Trưởng khoa Nội duyệt -> trạng thái 'Chờ xuất viện'.
   ===================================================================== */
DO $$
DECLARE
    v_binh INT; v_nv INT; v_bs_dieutri INT; v_truong_noi INT; v_truong_ngoai INT;
BEGIN
    SELECT MaBN INTO v_binh FROM BENH_NHAN WHERE HoTen = 'Trần Thị Bình';
    SELECT MaNhapVien INTO v_nv FROM NHAP_VIEN WHERE MaBN = v_binh AND TrangThai <> 'Đã xuất viện';
    SELECT MaBS INTO v_bs_dieutri  FROM BAC_SI WHERE HoTen = 'Lê Thu Hà';
    SELECT MaBS INTO v_truong_noi  FROM BAC_SI WHERE HoTen = 'Trần Minh Quân';
    SELECT MaBS INTO v_truong_ngoai FROM BAC_SI WHERE HoTen = 'Phạm Văn Đức';

    RAISE NOTICE '--- Admin chốt khi chưa duyệt (kỳ vọng: lỗi) ---';
    BEGIN
        PERFORM sp_XuatVien(v_nv);
        RAISE NOTICE 'LỖI: không chặn được!';
    EXCEPTION WHEN OTHERS THEN
        RAISE NOTICE 'Đã chặn đúng [%]: %', SQLSTATE, SQLERRM;
    END;

    RAISE NOTICE '--- Bác sĩ điều trị duyệt (kỳ vọng: lỗi) ---';
    BEGIN
        CALL sp_DuyetXuatVien(v_nv, v_bs_dieutri);
        RAISE NOTICE 'LỖI: không chặn được!';
    EXCEPTION WHEN OTHERS THEN
        RAISE NOTICE 'Đã chặn đúng [%]: %', SQLSTATE, SQLERRM;
    END;

    RAISE NOTICE '--- Trưởng khoa Ngoại duyệt bệnh nhân khoa Nội (kỳ vọng: lỗi) ---';
    BEGIN
        CALL sp_DuyetXuatVien(v_nv, v_truong_ngoai);
        RAISE NOTICE 'LỖI: không chặn được!';
    EXCEPTION WHEN OTHERS THEN
        RAISE NOTICE 'Đã chặn đúng [%]: %', SQLSTATE, SQLERRM;
    END;

    RAISE NOTICE '--- Trưởng khoa Nội duyệt (kỳ vọng: thành công) ---';
    CALL sp_DuyetXuatVien(v_nv, v_truong_noi);
END;
$$;

SELECT MaNhapVien, TrangThai, NgayXuatVien FROM NHAP_VIEN;

/* =====================================================================
   T5: ADMIN CHỐT XUẤT VIỆN + LẬP HÓA ĐƠN
   Kỳ vọng (nếu chạy ngay sau các bước trên):
     Tiền giường  = 3 ngày x 300.000          =   900.000
     Tiền thuốc   = 10x2.000 + 20x3.500       =    90.000
     Tiền dịch vụ = 150.000 + 200.000         =   350.000
     Tổng tiền                                =  1.340.000
     BHYT 80%                                 =  1.072.000
     Bệnh nhân trả                            =    268.000
     Giường trở về 'Trống'; gọi lần 2 -> bị chặn (BV031).
   ===================================================================== */
SELECT * FROM sp_XuatVien(
    (SELECT MaNhapVien FROM NHAP_VIEN WHERE TrangThai = 'Chờ xuất viện' LIMIT 1));

SELECT * FROM CHI_TIET_HOA_DON ORDER BY MaCTHD;
SELECT MaGiuong, TenGiuong, TrangThai FROM GIUONG ORDER BY MaGiuong;

DO $$
DECLARE
    v_nv INT;
BEGIN
    SELECT MaNhapVien INTO v_nv FROM NHAP_VIEN WHERE TrangThai = 'Đã xuất viện' LIMIT 1;
    RAISE NOTICE '--- Chốt lần 2 (kỳ vọng: bị chặn, BV031) ---';
    BEGIN
        PERFORM sp_XuatVien(v_nv);
        RAISE NOTICE 'LỖI: không chặn được!';
    EXCEPTION WHEN OTHERS THEN
        RAISE NOTICE 'Đã chặn đúng [%]: %', SQLSTATE, SQLERRM;
    END;
END;
$$;

/* =====================================================================
   T6: VIEW, FUNCTION, BÁO CÁO, ĐĂNG NHẬP
   ===================================================================== */
-- Bệnh nhân khoa Nội (hàm lọc theo khoa)
SELECT MaNhapVien, HoTen, TenKhoa, TenPhong, TenGiuong, NgayNhapVien, NgayXuatVien, TrangThai
  FROM fn_BenhNhanTheoKhoa((SELECT MaKhoa FROM KHOA WHERE TenKhoa = 'Nội'));

-- Số bệnh nhân đang điều trị theo khoa
SELECT * FROM vw_BenhNhanDangDieuTriTheoKhoa ORDER BY MaKhoa;

-- Doanh thu theo khoa / theo dịch vụ
SELECT * FROM sp_BaoCaoDoanhThuTheoKhoa('2000-01-01', CURRENT_DATE);
SELECT * FROM sp_BaoCaoDoanhThuTheoDichVu('2000-01-01', CURRENT_DATE);

-- Đăng nhập đúng (kỳ vọng: 1 dòng) và sai mật khẩu (kỳ vọng: 0 dòng)
SELECT * FROM sp_DangNhap('bs_quan', '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92');
SELECT * FROM sp_DangNhap('bs_quan', 'sai-mat-khau');

/* =====================================================================
   T7: PHÂN QUYỀN (chạy bằng tài khoản quản trị, giả lập login_bacsi)
   Kỳ vọng: bác sĩ đọc được danh mục thuốc; đọc HOA_DON, xóa bệnh nhân,
            gọi sp_XuatVien đều bị từ chối (SQLSTATE 42501).
   Nhớ chạy RESET ROLE ở cuối để quay lại tài khoản quản trị.
   ===================================================================== */
SET ROLE login_bacsi;

-- Được phép
SELECT TenThuoc, SoLuongTon FROM THUOC ORDER BY MaThuoc LIMIT 3;

DO $$
BEGIN
    RAISE NOTICE '--- login_bacsi đọc HOA_DON (kỳ vọng: bị từ chối) ---';
    BEGIN
        PERFORM 1 FROM HOA_DON LIMIT 1;
        RAISE NOTICE 'LỖI: không chặn được!';
    EXCEPTION WHEN insufficient_privilege THEN
        RAISE NOTICE 'Đã chặn đúng [%]: %', SQLSTATE, SQLERRM;
    END;

    RAISE NOTICE '--- login_bacsi xóa BENH_NHAN (kỳ vọng: bị từ chối) ---';
    BEGIN
        DELETE FROM BENH_NHAN WHERE MaBN = -1;
        RAISE NOTICE 'LỖI: không chặn được!';
    EXCEPTION WHEN insufficient_privilege THEN
        RAISE NOTICE 'Đã chặn đúng [%]: %', SQLSTATE, SQLERRM;
    END;

    RAISE NOTICE '--- login_bacsi gọi sp_XuatVien (kỳ vọng: bị từ chối) ---';
    BEGIN
        PERFORM sp_XuatVien(-1);
        RAISE NOTICE 'LỖI: không chặn được!';
    EXCEPTION WHEN insufficient_privilege THEN
        RAISE NOTICE 'Đã chặn đúng [%]: %', SQLSTATE, SQLERRM;
    END;
END;
$$;

RESET ROLE;
