# Haramaya University — Library Management System (Group 2)

A **clean, easy-to-present Java Swing/AWT + MySQL (JDBC)** desktop application designed for **all Haramaya University students**, librarians, and administrators.

---

## Simple Flat Folder Structure (Easy for Presentation!)

All Java files live directly inside `src/` (no confusing nested packages — just **19 clearly commented files**):

```
src/
├── Main.java                  # App entry point (launches Swing UI on EDT)
├── InvalidInputException.java # Custom exception for HU ID, email, author, etc.
├── LibraryEntity.java         # ABSTRACTION base class (from console OOP project)
├── User.java                  # ABSTRACTION + INHERITANCE + ENCAPSULATION base user
├── Admin.java                 # INHERITANCE + POLYMORPHISM (manages librarians & DB settings)
├── Librarian.java             # INHERITANCE + POLYMORPHISM (manages books, loans, fines, reports)
├── Member.java                # INHERITANCE + POLYMORPHISM (student catalog, borrow, reserve)
├── Book.java                  # Book model with LONGBLOB cover image
├── BorrowRecord.java          # Borrow/return record + overdue calculation
├── Reservation.java           # Book reservation queue model
├── Fine.java                  # Late-return fine model
├── SecurityUtil.java          # HU ID/email/name validation, KeyListeners, SHA-256 hashing, image & CSV helpers
├── DatabaseManager.java       # JDBC queries, MySQL `system_settings`, atomic transactions, reports
├── OverdueChecker.java        # MULTITHREADING background daemon thread for overdue fines
├── UIStyle.java               # Shared colors, fonts, rounded panels, buttons, stat cards, cover viewer
├── LoginWindow.java           # Sign In (HU ID or email), Sign Up, Forgot Password (Building + Dorm)
├── MainWindow.java            # RBAC Sidebar + Top Bar with ALWAYS-VISIBLE Log Out button
├── AdminLibrarianPanels.java  # Dashboard, Books, Students, Librarians, Borrow/Return, Reservations, Fines, Reports, Settings
└── MemberPanels.java          # Student Catalog, My Loans/Reservations/Fines, Shared Profile
```

---

## Key Rules & Features

- **University ID Login & Registration**: Exact length **7** with forward slash `/` (format `NNNN/NN`, example: **`1201/17`**). Invalid input throws custom `InvalidInputException`.
- **University Email Only**: Accepts `@haramaya.edu.et` or `@*.haramaya.edu.et` (e.g. `beka@haramaya.edu.et`, `sara@student.haramaya.edu.et`). Rejects personal emails like `beka@gmail.com`.
- **Security Recovery**: Uses **Building Name** and **Dorm Number** (hashed with salted SHA-256).
- **3 Separate RBAC Roles**:
  - **ADMIN**: Everything + **Manage Librarians** + **System Settings** (saved directly in MySQL `system_settings`).
  - **LIBRARIAN**: Books, Student Members, Borrow/Return, Reservations, Fines, Reports.
  - **MEMBER (Student)**: Browse Catalog, Borrow/Reserve, My Loans/Reservations/Fines, My Profile.
- **Always-Visible Log Out Button**: Placed prominently in **both** the top header bar and the bottom of the sidebar.
- **Live Validation (`KeyListener` + `ActionListener`)**: Blocks numbers in author/person names, blocks letters in phone/ID, caps HU ID at 7 chars with `/`.
- **Database-Driven Settings**: `max_borrow_books` (3), `loan_days` (7), `fine_per_day` (10.00 ETB), `currency`, and `library_name` are stored in MySQL `system_settings` and editable by Admin.

---

## Demo Accounts (Seeded in `sql/library_db.sql`)

| Role | University ID | HU Email | Password | Building Name | Dorm # |
|------|---------------|----------|----------|---------------|--------|
| **Admin** | `0001/15` | `admin@haramaya.edu.et` | `admin123` | `Admin Block` | `101` |
| **Librarian** | `0002/15` | `librarian@haramaya.edu.et` | `lib123` | `Library Block` | `201` |
| **Student** | `1201/17` | `beka@haramaya.edu.et` | `student123` | `Block 14` | `205` |
| **Student** | `1202/17` | `sara@student.haramaya.edu.et` | `student123` | `Block 08` | `112` |

---

## How to Run (XAMPP + IntelliJ IDEA)

1. **Start XAMPP MySQL**.
2. **Re-import `sql/library_db.sql`** in phpMyAdmin (`http://localhost/phpmyadmin`) — *(important if you imported the earlier schema!)*
3. Ensure `lib/mysql-connector-j.jar` is present and attached in IntelliJ **File → Project Structure → Libraries**.
4. Open this folder in **IntelliJ IDEA** and run `src/Main.java`.




# Haramaya University — Library Management System (Group 2)

A **clean, easy-to-present Java Swing/AWT + MySQL (JDBC)** desktop application designed for **all Haramaya University students**, librarians, and administrators.

---

## Simple Flat Folder Structure (19 Java Files)

```text
src/
├── Main.java                  # App entry point (launches Swing UI on EDT)
├── InvalidInputException.java # Custom exception for HU ID, email, phone, building, dorm, author, etc.
├── LibraryEntity.java         # ABSTRACTION base class
├── User.java                  # ABSTRACTION + INHERITANCE + ENCAPSULATION + RBAC interface
├── Admin.java                 # Full governance: staff, settings, delete, audit log, approvals
├── Librarian.java             # Daily circulation: books, students, return approvals, queues, fines, reports
├── Member.java                # Student portal: catalog, borrow, request return, FIFO reserve, profile
├── Book.java                  # Book model with LONGBLOB cover image
├── BorrowRecord.java          # 2-step Return Approval model (ACTIVE/OVERDUE/RETURN_PENDING/RETURNED)
├── Reservation.java           # FIFO queue reservation model (PENDING/READY/FULFILLED/EXPIRED/CANCELLED)
├── Fine.java                  # Late-return fine model
├── SecurityUtil.java          # Validation, live Swing listeners, salted SHA-256 hashing, image & CSV helpers
├── DatabaseManager.java       # JDBC queries, atomic FOR UPDATE transactions, audit log, 6 reports
├── OverdueChecker.java        # Background daemon thread (overdue flags, pending-return fines, hold expiry)
├── UIStyle.java               # Shared colors, fonts, rounded panels, buttons, stat cards, cover viewer
├── LoginWindow.java           # Sign In, Sign Up (09XXXXXXXX/Building/Dorm), improved Forgot Password
├── MainWindow.java            # RBAC Sidebar + Top Bar with always-visible Log Out
├── AdminLibrarianPanels.java  # Dashboard, Books, Students, Librarians, Return Approvals, Queues, Fines, Reports, Settings, Audit Log
└── MemberPanels.java          # Catalog + policy guide, vertically stacked Student Guide Cards, Profile + Role Scope
```

---

## Key Rules & Improvements

1. **Improved Forgot Password Recovery**:
  - Verifies Building Name & Dorm Number against `security_answer_hash`.
  - **Rejects reusing the old password** — forces setting a genuinely new password.
  - Runs off the Swing EDT via `SwingWorker`, checks affected DB row count (`affected == 1`), includes **Show password** toggle, and logs `PASSWORD_RESET` in `activity_log`.
2. **Strict Input Validation with Live Swing Listeners (`KeyListener`, `DocumentListener`, `ActionListener`, `FocusListener`)**:
  - **University ID**: Exact length `7` (`NNNN/NN`, e.g., `1201/17`).
  - **University Email**: Only `@haramaya.edu.et` or `@*.haramaya.edu.et`.
  - **Phone Number**: Strictly Ethiopian **`09XXXXXXXX`** format (10 digits starting with `09`). Live listener enforces `0` as digit 1 and `9` as digit 2!
  - **Building Name**: Cannot be numbers only — must contain letters (e.g., `Block 14`, `Admin Block`).
  - **Dorm Number**: Digits only — cannot contain letters/strings (e.g., `205`, `112`).
  - **Names / Authors / Categories**: No digits allowed.
3. **Redesigned Student Portal (`My Loans & Guide`)**:
  - Replaced cramped same-row tabs with **3 vertically stacked interactive Guide Cards** (`My Borrowed Books`, `My Reservations`, `My Fines`).
  - Every button displays a **live guide right underneath it** (max books, max loan days, overdue penalty rate, return-approval requirement, why reservation is needed, FIFO queue behavior, and hold expiration).
4. **Concurrency-Safe Reservation Queue (FIFO)**:
  - Uses `SELECT ... FROM books WHERE book_id = ? FOR UPDATE` inside a transaction.
  - If two students reserve the same book simultaneously, the database serializes them deterministically: **#1** and **#2** (`reservation_date ASC, reservation_id ASC`).
  - Protects `READY` copies so another student cannot borrow a copy held for someone else in the queue.
  - Unclaimed `READY` reservations auto-expire after `reservation_hold_hours` (default `48h`) and promote the next student!
5. **2-Step Return Approval Workflow**:
  - Student clicks **Request Return** → status becomes **`RETURN_PENDING`** (does **NOT** increment copies, does **NOT** free loan slot, does **NOT** stop overdue fines, does **NOT** promote reservation queue).
  - **Librarian or Admin** inspects the physical book and clicks **Approve Return** (marks `RETURNED`, records `approved_by`, releases copy, freezes fine, promotes next reservation) or **Reject Return** with a reason (reverts to `ACTIVE`/`OVERDUE`).
6. **Two Hashed Database Columns (Same Algorithm, Different Purpose)**:
  - Both use salted **SHA-256** (`salt:hexDigest` with a random 11-char salt).
  - `password_hash` → **Authentication** (Sign In & Change Password).
  - `security_answer_hash` → **Account Recovery** (salted hash of `"building|dorm"`, used only for Forgot Password).

---

## Role-Based Access Control (Admin vs Librarian vs Student)

| Capability | Admin | Librarian | Student (`MEMBER`) |
|---|---|---|---|
| Browse Catalog / Borrow / Reserve / Request Return | Yes (via desk) | Yes (via desk) | Yes (self) |
| Add & Edit Books / Upload Covers | Yes | Yes | No |
| Register / Edit / Deactivate Student Accounts | Yes | Yes | No |
| **Approve / Reject Student Return Requests** | Yes (backup) | **Yes (primary)** | No |
| Manage Reservation Queue (Mark Ready / Fulfill / Cancel) | Yes | Yes | Cancel own only |
| Recalculate Fines & Mark Fines PAID | Yes | Yes | View own only |
| Generate, Print & Export All 6 Reports | Yes | Yes | No |
| **Create / Edit / Deactivate / Delete Librarians** | **Yes** | No | No |
| **Edit System Settings (MySQL `system_settings`)** | **Yes** | No | No |
| **Permanently Delete Books / Users / Loans / Reservations** | **Yes** | No | No |
| **View System Audit Log (`activity_log`)** | **Yes** | No | No |

---

## Demo Accounts (Seeded in `sql/library_db.sql`)

| Role | University ID | HU Email | Phone | Password | Building Name | Dorm # |
|---|---|---|---|---|---|---|
| **Admin** | `0001/15` | `admin@haramaya.edu.et` | `0911000001` | `admin123` | `Admin Block` | `101` |
| **Librarian** | `0002/15` | `librarian@haramaya.edu.et` | `0911000002` | `lib123` | `Library Block` | `201` |
| **Student** | `1201/17` | `beka@haramaya.edu.et` | `0912345678` | `student123` | `Block 14` | `205` |
| **Student** | `1202/17` | `sara@student.haramaya.edu.et` | `0923456789` | `student123` | `Block 08` | `112` |

---

## How to Run (XAMPP + IntelliJ IDEA)

1. Start **XAMPP MySQL**.
2. **Re-import `sql/library_db.sql`** in phpMyAdmin (`http://localhost/phpmyadmin`).
3. Ensure `lib/mysql-connector-j.jar` is present and attached in IntelliJ **File → Project Structure → Libraries**.
4. Open this folder in **IntelliJ IDEA** and run `src/Main.java`.
