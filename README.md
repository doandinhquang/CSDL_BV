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
┌───────────────────────────────────────────────┐
│ MÁY NGƯỜI DÙNG (offline) │
│ │
│ ┌─────────────────────────────────────────┐ │
│ │ Ứng dụng Java Swing (desktop) │ │
│ │ • Frontend: JFrame, JTable, form… │ │
│ │ • Backend app: JDBC, SHA-256, │ │
│ │ bắt SQLSTATE, đăng nhập 2 bước │ │
│ └──────────────────┬──────────────────────┘ │
│ │ JDBC (TCP 5432) │
└─────────────────────┼─────────────────────────┘
▼
┌───────────────────────────────────────────────┐
│ POSTGRESQL 14+ (server CSDL) │
│ │
│ • 14 bảng · 16 FK · 4 partial unique index │
│ • 9 trigger · 2 view · 2 fn · 3 SP · 4 fn │
│ • 3 role · 3 login │
│ • 9 index hiệu năng │
└───────────────────────────────────────────────┘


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

```sql
UX_BAC_SI_TruongKhoa             -- 1 trưởng khoa / khoa
UX_TAI_KHOAN_MaBS                -- 1 tài khoản / bác sĩ
UX_NHAP_VIEN_Giuong_DangDung     -- 1 giường / 1 đợt chưa xuất viện
UX_NHAP_VIEN_BenhNhan_DangDieuTri -- 1 bệnh nhân / 1 đợt chưa xuất viện
