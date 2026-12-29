# 🏥 Hệ thống Quản lý Bệnh viện (Nội trú)

> Đồ án môn học **Cơ sở dữ liệu** — Nhóm 3, Đề 1 — Trường Đại học Công nghệ Giao thông Vận tải
> **PostgreSQL 14+** · **Java Swing** · Chạy **offline** trong mạng LAN nội bộ

![PostgreSQL](https://img.shields.io/badge/PostgreSQL-14%2B-336791?logo=postgresql&logoColor=white)
![Java](https://img.shields.io/badge/Java-17%2B-ED8B00?logo=openjdk&logoColor=white)
![Java Swing](https://img.shields.io/badge/UI-Java%20Swing-007396)
![Status](https://img.shields.io/badge/Trạng%20thái-Hoàn%20thiện-brightgreen)

---

## 📖 Giới thiệu

Hệ thống quản lý khám và điều trị **nội trú** cho bệnh viện quy mô vừa và nhỏ,
chạy **offline** trên máy cục bộ hoặc trong mạng LAN nội bộ, không phụ thuộc Internet.

Điểm cốt lõi của đồ án là **đưa toàn bộ quy tắc nghiệp vụ xuống tầng CSDL**
(Database-Centric Design) thay vì để ứng dụng Java gánh:

- ✅ Ràng buộc toàn vẹn bằng khóa, `CHECK`, `UNIQUE`, partial unique index
- ✅ Tự động hóa bằng **9 trigger**, **3 procedure**, **4 function**, **2 view**
- ✅ Tính **ACID** cho giao dịch phức tạp (duyệt xuất viện, lập hóa đơn)
- ✅ Phân quyền theo **3 role** với nguyên tắc quyền tối thiểu
- ✅ **9 chỉ mục** hiệu năng, chứng minh bằng `EXPLAIN (ANALYZE, BUFFERS)`

Nhờ đó, dù ai đó sửa dữ liệu trực tiếp bằng pgAdmin hay psql thì dữ liệu vẫn đúng.

---

## ✨ Tính năng

### Theo 2 tác nhân (Admin & Bác sĩ)

| Tác nhân | Chức năng |
|---|---|
| **Admin** | Đăng nhập; quản lý bệnh nhân; nhập viện, xếp giường; chốt xuất viện; xem hóa đơn, xác nhận thanh toán; quản lý thuốc, nhập kho; quản lý giường; xem danh mục; báo cáo toàn viện |
| **Bác sĩ Điều trị** | Đăng nhập; xem bệnh nhân của khoa mình; lập phiếu khám, chẩn đoán; chỉ định dịch vụ cận lâm sàng; kê đơn thuốc; xem báo cáo khoa mình |
| **Bác sĩ Trưởng khoa** | Toàn bộ quyền của Bác sĩ Điều trị **+** duyệt xuất viện cho bệnh nhân đúng khoa mình |

### Quy trình 5 bước xuyên suốt
Tiếp đón → Admin nhập hồ sơ, trigger tự tính BHYT

Nhập viện → Admin xếp khoa + giường, giường → 'Đang sử dụng'

Khám & điều trị → Bác sĩ lập phiếu, chỉ định dịch vụ, kê đơn; kho tự trừ

Duyệt xuất viện → Trưởng khoa duyệt → 'Chờ xuất viện'

Chốt xuất viện → Admin chốt → trả giường, lập hóa đơn tự động

---

## 🛠 Công nghệ

| Thành phần | Công nghệ |
|---|---|
| **HQTCSDL** | PostgreSQL 14 trở lên (UTF-8) |
| **Ngôn ngữ lập trình CSDL** | PL/pgSQL (trigger, procedure, function) |
| **Công cụ quản trị** | pgAdmin 4, psql |
| **Ứng dụng desktop** | Java (JDK 17+) + Java Swing |
| **Kết nối CSDL** | JDBC + driver `org.postgresql` |
| **IDE** | Apache NetBeans 21 (hoặc IntelliJ) |
| **Quản lý mã nguồn** | Git, GitHub |

---

## 🏗 Kiến trúc
MÁY NGƯỜI DÙNG (offline)
Ứng dụng Java Swing (desktop)
Frontend: JFrame, JTable, form… 
Backend app: JDBC, SHA-256,
bắt SQLSTATE, đăng nhập 2 bước
 JDBC (TCP 5432)

▼
┌───────────────────────────────────────────────┐
POSTGRESQL 14+ (server CSDL) │
• 14 bảng · 16 FK · 4 partial unique index │
• 9 trigger · 2 view · 2 fn · 3 SP · 4 fn │
• 3 role · 3 login │
• 9 index hiệu năng │

---

## 🗄 Thiết kế cơ sở dữ liệu
### 14 bảng chia 4 nhóm chức năng

| Nhóm | Bảng |
|---|---|
| **1. Nhân sự & CSVC** | `KHOA`, `BAC_SI`, `TAI_KHOAN`, `PHONG`, `GIUONG` |
| **2. Bệnh nhân & điều trị** | `BENH_NHAN`, `NHAP_VIEN` _(trung tâm)_, `PHIEU_KHAM` |
| **3. Dược & dịch vụ** | `THUOC`, `DICH_VU`, `DON_THUOC`, `CHI_TIET_DICH_VU` |
| **4. Tài chính** | `HOA_DON`, `CHI_TIET_HOA_DON` |

**Số liệu:** 14 bảng · 16 khóa ngoại (không CASCADE) · 4 partial unique index · chuẩn hóa **3NF**.

### 3 quyết định thiết kế quan trọng

1. **Tách `NHAP_VIEN` khỏi `BENH_NHAN`** — một bệnh nhân nhập viện nhiều lần,
   mỗi đợt có giường, thời gian và hóa đơn riêng.
2. **Lưu đơn giá tại thời điểm giao dịch** (`DON_THUOC.DonGia`, `CHI_TIET_DICH_VU.DonGia`) —
   đổi giá sau này không làm sai hóa đơn cũ.
3. **Trưởng khoa là thuộc tính `ChucVu` của `BAC_SI`** — mỗi khoa tối đa một trưởng
   khoa nhờ partial unique index `UX_BAC_SI_TruongKhoa`.

### 4 partial unique index (điểm sáng thiết kế)

UX_BAC_SI_TruongKhoa             -- 1 trưởng khoa / khoa
UX_TAI_KHOAN_MaBS                -- 1 tài khoản / bác sĩ
UX_NHAP_VIEN_Giuong_DangDung     -- 1 giường / 1 đợt chưa xuất viện
UX_NHAP_VIEN_BenhNhan_DangDieuTri -- 1 bệnh nhân / 1 đợt chưa xuất viện


---

## 🗄 Thiết kế cơ sở dữ liệu

### 14 bảng chia 4 nhóm chức năng

| Nhóm | Bảng |
|---|---|
| **1. Nhân sự & CSVC** | `KHOA`, `BAC_SI`, `TAI_KHOAN`, `PHONG`, `GIUONG` |
| **2. Bệnh nhân & điều trị** | `BENH_NHAN`, `NHAP_VIEN` _(trung tâm)_, `PHIEU_KHAM` |
| **3. Dược & dịch vụ** | `THUOC`, `DICH_VU`, `DON_THUOC`, `CHI_TIET_DICH_VU` |
| **4. Tài chính** | `HOA_DON`, `CHI_TIET_HOA_DON` |

**Số liệu:** 14 bảng · 16 khóa ngoại (không CASCADE) · 4 partial unique index · chuẩn hóa **3NF**.

### 3 quyết định thiết kế quan trọng

1. **Tách `NHAP_VIEN` khỏi `BENH_NHAN`** — một bệnh nhân nhập viện nhiều lần,
   mỗi đợt có giường, thời gian và hóa đơn riêng.
2. **Lưu đơn giá tại thời điểm giao dịch** (`DON_THUOC.DonGia`, `CHI_TIET_DICH_VU.DonGia`) —
   đổi giá sau này không làm sai hóa đơn cũ.
3. **Trưởng khoa là thuộc tính `ChucVu` của `BAC_SI`** — mỗi khoa tối đa một trưởng
   khoa nhờ partial unique index `UX_BAC_SI_TruongKhoa`.

### 4 partial unique index (điểm sáng thiết kế)

UX_BAC_SI_TruongKhoa             -- 1 trưởng khoa / khoa
UX_TAI_KHOAN_MaBS                -- 1 tài khoản / bác sĩ
UX_NHAP_VIEN_Giuong_DangDung     -- 1 giường / 1 đợt chưa xuất viện
UX_NHAP_VIEN_BenhNhan_DangDieuTri -- 1 bệnh nhân / 1 đợt chưa xuất viện



🚀 Cài đặt & chạy
Yêu cầu
PostgreSQL 14 trở lên (cài sẵn pgAdmin 4 hoặc psql)

JDK 17+

Apache NetBeans 21 / IntelliJ IDEA (tùy chọn)

Driver JDBC PostgreSQL (org.postgresql:postgresql)

Bước 1 — Tạo database

Mở pgAdmin → chuột phải Databases → Create → Database:

Name: quanlybenhvien

Encoding: UTF8

Hoặc bằng psql:

sql
CREATE DATABASE quanlybenhvien ENCODING 'UTF8' TEMPLATE template0;
Bước 2 — Chạy 4 script SQL theo đúng thứ tự
Mở Query Tool trên database quanlybenhvien, chạy lần lượt:

Thứ tự	File	Nội dung
1	sql/PG_01_TaoBang.sql	Tạo 14 bảng + ràng buộc
2	sql/PG_02_LapTrinh.sql	Trigger, view, procedure, function, phân quyền
3	sql/PG_03_DuLieuMau_Test.sql	Phần A: dữ liệu mẫu; T1–T7: kịch bản kiểm thử
4	sql/PG_04_TangDuLieu_Index.sql	Nạp 50k/100k/50k bản ghi + đo EXPLAIN
⚠️ PG_02 phải chạy bằng user postgres (superuser) vì cần tạo role.
⚠️ PG_03 Phần A chỉ chạy một lần để tránh trùng dữ liệu.
⚠️ PG_04 có thể bỏ qua nếu chỉ muốn chạy ứng dụng — không bắt buộc.

Bước 3 — Mở project Java
bash
# Clone repo
git clone https://github.com/<username>/quanlybenhvien.git
cd quanlybenhvien

# Mở bằng NetBeans: File → Open Project → chọn thư mục
# Hoặc chạy trực tiếp nếu đã có JAR
java -cp "dist/DemoBenhVien.jar:lib/postgresql-*.jar" com.mycompany.demobenhvien.DemoBenhVien
Bước 4 — Đăng nhập
Tài khoản mẫu (mật khẩu 123456 cho cả 3):

Tên đăng nhập	Vai trò	Ghi chú
admin	Admin	Quản trị toàn viện
bs_quan	Bác sĩ (Trưởng khoa)	Trưởng khoa Nội
bs_ha	Bác sĩ Điều trị	Bác sĩ khoa Nội
Nếu database không còn ở localhost:5432, mở Cài đặt kết nối trên màn hình đăng nhập để đổi host/port/database.

🧪 Kiểm thử
7 kịch bản kiểm thử chính (PG_03)
Kịch bản	Mô tả	Kỳ vọng
T1	Trigger BHYT	An=100, Bình=80, Cường=0
T2	Nhập viện + chặn giường trùng/sai khoa	BV001, BV002
T3	Kê đơn + chỉ định DV + vượt kho	BV003; tồn Paracetamol 490, Amoxicillin 180
T4	Duyệt xuất viện (chặn sai người)	BV011, BV032
T5	sp_XuatVien — hóa đơn đầy đủ	Tổng 1.340.000; BHYT 1.072.000; BN 268.000
T6	View, function, báo cáo, đăng nhập	Kết quả khớp
T7	Phân quyền login_bacsi	42501 khi đọc HOA_DON / xóa / gọi sp_XuatVien
Đo hiệu năng (PG_04)
Nạp 50.000 bệnh nhân, 100.000 phiếu khám, 50.000 dòng đơn thuốc

Chạy 3 truy vấn Q1/Q2/Q3 bằng EXPLAIN (ANALYZE, BUFFERS) trước và sau khi tạo 9 index

So sánh Seq Scan → Index Scan, Buffers, Execution Time

📁 Cấu trúc thư mục
text
quanlybenhvien/
├── README.md
├── sql/
│   ├── PG_01_TaoBang.sql
│   ├── PG_02_LapTrinh.sql
│   ├── PG_03_DuLieuMau_Test.sql
│   └── PG_04_TangDuLieu_Index.sql
├── src/
│   └── main/
│       └── java/
│           └── com/mycompany/demobenhvien/
│               └── DemoBenhVien.java
├── docs/
│   ├── Bao_cao_do_an.docx
│   ├── Tai_lieu_on_tap_thuyet_trinh.docx
│   └── slides/
└── lib/
    └── postgresql-42.x.x.jar
🔑 Mã lỗi SQLSTATE của hệ thống
Mã	Ý nghĩa
BV001	Giường không thuộc khoa điều trị
BV002	Giường đang có người sử dụng
BV003	Kho thuốc không đủ số lượng
BV010–BV012	Lỗi duyệt xuất viện
BV030–BV033	Lỗi chốt xuất viện / lập hóa đơn
BV040–BV043	Lỗi kê đơn thuốc
BV050–BV053	Lỗi chỉ định dịch vụ
BV060–BV066	Ràng buộc nghiệp vụ nâng cao (trạng thái, liên bảng, thời gian)
Ứng dụng Java bắt các mã này và hiển thị thông báo tiếng Việt thân thiện.
