<div align="center">

<img src="resources/Werewolf%20Hollow%20Night%20Logo.png" alt="Werewolf: Hollow Night Logo" width="520" />

# Werewolf: Hollow Night

*Saat kabut malam menyelimuti desa, tidak semua yang tersenyum di siang hari adalah teman.*

**Permainan deduksi sosial berbasis desktop: pertarungan kecerdasan, manipulasi, dan kepercayaan untuk 6 hingga 12 pemain.**

![Java](https://img.shields.io/badge/Java-JDK%2011%2B-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Swing](https://img.shields.io/badge/GUI-Java%20Swing-2C3E50?style=for-the-badge)
![MySQL](https://img.shields.io/badge/Database-MySQL%20%2B%20JDBC-4479A1?style=for-the-badge&logo=mysql&logoColor=white)
![Players](https://img.shields.io/badge/Pemain-6--12%20Orang-8E1616?style=for-the-badge)
![Status](https://img.shields.io/badge/Status-In%20Development-1F6F5F?style=for-the-badge)

[![Download Windows 64-bit](https://img.shields.io/badge/Download-Windows%2064--bit%20(Werewolf.exe)-9C2A2C?style=for-the-badge)](https://github.com/MfsFito/Werewolf-Java/releases/latest)

[Tentang Game](#tentang-game) | [Tampilan Aplikasi](#tampilan-aplikasi) | [Siklus Permainan](#siklus-permainan) | [Mode & Fitur](#mode-permainan) | [Daftar Peran](#daftar-peran) | [Arsitektur & Teknis](#arsitektur-teknis) | [Cara Menjalankan](#cara-menjalankan)

</div>

---

<a id="tentang-game"></a>

## Tentang Permainan

**Werewolf: Hollow Night** adalah game desktop deduksi sosial yang membawa ketegangan malam berburu langsung ke layar komputer Anda.

Di sebuah desa terpencil, kawanan **Serigala** bersembunyi di antara **Warga Desa** biasa. Tidak ada seorang pun yang tahu identitas pemain lain: setiap pemain hanya dapat melihat peran rahasianya sendiri. Ketika malam tiba, desa tenggelam dalam **tema gelap** dan para pemegang peran khusus bergerak diam-diam. Saat fajar menyingsing, layar berubah menjadi **tema terang**: korban diumumkan, kecurigaan bermunculan di ruang diskusi, dan seluruh warga yang masih hidup harus memilih siapa yang akan dieksekusi sebelum terlambat.

### Apa yang Membuatnya Seru?

- **Kerahasiaan Peran Mutlak**: Kartu pemain lain tidak pernah membocorkan peran mereka hingga permainan berakhir atau mereka dieksekusi.
- **Atmosfer Malam & Siang Dinamis**: Transisi visual otomatis antara **tema gelap (Fase Malam)** dan **tema terang (Fase Siang)** lengkap dengan timer hitung mundur yang memicu adrenalin.
- **Multiplayer LAN / Hotspot (Host-Authoritative)**: Bermain bersama teman dalam satu jaringan lokal (Wi-Fi/hotspot) di mana Host menjalankan server otoritatif dan mengatur jalannya permainan.
- **Rekam Jejak & Persaingan**: Setiap kemenangan tercatat di database untuk membangun **Statistik Peran**, **Riwayat Pertandingan**, dan posisi di **Leaderboard**.

---

<a id="tampilan-aplikasi"></a>

## Tampilan Aplikasi

Berikut cuplikan tampilan antarmuka Java Swing pada simulasi **12 pemain**:

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/screenshots/pages/03-mode-lan.png" alt="Pilihan Mode Play Online dan LAN" width="100%" /><br />
      <sub><strong>Pilihan Mode (Play Online & LAN / Hotspot)</strong></sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/screenshots/pages/08-main-menu.png" alt="Main Menu" width="100%" /><br />
      <sub><strong>Main Menu (Buat & Gabung Room)</strong></sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/screenshots/pages/09-lobby-host-12p.png" alt="Lobby Host 12 Pemain" width="100%" /><br />
      <sub><strong>Balai Desa / Lobby (12 Pemain - Perspektif Host)</strong></sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/screenshots/pages/14-ingame-night-werewolf-12p.png" alt="Fase Malam 12 Pemain" width="100%" /><br />
      <sub><strong>Fase Malam (Tema Gelap & Kanal Rahasia)</strong></sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/screenshots/pages/18-ingame-day-discussion-12p.png" alt="Diskusi Siang 12 Pemain" width="100%" /><br />
      <sub><strong>Sidang Desa / Diskusi Siang</strong></sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/screenshots/pages/19-ingame-day-voting-12p.png" alt="Voting Siang 12 Pemain" width="100%" /><br />
      <sub><strong>Voting Siang (Status Suara Sementara & Terkunci)</strong></sub>
    </td>
  </tr>
</table>

<details>
<summary><strong>Lihat Tampilan Lainnya & Kondisi Dialog</strong></summary>

<br />

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/screenshots/pages/04-login-default.png" alt="Halaman Login" width="100%" /><br />
      <sub><strong>Halaman Login</strong></sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/screenshots/pages/06-register-default.png" alt="Halaman Register" width="100%" /><br />
      <sub><strong>Halaman Daftar Warga Baru</strong></sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/screenshots/pages/12-match-reveal-hero.png" alt="Pengungkapan Peran" width="100%" /><br />
      <sub><strong>Layar Pengungkapan Peran (Match Reveal)</strong></sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/screenshots/pages/20-ingame-ghost-12p.png" alt="Kondisi Pemain Gugur dan Tab Arwah" width="100%" /><br />
      <sub><strong>Kondisi Pemain Gugur (Tab Arwah Aktif)</strong></sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/screenshots/dialogs/07-dialog-profile-self-editable.png" alt="Dialog Profil Pemain" width="85%" /><br />
      <sub><strong>Dialog Profil Pemain & Pilih 12 Avatar</strong></sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/screenshots/dialogs/15-dialog-result-hero-win-12p.png" alt="Dialog Hasil Pertandingan" width="85%" /><br />
      <sub><strong>Dialog Hasil Pertandingan & Pengungkapan 12 Pemain</strong></sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/screenshots/dialogs/13-dialog-dawn-with-victims.png" alt="Dialog Fajar Menyingsing" width="85%" /><br />
      <sub><strong>Dialog Laporan Fajar (Dengan Korban)</strong></sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/screenshots/dialogs/11-dialog-seer-inspection-werewolf.png" alt="Dialog Hasil Penglihatan" width="75%" /><br />
      <sub><strong>Dialog Hasil Penglihatan Malam</strong></sub>
    </td>
  </tr>
</table>

Seluruh koleksi lengkap screenshot (21 halaman & 19 kondisi dialog) tersimpan di direktori [`docs/screenshots/`](docs/screenshots/).

</details>

---

<a id="siklus-permainan"></a>

## Siklus Permainan

Permainan berlangsung dalam putaran **Malam -> Siang** secara bergantian hingga salah satu kubu memenuhi syarat kemenangan:

```mermaid
flowchart LR
    Prep["1. Persiapan (Bagi Peran Acak)"] --> Night["2. Fase Malam (Tema Gelap - Aksi Peran)"]
    Night --> Dawn["3. Fajar (Pengumuman Korban)"]
    Dawn --> Day["4. Fase Siang (Diskusi Chat & Voting)"]
    Day --> Check{"Ada Kubu Menang?"}
    Check -- "Belum" --> Night
    Check -- "Ya" --> End["5. Akhir Game (Ungkap Semua Peran)"]
```

1. **Persiapan**: Host memulai permainan (6-12 pemain). Sistem membagi peran secara acak dan rahasia.
2. **Fase Malam (Tema Gelap)**: Pemain dengan peran khusus menjalankan aksinya secara rahasia sebelum timer habis.
3. **Pengumuman Fajar**: Hasil kejadian malam diumumkan di awal pagi.
4. **Fase Siang - Diskusi & Voting (Tema Terang)**: Pemain yang masih hidup berdiskusi lewat chat, lalu memberikan suara untuk mengeksekusi tersangka. Suara terbanyak dieksekusi dan perannya diungkap; jika seri, tidak ada yang dieksekusi.
5. **Kondisi Kemenangan**:
   - **Desa Menang** apabila seluruh **Serigala** berhasil disingkirkan.
   - **Serigala Menang** apabila jumlah **Serigala hidup** sama dengan atau melebihi jumlah **Warga hidup**.

---

<a id="mode-permainan"></a>

## Mode Permainan & Fitur Utama

### Mode Permainan

| Mode                              | Deskripsi                                                                                                                                                              | Status |
| :-------------------------------- | :--------------------------------------------------------------------------------------------------------------------------------------------------------------------- | :----- |
| **Play Online (Dedicated Server)** | Seluruh pemain terhubung ke server terpusat tanpa GUI (`ServerMain`, misalnya di VPS/SSH Instabox) melalui IP/domain & port TCP (atau SSH tunnel).                     | Aktif  |
| **LAN (Hotspot / Wi-Fi)**          | Bermain bersama 6-12 teman dalam satu Wi-Fi/hotspot. Salah satu pemain menyalakan **Server Host** lokal dari layar Login, lalu teman lain bergabung memakai IP LAN Host. | Aktif  |

### Fitur Pendukung

- **Akun & Profil Pemain**: Registrasi dan login dengan hash password `PBKDF2WithHmacSHA256` (210.000 iterasi + salt 16 byte) dilengkapi rate limiting autentikasi, tersimpan di MySQL melalui pola DAO (Interface + Impl) dengan connection pooling.
- **Multi-Room, Pengaturan Room & Bot Latihan**: Dedicated Server mendukung banyak room aktif secara paralel. Host dapat mengatur durasi fase malam/diskusi/voting, batas maksimal pemain, percepatan fase otomatis (early phase advance), serta menambah/mengurangi Bot AI untuk mode latihan.
- **Ketahanan Koneksi (Heartbeat, Reconnect & Host Migration)**: Koneksi client-server memakai heartbeat `PING`/`PONG`, mendukung opsi enkripsi TLS (`SSLSocket`) melalui `config.properties`, menyediakan grace period reconnect jika pemain terputus saat match, serta memindahkan status Host otomatis saat Host meninggalkan lobby.
- **Chat Multi-Kanal**: Kanal `PUBLIC` (diskusi siang), `WEREWOLF` (malam), `GHOST` (pemain gugur saat match aktif), dan `SYSTEM_LOG` (kronik desa read-only).
- **Persistensi Match, Papan Peringkat & Riwayat**: Hasil pertandingan, partisipan, statistik pemain, papan peringkat (`LeaderboardDialog`), serta riwayat pertandingan per pemain di `PlayerProfileDialog` terhubung ke MySQL lewat transaksi JDBC (`commit` & `rollback`).

---

<a id="daftar-peran"></a>

## Daftar Peran Rahasia

> **Status: Belum Ditentukan (TBD)**
> Daftar peran, kemampuan khusus, serta komposisi per jumlah pemain belum ditentukan dan sedang menunggu keputusan final tim. Bagian ini akan diperbarui setelah daftar peran disepakati.

Secara garis besar, seluruh peran yang akan ditetapkan nantinya terbagi ke dalam dua kubu utama:

- **Kubu Desa**: Berusaha mengungkap dan menyingkirkan seluruh anggota kubu Serigala melalui deduksi, diskusi, dan voting.
- **Kubu Serigala**: Berusaha menyamar di antara warga dan mengeliminasi kubu Desa hingga jumlah mereka setara atau melebihi warga yang masih hidup.

---

<a id="arsitektur-teknis"></a>

## Di Balik Layar (Teknis & Proyek OOP)

Proyek ini dikembangkan untuk mata kuliah **Pemrograman Berorientasi Objek (OOP)** menggunakan **Java (JDK 11+)** dengan dukungan build **Maven (`pom.xml`) + JUnit 5 + GitHub Actions CI** maupun kompilasi langsung `javac`, menggabungkan prinsip **Clean Architecture (Uncle Bob)** dengan pola **MVC (`model`, `view`, `controller`)** yang sederhana dan dangkal.

```mermaid
flowchart LR
    View["view (Swing GUI / EDT)"] --> Controller["controller (MVC Controller)"]
    Controller --> Service["service (Use Cases & GameEngine)"]
    Service --> Model["model (Pure OOP Entities)"]
    Service --> DAO["dao (JDBC & DAO Pattern)"]
    Service --> Network["network (LAN Socket)"]
    DAO --> Model
    Network --> Model
    Controller -. "SwingUtilities.invokeLater" .-> View
```

### Struktur Folder

```text
Werewolf-Java/
├── .github/workflows/ci.yml     # GitHub Actions CI (Maven test & javac check)
├── .gitignore
├── pom.xml                      # Konfigurasi build Maven & JUnit 5
├── README.md
├── RUN.md
├── UML.drawio                   # Diagram UML proyek
├── docs/                        # Dokumentasi arsitektur, PRD, algoritma & wireframe
│   └── README.md
├── lib/                         # Driver eksternal (mysql-connector-j-*.jar, VorbisSPI)
├── resources/                   # Aset (logo, avatar, ikon UI, latar, audio) & template konfigurasi
│   ├── avatars/                 # roles/, villagers/, & spritesheets/ (512x512)
│   ├── backgrounds/             # Latar lobby (01), malam (02), siang (03), menu (04), fajar (05)
│   ├── icons/                   # Ikon atomik UI (fase, timer, host, chat, kronik, kemenangan)
│   ├── Werewolf Hollow Night Logo.png
│   ├── config.properties.example # Template konfigurasi online, TLS, heartbeat & rate limit
│   └── db.properties.example    # Template konfigurasi MySQL lokal & connection pool
├── sql/                         # Skrip DDL skema tabel MySQL (schema.sql)
├── test/                        # Unit & integration test (JUnit 5)
└── src/
    ├── Main.java                # Entry point aplikasi desktop GUI (Play Online & LAN Host)
    ├── ServerMain.java          # Entry point Dedicated Server tanpa GUI (untuk VPS / SSH)
    ├── model/                   # [M] Pure OOP Entities, RoomSettings, contracts/, enums/, roles/ (RoleRegistry)
    ├── service/                 # [Use Case] GameEngine, PhaseTimer, BotAiService, Leaderboard/Account/Room/ChatService
    ├── dao/                     # [DAO / JDBC] BaseDao, DatabaseManager (Connection Pool), *DaoImpl
    │   └── contracts/           # Interface CRUD DAO (PlayerDao, MatchDao, StatisticsDao, PlayerProfileDao)
    ├── controller/              # [C] Login/Host/ClientController, ClientMessageDispatcher & ClientSession (EDT)
    ├── view/                    # [V] MainFrame, PlayerViewData, UiTheme, UiAssets
    │   ├── page/                # Splash, Mode, Login, Register, MainMenu, Lobby (+CardFactory), Game (+StagePlayerCard)
    │   └── dialog/              # Dialog (Leaderboard, RoomSettings, PlayerProfile, Confirm, Dawn, Log, Reveal, Seer)
    ├── network/                 # [Socket/TLS] GameServer (Multi-Room), RoomRuntime, SocketTransportFactory, ClientHandler, GameClient
    └── util/                    # Helper (AppConfig, AppLogger, AuthRateLimiter, PasswordUtil PBKDF2, ValidationUtil, MusicPlayer)
```

<details>
<summary><strong>Pemetaan Konsep OOP, JDBC, Multithreading & GUI Swing</strong></summary>

| Konsep                          | Penerapan di Werewolf: Hollow Night                                                                                                                                                                                                               |
| :------------------------------ | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| **Abstraction**           | `abstract class Role`, kontrak aksi di `model/contracts/`, `abstract class BaseDao`, serta interface CRUD DAO di `dao/contracts/` (`PlayerDao`, `MatchDao`, `StatisticsDao`).                                                                     |
| **Inheritance**           | Subclass peran mewarisi `Role`; `PlayerDaoImpl`, `MatchDaoImpl`, dan `StatisticsDaoImpl` mewarisi `BaseDao` serta mengimplementasikan kontrak DAO masing-masing.                                                                                 |
| **Polymorphism**          | `GameEngine` memanggil aksi malam, inspeksi, dan efek kematian secara polimorfik melalui `Role` dan kontraknya; `AccountService` & `GameEngine` bergantung pada interface DAO.                                                                    |
| **Encapsulation**         | Status hidup, peran rahasia, dan perolehan suara bersifat `private` dan hanya diubah lewat method tervalidasi.                                                                                                                                    |
| **JDBC & DAO**            | Driver `mysql-connector-j` di `lib/`, interface CRUD + implementasi per tabel, query `PreparedStatement` dalam konstanta `final`, serta transaksi `commit` & `rollback`.                                                                          |
| **Multithreading**        | Thread terpisah untuk **PhaseTimer**, **GameServer/ClientHandler**, **GameClient**, dan **SwingWorker**; pengamanan shared state memakai **`synchronized`** & **`volatile`**; pembaruan UI pada **EDT** melalui **`SwingUtilities.invokeLater`**. |
| **GUI (`javax.swing`)** | Komponen 3 lapis: top-level (`MainFrame`, `view/dialog/*`), halaman & kontainer (`view/page/*`, `JTabbedPane`, `JScrollPane`), dan komponen atomik (`JButton`, `JLabel`, `JList`, `JTextField`).                                                 |

</details>

### Dokumentasi UML ([`UML.drawio`](UML.drawio) & [`docs/`](docs/README.md))

- [x] **UML Diagram Sumber (`UML.drawio`)**
- [x] **Arsitektur, PRD & Algoritma (`docs/ARCHITECTURE.md`, `docs/PRD.md`, `docs/ALGORITHMS.md`)**

---

<a id="cara-menjalankan"></a>

## Panduan Setup & Menjalankan

### Prasyarat

- **JDK 11 atau lebih baru** (direkomendasikan JDK 17 / JDK 21 LTS)
- **MySQL Server 8.0+**
- Driver JDBC **`mysql-connector-j-*.jar`** di dalam folder `lib/`

<details>
<summary><strong>Langkah Setup & Perintah Kompilasi (Windows / Linux / macOS)</strong></summary>

1. **Clone repository**

   ```bash
   git clone <url-repository>
   cd Werewolf-java
   ```
2. **Siapkan database MySQL**

   - Buat database `werewolf` di MySQL lokal.
   - Jalankan skrip DDL pada [`sql/schema.sql`](sql/schema.sql).
3. **Konfigurasi koneksi database**

   - Salin [`resources/db.properties.example`](resources/db.properties.example) menjadi `resources/db.properties`.
   - Sesuaikan `db.url`, `db.user`, dan `db.password` *(file `resources/db.properties` sudah di-ignore Git)*.
   - Letakkan driver JDBC `mysql-connector-j-*.jar` di dalam folder `lib/`.
4. **Kompilasi & Jalankan**

   **Windows (PowerShell):**

   ```powershell
   New-Item -ItemType Directory -Force -Path bin | Out-Null
   $files = Get-ChildItem -Path src -Recurse -Filter *.java | ForEach-Object { $_.FullName }
   javac -cp "lib/*" -d bin $files
   java -cp "bin;lib/*;resources" Main
   ```

   **Linux / macOS (termasuk Dedicated Server di SSH / Instabox):**

   ```bash
   mkdir -p bin
   javac -cp "lib/*" -d bin $(find src -name "*.java")
   # Jalankan aplikasi desktop:
   java -cp "bin:lib/*:resources" Main
   # Atau jalankan Dedicated Server headless (port opsional, default 5000):
   java -cp "bin:lib/*:resources" ServerMain 5000
   ```

</details>

---
