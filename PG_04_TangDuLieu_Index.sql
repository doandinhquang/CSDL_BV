/* =====================================================================
   ĐỒ ÁN CSDL - QUẢN LÝ BỆNH VIỆN - PHIÊN BẢN POSTGRESQL
   Script 4/4: NẠP DỮ LIỆU LỚN + SO SÁNH INDEX BẰNG EXPLAIN ANALYZE
   Chạy SAU khi đã có dữ liệu mẫu (PG_03_DuLieuMau_Test.sql).
   Chạy lần lượt từng PHẦN. Ở các PHẦN 2 và 4:
     - Mỗi câu EXPLAIN (ANALYZE, BUFFERS) trả về kế hoạch thực thi dạng
       chữ; xem dòng "Seq Scan" hay "Index Scan", "Execution Time" và
       "Buffers: shared hit/read" để so sánh trước và sau.
     - pgAdmin: bôi đen một câu SELECT (không có chữ EXPLAIN) rồi nhấn F7
       (Explain) hoặc Shift+F7 (Explain Analyze) để xem sơ đồ đồ họa
       và chụp màn hình cho báo cáo.
   ===================================================================== */

/* =====================================================================
   PHẦN 1: NẠP DỮ LIỆU LỚN (50.000 bệnh nhân, 100.000 phiếu khám,
   50.000 dòng đơn thuốc). Chỉ dùng để đo hiệu năng.
   ===================================================================== */

-- 1.1 Bệnh nhân (trigger BHYT tự tính TyLeBHYT cho từng dòng)
INSERT INTO BENH_NHAN (HoTen, NgaySinh, GioiTinh, DiaChi, SoDienThoai, MaTheBHYT)
SELECT 'Bệnh nhân ' || n,
       CURRENT_DATE - (3650 + n % 25000),
       CASE WHEN n % 2 = 0 THEN 'Nam' ELSE 'Nữ' END,
       'Hà Nội',
       '09' || lpad(n::text, 8, '0'),
       CASE n % 3
            WHEN 0 THEN '1' || lpad(n::text, 14, '0')
            WHEN 1 THEN '2' || lpad(n::text, 14, '0')
            ELSE NULL
       END
  FROM generate_series(1, 50000) AS n;

-- 1.2 Phiếu khám (đánh dấu ChanDoan để dễ dọn dẹp)
WITH bn AS (
    SELECT MaBN, row_number() OVER (ORDER BY MaBN) AS rn
      FROM BENH_NHAN WHERE HoTen LIKE 'Bệnh nhân %'
), bs AS (
    SELECT MaBS, row_number() OVER (ORDER BY MaBS) AS rn FROM BAC_SI
), c AS (
    SELECT (SELECT COUNT(*) FROM bn) AS cbn, (SELECT COUNT(*) FROM bs) AS cbs
)
INSERT INTO PHIEU_KHAM (MaBN, MaBS, MaNhapVien, NgayKham, ChanDoan)
SELECT bn.MaBN, bs.MaBS, NULL,
       now() - make_interval(mins => n.n),
       'Dữ liệu mẫu hiệu năng'
  FROM generate_series(1, 100000) AS n(n)
 CROSS JOIN c
  JOIN bn ON bn.rn = 1 + (n.n::bigint * 7) % c.cbn
  JOIN bs ON bs.rn = 1 + n.n % c.cbs;

-- 1.3 Đơn thuốc: tắt trigger kho khi nạp hàng loạt (chỉ để đo hiệu năng,
--     tồn kho không bị trừ), nạp xong bật lại ngay.
ALTER TABLE DON_THUOC DISABLE TRIGGER trg_DonThuoc_KhoThuoc;

WITH p AS (
    SELECT MaPK, row_number() OVER (ORDER BY MaPK) AS rn
      FROM PHIEU_KHAM
     WHERE ChanDoan = 'Dữ liệu mẫu hiệu năng'
     ORDER BY MaPK
     LIMIT 50000
), th AS (
    SELECT MaThuoc, DonGia, row_number() OVER (ORDER BY MaThuoc) AS rn FROM THUOC
), c AS (
    SELECT COUNT(*) AS ct FROM th
)
INSERT INTO DON_THUOC (MaPK, MaThuoc, SoLuong, DonGia)
SELECT p.MaPK, th.MaThuoc, (1 + p.rn % 5)::int, th.DonGia
  FROM p
 CROSS JOIN c
  JOIN th ON th.rn = 1 + p.rn % c.ct;

ALTER TABLE DON_THUOC ENABLE TRIGGER trg_DonThuoc_KhoThuoc;

SELECT (SELECT COUNT(*) FROM BENH_NHAN)  AS sobenhnhan,
       (SELECT COUNT(*) FROM PHIEU_KHAM) AS sophieukham,
       (SELECT COUNT(*) FROM DON_THUOC)  AS sodonthuoc;

/* =====================================================================
   PHẦN 2: ĐO TRƯỚC KHI TẠO INDEX
   (xóa các index bổ sung để chắc chắn đang ở trạng thái "chưa tối ưu",
   rồi ANALYZE để PostgreSQL cập nhật thống kê)
   ===================================================================== */
DROP INDEX IF EXISTS IX_BENH_NHAN_HoTen;
DROP INDEX IF EXISTS IX_PHIEU_KHAM_MaBN;
DROP INDEX IF EXISTS IX_PHIEU_KHAM_MaBS_NgayKham;
DROP INDEX IF EXISTS IX_PHIEU_KHAM_MaNhapVien;
DROP INDEX IF EXISTS IX_NHAP_VIEN_MaBN;
DROP INDEX IF EXISTS IX_NHAP_VIEN_MaKhoa_TrangThai;
DROP INDEX IF EXISTS IX_BAC_SI_MaKhoa;
DROP INDEX IF EXISTS IX_DON_THUOC_MaThuoc;
DROP INDEX IF EXISTS IX_CTDV_MaDV;

ANALYZE;

-- Q1: tìm bệnh nhân theo họ tên
EXPLAIN (ANALYZE, BUFFERS)
SELECT MaBN, HoTen, NgaySinh, MaTheBHYT
  FROM BENH_NHAN
 WHERE HoTen = 'Bệnh nhân 25000';

-- Q2: lịch sử khám của một bệnh nhân
EXPLAIN (ANALYZE, BUFFERS)
SELECT pk.MaPK, pk.NgayKham, pk.ChanDoan, bs.HoTen AS BacSi
  FROM PHIEU_KHAM pk
  JOIN BAC_SI bs ON bs.MaBS = pk.MaBS
 WHERE pk.MaBN = (SELECT MaBN FROM BENH_NHAN WHERE HoTen = 'Bệnh nhân 25000' LIMIT 1);

-- Q3: JOIN nhiều bảng - số phiếu khám và tiền thuốc của từng bác sĩ khoa Nội, 7 ngày gần nhất
EXPLAIN (ANALYZE, BUFFERS)
SELECT bs.HoTen,
       COUNT(DISTINCT pk.MaPK)       AS SoPhieu,
       SUM(dt.SoLuong * dt.DonGia)   AS TienThuoc
  FROM BAC_SI bs
  JOIN PHIEU_KHAM pk ON pk.MaBS = bs.MaBS
  JOIN DON_THUOC  dt ON dt.MaPK = pk.MaPK
 WHERE bs.MaKhoa = (SELECT MaKhoa FROM KHOA WHERE TenKhoa = 'Nội')
   AND pk.NgayKham >= now() - interval '7 days'
 GROUP BY bs.HoTen;

/* =====================================================================
   PHẦN 3: TẠO INDEX
   Lưu ý: DON_THUOC(MaPK), CHI_TIET_DICH_VU(MaPK), HOA_DON(MaNhapVien),
   PHONG(MaKhoa), GIUONG(MaPhong) đã có index sẵn từ các ràng buộc UNIQUE
   (cột đứng đầu khóa), nên không tạo thêm để tránh index thừa.
   ===================================================================== */
CREATE INDEX IX_BENH_NHAN_HoTen            ON BENH_NHAN (HoTen);
CREATE INDEX IX_PHIEU_KHAM_MaBN            ON PHIEU_KHAM (MaBN);
CREATE INDEX IX_PHIEU_KHAM_MaBS_NgayKham   ON PHIEU_KHAM (MaBS, NgayKham);
CREATE INDEX IX_PHIEU_KHAM_MaNhapVien      ON PHIEU_KHAM (MaNhapVien);
CREATE INDEX IX_NHAP_VIEN_MaBN             ON NHAP_VIEN (MaBN);
CREATE INDEX IX_NHAP_VIEN_MaKhoa_TrangThai ON NHAP_VIEN (MaKhoa, TrangThai);
CREATE INDEX IX_BAC_SI_MaKhoa              ON BAC_SI (MaKhoa);
CREATE INDEX IX_DON_THUOC_MaThuoc          ON DON_THUOC (MaThuoc);
CREATE INDEX IX_CTDV_MaDV                  ON CHI_TIET_DICH_VU (MaDV);

ANALYZE;

/* =====================================================================
   PHẦN 4: ĐO SAU KHI TẠO INDEX (chạy lại đúng 3 truy vấn Q1, Q2, Q3)
   Kỳ vọng: Seq Scan chuyển thành Index Scan / Bitmap Index Scan,
   "Buffers" và "Execution Time" giảm rõ rệt.
   ===================================================================== */

-- Q1
EXPLAIN (ANALYZE, BUFFERS)
SELECT MaBN, HoTen, NgaySinh, MaTheBHYT
  FROM BENH_NHAN
 WHERE HoTen = 'Bệnh nhân 25000';

-- Q2
EXPLAIN (ANALYZE, BUFFERS)
SELECT pk.MaPK, pk.NgayKham, pk.ChanDoan, bs.HoTen AS BacSi
  FROM PHIEU_KHAM pk
  JOIN BAC_SI bs ON bs.MaBS = pk.MaBS
 WHERE pk.MaBN = (SELECT MaBN FROM BENH_NHAN WHERE HoTen = 'Bệnh nhân 25000' LIMIT 1);

-- Q3
EXPLAIN (ANALYZE, BUFFERS)
SELECT bs.HoTen,
       COUNT(DISTINCT pk.MaPK)       AS SoPhieu,
       SUM(dt.SoLuong * dt.DonGia)   AS TienThuoc
  FROM BAC_SI bs
  JOIN PHIEU_KHAM pk ON pk.MaBS = bs.MaBS
  JOIN DON_THUOC  dt ON dt.MaPK = pk.MaPK
 WHERE bs.MaKhoa = (SELECT MaKhoa FROM KHOA WHERE TenKhoa = 'Nội')
   AND pk.NgayKham >= now() - interval '7 days'
 GROUP BY bs.HoTen;

/* =====================================================================
   PHẦN 5 (TÙY CHỌN): DỌN DỮ LIỆU HIỆU NĂNG - bỏ comment để chạy
   Phải tắt trigger kho khi xóa, nếu không tồn kho thuốc sẽ bị cộng lại.
   ===================================================================== */
/*
ALTER TABLE DON_THUOC DISABLE TRIGGER trg_DonThuoc_KhoThuoc;
DELETE FROM DON_THUOC dt USING PHIEU_KHAM pk
 WHERE pk.MaPK = dt.MaPK AND pk.ChanDoan = 'Dữ liệu mẫu hiệu năng';
ALTER TABLE DON_THUOC ENABLE TRIGGER trg_DonThuoc_KhoThuoc;

DELETE FROM PHIEU_KHAM WHERE ChanDoan = 'Dữ liệu mẫu hiệu năng';
DELETE FROM BENH_NHAN  WHERE HoTen LIKE 'Bệnh nhân %';
*/
