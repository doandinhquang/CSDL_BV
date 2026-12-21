/* =====================================================================
   ĐỒ ÁN CSDL - QUẢN LÝ BỆNH VIỆN - PHIÊN BẢN POSTGRESQL (14 trở lên)
   Script 1/4: tạo 14 bảng.

   CHUẨN BỊ (làm một lần, ngoài script này):
   1. Tạo CSDL bằng pgAdmin (chuột phải Databases > Create > Database,
      tên: quanlybenhvien, Encoding: UTF8) hoặc chạy trong psql:
          CREATE DATABASE quanlybenhvien ENCODING 'UTF8' TEMPLATE template0;
      (CREATE DATABASE không chạy được chung với các lệnh khác trong một script)
   2. Kết nối vào CSDL quanlybenhvien rồi chạy script này.

   Ghi chú đặt tên: PostgreSQL tự đổi tên không đặt trong dấu nháy kép
   thành chữ thường, nên KHOA/MaKhoa vẫn viết được như bình thường và
   sẽ được lưu là khoa/makhoa. Tên bảng, cột, hàm giữ nguyên như bản
   SQL Server để đối chiếu với báo cáo.
   ===================================================================== */

/* (Tùy chọn) Xóa bảng cũ để tạo lại từ đầu. CẢNH BÁO: mất toàn bộ dữ liệu.
DROP TABLE IF EXISTS CHI_TIET_HOA_DON, HOA_DON, CHI_TIET_DICH_VU, DON_THUOC,
                     DICH_VU, THUOC, PHIEU_KHAM, NHAP_VIEN, BENH_NHAN,
                     GIUONG, PHONG, TAI_KHOAN, BAC_SI, KHOA CASCADE;
*/

/* =====================================================================
   NHÓM 1: NHÂN SỰ & CƠ SỞ VẬT CHẤT
   ===================================================================== */

CREATE TABLE KHOA (
    MaKhoa   INT GENERATED ALWAYS AS IDENTITY,
    TenKhoa  VARCHAR(100) NOT NULL,
    CONSTRAINT PK_KHOA PRIMARY KEY (MaKhoa),
    CONSTRAINT UQ_KHOA_TenKhoa UNIQUE (TenKhoa)
);

CREATE TABLE BAC_SI (
    MaBS         INT GENERATED ALWAYS AS IDENTITY,
    HoTen        VARCHAR(100) NOT NULL,
    MaKhoa       INT          NOT NULL,
    ChucVu       VARCHAR(20)  NOT NULL DEFAULT 'Điều trị',
    SoDienThoai  VARCHAR(15),
    CONSTRAINT PK_BAC_SI PRIMARY KEY (MaBS),
    CONSTRAINT FK_BAC_SI_KHOA FOREIGN KEY (MaKhoa) REFERENCES KHOA(MaKhoa),
    CONSTRAINT CK_BAC_SI_ChucVu CHECK (ChucVu IN ('Trưởng khoa', 'Điều trị'))
);
-- Mỗi khoa chỉ có tối đa 1 Trưởng khoa (chỉ mục duy nhất có điều kiện)
CREATE UNIQUE INDEX UX_BAC_SI_TruongKhoa ON BAC_SI (MaKhoa) WHERE ChucVu = 'Trưởng khoa';

CREATE TABLE TAI_KHOAN (
    MaTK         INT GENERATED ALWAYS AS IDENTITY,
    TenDangNhap  VARCHAR(50)  NOT NULL,
    MatKhauHash  VARCHAR(255) NOT NULL,        -- chuỗi băm (SHA-256 + salt / BCrypt), không lưu mật khẩu thô
    VaiTro       VARCHAR(10)  NOT NULL,        -- 'Admin' hoặc 'BacSi'
    MaBS         INT,                          -- NULL với tài khoản Admin
    HoatDong     BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT PK_TAI_KHOAN PRIMARY KEY (MaTK),
    CONSTRAINT UQ_TAI_KHOAN_TenDangNhap UNIQUE (TenDangNhap),
    CONSTRAINT FK_TAI_KHOAN_BAC_SI FOREIGN KEY (MaBS) REFERENCES BAC_SI(MaBS),
    CONSTRAINT CK_TAI_KHOAN_VaiTro CHECK (VaiTro IN ('Admin', 'BacSi')),
    -- Admin thì không gắn bác sĩ; BacSi thì bắt buộc gắn bác sĩ
    CONSTRAINT CK_TAI_KHOAN_VaiTro_MaBS CHECK (
           (VaiTro = 'Admin' AND MaBS IS NULL)
        OR (VaiTro = 'BacSi' AND MaBS IS NOT NULL))
);
-- Mỗi bác sĩ chỉ có 1 tài khoản
CREATE UNIQUE INDEX UX_TAI_KHOAN_MaBS ON TAI_KHOAN (MaBS) WHERE MaBS IS NOT NULL;

CREATE TABLE PHONG (
    MaPhong   INT GENERATED ALWAYS AS IDENTITY,
    MaKhoa    INT         NOT NULL,
    TenPhong  VARCHAR(50) NOT NULL,
    CONSTRAINT PK_PHONG PRIMARY KEY (MaPhong),
    CONSTRAINT FK_PHONG_KHOA FOREIGN KEY (MaKhoa) REFERENCES KHOA(MaKhoa),
    CONSTRAINT UQ_PHONG_Khoa_Ten UNIQUE (MaKhoa, TenPhong)
);

CREATE TABLE GIUONG (
    MaGiuong    INT GENERATED ALWAYS AS IDENTITY,
    MaPhong     INT           NOT NULL,
    TenGiuong   VARCHAR(50)   NOT NULL,
    DonGiaNgay  NUMERIC(18,0) NOT NULL,         -- đơn giá giường / ngày
    TrangThai   VARCHAR(20)   NOT NULL DEFAULT 'Trống',
    CONSTRAINT PK_GIUONG PRIMARY KEY (MaGiuong),
    CONSTRAINT FK_GIUONG_PHONG FOREIGN KEY (MaPhong) REFERENCES PHONG(MaPhong),
    CONSTRAINT UQ_GIUONG_Phong_Ten UNIQUE (MaPhong, TenGiuong),
    CONSTRAINT CK_GIUONG_DonGiaNgay CHECK (DonGiaNgay >= 0),
    CONSTRAINT CK_GIUONG_TrangThai CHECK (TrangThai IN ('Trống', 'Đang sử dụng'))
);

/* =====================================================================
   NHÓM 2: BỆNH NHÂN & KHÁM CHỮA BỆNH
   ===================================================================== */

CREATE TABLE BENH_NHAN (
    MaBN         INT GENERATED ALWAYS AS IDENTITY,
    HoTen        VARCHAR(100) NOT NULL,
    NgaySinh     DATE         NOT NULL,
    GioiTinh     VARCHAR(5)   NOT NULL,
    DiaChi       VARCHAR(200),
    SoDienThoai  VARCHAR(15),
    MaTheBHYT    VARCHAR(15),                   -- NULL nếu không có thẻ BHYT
    TyLeBHYT     SMALLINT     NOT NULL DEFAULT 0, -- do Trigger tự tính từ mã thẻ
    CONSTRAINT PK_BENH_NHAN PRIMARY KEY (MaBN),
    CONSTRAINT CK_BENH_NHAN_GioiTinh CHECK (GioiTinh IN ('Nam', 'Nữ', 'Khác')),
    CONSTRAINT CK_BENH_NHAN_NgaySinh CHECK (NgaySinh <= CURRENT_DATE),
    CONSTRAINT CK_BENH_NHAN_TyLeBHYT CHECK (TyLeBHYT BETWEEN 0 AND 100)
);

CREATE TABLE NHAP_VIEN (
    MaNhapVien    INT GENERATED ALWAYS AS IDENTITY,
    MaBN          INT         NOT NULL,
    MaKhoa        INT         NOT NULL,
    MaGiuong      INT         NOT NULL,
    NgayNhapVien  TIMESTAMP(0) NOT NULL DEFAULT now(),
    NgayXuatVien  TIMESTAMP(0),
    TrangThai     VARCHAR(20) NOT NULL DEFAULT 'Đang điều trị',
    CONSTRAINT PK_NHAP_VIEN PRIMARY KEY (MaNhapVien),
    CONSTRAINT FK_NHAP_VIEN_BENH_NHAN FOREIGN KEY (MaBN)     REFERENCES BENH_NHAN(MaBN),
    CONSTRAINT FK_NHAP_VIEN_KHOA      FOREIGN KEY (MaKhoa)   REFERENCES KHOA(MaKhoa),
    CONSTRAINT FK_NHAP_VIEN_GIUONG    FOREIGN KEY (MaGiuong) REFERENCES GIUONG(MaGiuong),
    CONSTRAINT CK_NHAP_VIEN_TrangThai CHECK (TrangThai IN ('Đang điều trị', 'Chờ xuất viện', 'Đã xuất viện')),
    CONSTRAINT CK_NHAP_VIEN_Ngay CHECK (NgayXuatVien IS NULL OR NgayXuatVien >= NgayNhapVien),
    -- Đã xuất viện thì bắt buộc có NgayXuatVien; các trạng thái còn lại thì phải NULL
    CONSTRAINT CK_NHAP_VIEN_XuatVien CHECK (
           (TrangThai =  'Đã xuất viện' AND NgayXuatVien IS NOT NULL)
        OR (TrangThai <> 'Đã xuất viện' AND NgayXuatVien IS NULL))
);
-- Một giường chỉ phục vụ 1 đợt nhập viện chưa xuất viện
CREATE UNIQUE INDEX UX_NHAP_VIEN_Giuong_DangDung ON NHAP_VIEN (MaGiuong) WHERE TrangThai <> 'Đã xuất viện';
-- Một bệnh nhân chỉ có 1 đợt nhập viện chưa xuất viện tại một thời điểm
CREATE UNIQUE INDEX UX_NHAP_VIEN_BenhNhan_DangDieuTri ON NHAP_VIEN (MaBN) WHERE TrangThai <> 'Đã xuất viện';

CREATE TABLE PHIEU_KHAM (
    MaPK         INT GENERATED ALWAYS AS IDENTITY,
    MaBN         INT          NOT NULL,
    MaBS         INT          NOT NULL,
    MaNhapVien   INT,                           -- NULL nếu là lần khám chưa nhập viện
    NgayKham     TIMESTAMP(0) NOT NULL DEFAULT now(),
    ChanDoan     VARCHAR(500),
    CONSTRAINT PK_PHIEU_KHAM PRIMARY KEY (MaPK),
    CONSTRAINT FK_PHIEU_KHAM_BENH_NHAN FOREIGN KEY (MaBN)       REFERENCES BENH_NHAN(MaBN),
    CONSTRAINT FK_PHIEU_KHAM_BAC_SI    FOREIGN KEY (MaBS)       REFERENCES BAC_SI(MaBS),
    CONSTRAINT FK_PHIEU_KHAM_NHAP_VIEN FOREIGN KEY (MaNhapVien) REFERENCES NHAP_VIEN(MaNhapVien)
);

/* =====================================================================
   NHÓM 3: DƯỢC & DỊCH VỤ
   ===================================================================== */

CREATE TABLE THUOC (
    MaThuoc      INT GENERATED ALWAYS AS IDENTITY,
    TenThuoc     VARCHAR(150)  NOT NULL,
    DonViTinh    VARCHAR(30)   NOT NULL,
    DonGia       NUMERIC(18,0) NOT NULL,        -- đơn giá hiện hành
    SoLuongTon   INT           NOT NULL DEFAULT 0,
    CONSTRAINT PK_THUOC PRIMARY KEY (MaThuoc),
    CONSTRAINT CK_THUOC_DonGia CHECK (DonGia >= 0),
    CONSTRAINT CK_THUOC_SoLuongTon CHECK (SoLuongTon >= 0)   -- lớp bảo vệ thứ hai cho Trigger kho dược
);

CREATE TABLE DICH_VU (
    MaDV    INT GENERATED ALWAYS AS IDENTITY,
    TenDV   VARCHAR(150)  NOT NULL,
    DonGia  NUMERIC(18,0) NOT NULL,             -- đơn giá hiện hành
    CONSTRAINT PK_DICH_VU PRIMARY KEY (MaDV),
    CONSTRAINT UQ_DICH_VU_TenDV UNIQUE (TenDV),
    CONSTRAINT CK_DICH_VU_DonGia CHECK (DonGia >= 0)
);

CREATE TABLE DON_THUOC (
    MaDon     INT GENERATED ALWAYS AS IDENTITY,
    MaPK      INT           NOT NULL,
    MaThuoc   INT           NOT NULL,
    SoLuong   INT           NOT NULL,
    DonGia    NUMERIC(18,0) NOT NULL,           -- đơn giá tại thời điểm kê (bản chụp giá)
    LieuDung  VARCHAR(200),
    CONSTRAINT PK_DON_THUOC PRIMARY KEY (MaDon),
    CONSTRAINT FK_DON_THUOC_PHIEU_KHAM FOREIGN KEY (MaPK)    REFERENCES PHIEU_KHAM(MaPK),
    CONSTRAINT FK_DON_THUOC_THUOC      FOREIGN KEY (MaThuoc) REFERENCES THUOC(MaThuoc),
    CONSTRAINT UQ_DON_THUOC_PK_Thuoc UNIQUE (MaPK, MaThuoc),
    CONSTRAINT CK_DON_THUOC_SoLuong CHECK (SoLuong > 0),
    CONSTRAINT CK_DON_THUOC_DonGia CHECK (DonGia >= 0)
);

CREATE TABLE CHI_TIET_DICH_VU (
    MaCT     INT GENERATED ALWAYS AS IDENTITY,
    MaPK     INT           NOT NULL,
    MaDV     INT           NOT NULL,
    SoLuong  INT           NOT NULL DEFAULT 1,
    DonGia   NUMERIC(18,0) NOT NULL,            -- đơn giá tại thời điểm chỉ định (bản chụp giá)
    CONSTRAINT PK_CHI_TIET_DICH_VU PRIMARY KEY (MaCT),
    CONSTRAINT FK_CTDV_PHIEU_KHAM FOREIGN KEY (MaPK) REFERENCES PHIEU_KHAM(MaPK),
    CONSTRAINT FK_CTDV_DICH_VU    FOREIGN KEY (MaDV) REFERENCES DICH_VU(MaDV),
    CONSTRAINT UQ_CTDV_PK_DV UNIQUE (MaPK, MaDV),
    CONSTRAINT CK_CTDV_SoLuong CHECK (SoLuong > 0),
    CONSTRAINT CK_CTDV_DonGia CHECK (DonGia >= 0)
);

/* =====================================================================
   NHÓM 4: TÀI CHÍNH
   ===================================================================== */

CREATE TABLE HOA_DON (
    MaHD               INT GENERATED ALWAYS AS IDENTITY,
    MaNhapVien         INT           NOT NULL,  -- mỗi đợt nhập viện có đúng 1 hóa đơn
    NgayLap            TIMESTAMP(0)  NOT NULL DEFAULT now(),
    TongTien           NUMERIC(18,0) NOT NULL DEFAULT 0,
    TyLeBHYT           SMALLINT      NOT NULL DEFAULT 0,   -- tỷ lệ áp dụng tại thời điểm lập hóa đơn
    SoTienBHYT         NUMERIC(18,0) NOT NULL DEFAULT 0,
    SoTienBenhNhanTra  NUMERIC(18,0) NOT NULL DEFAULT 0,
    TrangThai          VARCHAR(20)   NOT NULL DEFAULT 'Chưa thanh toán',
    CONSTRAINT PK_HOA_DON PRIMARY KEY (MaHD),
    CONSTRAINT FK_HOA_DON_NHAP_VIEN FOREIGN KEY (MaNhapVien) REFERENCES NHAP_VIEN(MaNhapVien),
    CONSTRAINT UQ_HOA_DON_NhapVien UNIQUE (MaNhapVien),
    CONSTRAINT CK_HOA_DON_TongTien CHECK (TongTien >= 0),
    CONSTRAINT CK_HOA_DON_TyLeBHYT CHECK (TyLeBHYT BETWEEN 0 AND 100),
    CONSTRAINT CK_HOA_DON_SoTienBHYT CHECK (SoTienBHYT >= 0),
    CONSTRAINT CK_HOA_DON_SoTienBNTra CHECK (SoTienBenhNhanTra >= 0),
    CONSTRAINT CK_HOA_DON_TrangThai CHECK (TrangThai IN ('Chưa thanh toán', 'Đã thanh toán'))
);

CREATE TABLE CHI_TIET_HOA_DON (
    MaCTHD   INT GENERATED ALWAYS AS IDENTITY,
    MaHD     INT           NOT NULL,
    LoaiPhi  VARCHAR(20)   NOT NULL,
    SoTien   NUMERIC(18,0) NOT NULL,
    CONSTRAINT PK_CHI_TIET_HOA_DON PRIMARY KEY (MaCTHD),
    CONSTRAINT FK_CTHD_HOA_DON FOREIGN KEY (MaHD) REFERENCES HOA_DON(MaHD),
    CONSTRAINT UQ_CTHD_HD_LoaiPhi UNIQUE (MaHD, LoaiPhi),
    CONSTRAINT CK_CTHD_LoaiPhi CHECK (LoaiPhi IN ('Tiền giường', 'Tiền thuốc', 'Tiền dịch vụ')),
    CONSTRAINT CK_CTHD_SoTien CHECK (SoTien >= 0)
);

/* Kiểm tra nhanh: phải ra 14 bảng */
SELECT COUNT(*) AS sobang
FROM information_schema.tables
WHERE table_schema = 'public' AND table_type = 'BASE TABLE';
