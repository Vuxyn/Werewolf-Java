# Werewolf: Hollow Night - Web 3D Action Edition
## Ringkasan Produk & Product Requirements Document (PRD)

**Versi Dokumen:** 2.0 (Web 3D Action-Deduction Edition)  
**Status:** Draft Spesifikasi Konsep & MVP  
**Dokumen Terkait:** [README.md](../README.md), [ARCHITECTURE.md](ARCHITECTURE.md), [ALGORITHMS.md](ALGORITHMS.md)

---

## 1. Ringkasan Eksekutif

**Werewolf: Hollow Night - Web 3D Action Edition** adalah game multiplayer berbasis browser yang menggabungkan **deduksi sosial Werewolf** dengan **pertarungan aksi real-time 3D (Action Combat)**. Pemain tidak lagi hanya memilih target lewat menu statis, melainkan menggerakkan karakter 3D secara bebas di peta desa gothic, menghindar (dash/dodge), menyerang, menangkis, memasang jebakan, dan bertahan hidup di tengah kabut malam sebelum berkumpul kembali di siang hari untuk mengungkap siapa pengkhianatnya.

### Konsep Inti ("Hunt by Night, Deduce by Day")
- **Siang Hari (Eksplorasi, Persiapan & Sidang Desa)**: Peta desa terang. Pemain bergerak bebas menyelesaikan tugas desa untuk mengisi energi skill, mengamati perilaku pemain lain, berdiskusi, lalu melakukan voting eksekusi di Alun-Alun.
- **Malam Hari (Real-Time Action Hunt & Survival)**: Kabut pekat dan Fog of War menyelimuti desa. Kubu Serigala dapat mengaktifkan wujud berburu dan menggunakan skill serangan mematikan, sementara Kubu Desa dapat melawan balik, men-stun, memasang perisai, atau kabur menggunakan skill aksi masing-masing.
- **Deduksi Berbasis Bukti Pertempuran**: Karena pertarungan malam berlangsung real-time dengan HP dan cooldown, korban yang selamat membawa cerita nyata ke sidang siang (lokasi penyerangan, arah kabur penyerang, atau efek skill yang sempat mengenai musuh).

---

## 2. Masalah & Peluang Desain

### Mengapa Hybrid Action + Werewolf?
1. **Mengurangi Waktu Pasif**: Pada Werewolf klasik, pemain tanpa peran malam hanya diam menunggu timer. Dengan format action 3D, seluruh pemain tetap aktif bergerak, berjaga, menghindar, atau membantu rekan saat malam.
2. **Momen Dramatis yang Organik**: Kabur tipis dengan sisa 15 HP dari sergapan di hutan pinus, atau men-stun penyerang tepat sebelum fajar tiba, menciptakan cerita gameplay yang jauh lebih seru dan mudah diingat.
3. **Akses Instan di Browser**: Tanpa instalasi `.exe`, cukup kirim tautan room 6 digit ke teman untuk langsung bermain di browser desktop/laptop.

### Tantangan Utama & Solusi Desain (Anti-Deathmatch)
Agar game tidak berubah menjadi *free-for-all deathmatch* tanpa deduksi:
- **Fog of War & Identitas Tersembunyi saat Malam**: Jarak pandang menyempit drastis saat malam; nama/penampilan penyerang yang bertransformasi disamarkan oleh kabut.
- **Batas Pertempuran Siang**: Skill serangan mematikan dinonaktifkan saat Sidang Desa di siang hari sehingga eksekusi siang tetap ditentukan lewat diskusi dan voting.
- **Risiko Friendly-Fire / Jejak Aksi**: Penggunaan skill serangan di malam hari menghasilkan suara, cahaya sesaat, atau jejak aura sehingga penyerang harus memilih waktu dan lokasi secara taktis agar tidak ketahuan saksi.

---

## 3. Target Pengguna & Persona

| Persona | Motivasi Bermain | Elemen Kunci yang Dicari |
| :--- | :--- | :--- |
| **Pemain Action / MOBA / Top-Down** | Menyukai kontrol responsif (WASD, aim mouse, dash, combo skill) | Hitbox akurat, feedback serangan terasa berat, cooldown taktis |
| **Pemain Social Deduction** | Menyukai manipulasi, alibi, membaca gelagat, dan voting | Informasi terbatas di kabut malam, diskusi siang berbasis bukti nyata |
| **Grup Teman / Komunitas Discord** | Ingin game cepat yang seru dimainkan bareng lewat browser | Invite link instan, pengaturan room fleksibel, 6-12 pemain |
| **Solo Tester / Pemain Baru** | Ingin latihan mekanik skill dan map sebelum main dengan orang lain | Mode latihan dengan Bot AI yang bisa bergerak dan memakai skill |

---

## 4. Gameplay & Sistem Aksi 3D

### 4.1 Sudut Pandang Kamera & Kontrol
**Rekomendasi Utama: Top-Down / Isometric 3D Action (seperti V Rising / MOBA Arena)**
- **Alasan**: Kontrol `WASD` + arah bidik kursor mouse sangat presisi di browser, performa WebGL jauh lebih stabil, mudah membaca jarak serangan/AoE di tanah, dan cocok dengan mekanik Fog of War melingkar di sekitar karakter.
- **Skema Kontrol**:
  - `W A S D`: Bergerak ke 8 arah.
  - `Mouse Cursor`: Mengarahkan hadapan karakter dan bidikan skill (aiming).
  - `Klik Kiri (LMB)`: **Basic Attack** (serangan dasar ringan sesuai peran/kubu).
  - `Space / Shift`: **Dash / Dodge** (menghindar cepat, memakai Stamina, jeda kebal singkat).
  - `Q`: **Primary Skill** (skill aksi aktif utama, misalnya proyektil, lunge, atau tebasan area).
  - `E`: **Tactical / Utility Skill** (misalnya perisai, jebakan, lentera penerang kabut, atau transformasi).
  - `R`: **Ultimate / Signature Skill** (cooldown panjang atau aktif setelah bar energi penuh).
  - `F`: Interaksi objek desa (menyalakan obor, mengerjakan tugas siang, membuka gerbang).
  - `Enter / Tab`: Chat & Peta Mini / Daftar Pemain.

### 4.2 Atribut Tempur Pemain
Setiap karakter di arena 3D memiliki status real-time yang dikelola server:
- **HP (Health Point)**: Default 100 HP. Jika HP mencapai 0 pada fase malam, pemain gugur dan masuk **Mode Arwah (Ghost)** yang masih bisa melayang menonton arena dan berbicara di kanal Arwah.
- **Stamina**: Default 100, regenerasi otomatis. Dipakai untuk Dash/Dodge dan sprint singkat.
- **Energy / Ultimate Gauge**: Terisi lewat menyelesaikan tugas desa saat siang, mendaratkan skill, atau bertahan hidup melewati malam.
- **Status Efek (Crowd Control & Buff)**: `STUN` (tidak bisa gerak/serang sesaat), `SLOW` (kecepatan gerak turun), `SHIELD` (menyerap damage), `REVEALED` (terlihat di kabut sesaat), `BLEED` (meninggalkan jejak langkah).

### 4.3 Peta Desa 3D (Compact Arena)
Ukuran peta dijaga tetap ringkas (sekitar 80m x 80m) agar pertemuan antar pemain sering terjadi:
1. **Alun-Alun Api Unggun (Tengah)**: Zona aman/berkumpul saat Sidang Siang dan titik spawn awal.
2. **Hutan Pinus Berkabut (Utara)**: Area gelap dengan pepohonan sebagai penghalang pandangan (line of sight), rawan penyergapan.
3. **Menara Lonceng & Gereja Tua (Timur)**: Landmark tinggi dengan objek tugas desa untuk memulihkan cahaya.
4. **Pemukiman Warga & Lorong Sempit (Barat)**: Jalur berliku untuk kabur atau memasang jebakan.
5. **Sumur Tua & Dermaga Kabut (Selatan)**: Area terbuka dengan visibilitas minim saat malam.

### 4.4 Siklus Pertandingan

| Fase | Durasi Default | Aktivitas Utama | Status Combat |
| :--- | :--- | :--- | :--- |
| **1. Lobby & Persiapan** | Fleksibel (Host) | Pemain masuk arena lobby, coba gerak/latihan, Host atur room & bot | Non-lethal (latihan gerak) |
| **2. Role Reveal** | 6 detik | Pengungkapan peran rahasia + ringkasan tombol skill Q/E/R | Nonaktif |
| **3. Fase Malam (Hunt)** | 45-60 detik | Kabut turun, jarak pandang sempit, perburuan & pertahanan real-time | **Aktif Penuh (Real-Time)** |
| **4. Fase Fajar** | 8 detik | Pemain hidup ditarik ke Alun-Alun, pengumuman korban malam & peran korban | Nonaktif |
| **5. Siang - Eksplorasi & Tugas** | 30 detik (opsional) | Pemain menyelesaikan tugas desa untuk isi Ultimate / kumpulkan petunjuk bekas pertempuran | Non-lethal / Utility |
| **6. Siang - Diskusi & Voting** | 45d Diskusi + 30d Vote | Diskusi chat/alibi, lalu memilih & mengunci suara eksekusi di Alun-Alun | Nonaktif (Voting) |
| **7. Akhir Pertandingan** | - | Syarat menang tercapai (Desa Menang / Serigala Menang / Seri), ungkap semua peran & statistik tempur | Nonaktif |

### 4.5 Kondisi Kemenangan
- **Kubu Desa Menang**: Seluruh pemburu utama dari Kubu Serigala tereliminasi.
- **Kubu Serigala Menang**: Jumlah anggota Kubu Serigala hidup sama dengan atau melebihi jumlah Kubu Desa hidup.
- **Seri (Draw)**: 3 putaran penuh (Malam + Siang) berlalu tanpa ada eliminasi.

---

## 5. Sistem Peran & Skill (Modular & Belum Final)

> **Catatan Penting:** Daftar peran final permainan **belum ditentukan oleh tim (TBD)**. PRD ini tidak mengunci daftar peran atau nama skill final tertentu.

Agar tim bebas merancang dan menyeimbangkan daftar peran di kemudian hari, sistem dirancang menggunakan dua registri data-driven di server:

### 5.1 Arsitektur `RoleRegistry` + `SkillRegistry`
Setiap peran tersusun dari metadata identitas + komposisi slot skill:
- **Metadata Peran**: `roleCode`, `displayName`, `faction` (Kubu Desa / Kubu Serigala), `baseHp`, `moveSpeed`, `visionRadiusNight`, `hasVillainChatAccess`.
- **Komposisi Skill (`basic`, `skillQ`, `skillE`, `skillR`)**: Setiap skill didefinisikan secara deklaratif dengan parameter:
  - `hitboxType`: `MELEE_ARC` (tebasan kipas), `PROJECTILE` (tembakan garis lurus), `AOE_CIRCLE` (area di sekitar posisi/kursor), `DASH_STRIKE` (menerjang), `SELF_BUFF` (perisai/transformasi/lentera), atau `TRAP` (jebakan di tanah).
  - `damage`, `shieldAmount`, `cooldownMs`, `castTimeMs`, `range`, `statusEffect` (`STUN`, `SLOW`, `REVEALED`, dll.).
  - `vfxKey` & `sfxKey` agar client 3D merender animasi, partikel, dan efek suara yang sesuai secara otomatis.

### 5.2 Contoh Arketipe Skill (Hanya Ilustrasi Kategori, Bukan Daftar Final)
- **Arketipe Pemburu / Kubu Serigala**: Transformasi gelap di kabut, terjangan cepat (`DASH_STRIKE`), cakaran jarak dekat (`MELEE_ARC`), lolongan pelambat gerak (`AOE_CIRCLE` + `SLOW`).
- **Arketipe Pelindung / Kubu Desa**: Perisai pelindung rekan (`SHIELD`), lentera pembuka kabut (`REVEALED`), proyektil pendorong/stun jarak menengah (`PROJECTILE` + `STUN`), jebakan area (`TRAP`).
- **Arketipe Pengintai / Taktis**: Deteksi jejak aura pertempuran, tanda incaran pada lawan, atau gangguan penglihatan kabut.

---

## 6. Ruang Lingkup Produk

### 6.1 Termasuk dalam MVP (v1.0)
- Autentikasi (Register, Login, Logout, opsional Guest Mode) + rate limiting.
- Multi-Room Lobby dengan kode 6 digit, invite link, pengaturan room Host (durasi fase, batas pemain 6-12, preset combat), dan Bot AI latihan.
- 1 peta Desa 3D stylized low-poly lengkap dengan collision (tembok, rumah, pohon) dan sistem Fog of War malam.
- Pergerakan real-time WASD + aim mouse + Dash + sistem 4 slot aksi (`LMB`, `Q`, `E`, `R`) yang divalidasi penuh oleh server (20-30 tick/detik).
- Siklus Malam (Action Hunt) -> Fajar -> Siang (Diskusi & Voting) -> Kondisi Kemenangan.
- Chat multi-kanal (`LOBBY`, `PUBLIC`, `WEREWOLF`, `GHOST`, `SYSTEM_LOG`).
- Heartbeat, reconnect grace period (mengembalikan pemain ke posisi/status aktifnya), dan Host migration.
- Profil pemain, 12 pilihan avatar 3D, Papan Peringkat (Leaderboard), dan Riwayat Pertandingan (termasuk statistik combat seperti total damage & eliminasi).

### 6.2 Di Luar Ruang Lingkup MVP (Rencana v2.0+)
- Proximity Voice Chat berbasis WebRTC (suara melemah sesuai jarak 3D di peta).
- Banyak variasi map 3D (Kastil, Pelabuhan Kabut, Tambang Tua).
- Sistem crafting item atau toko equipment di tengah pertandingan.
- Matchmaking ranked ELO dan turnamen.

---

## 7. Persyaratan Fungsional (Functional Requirements)

- **FR-01 (Akun & Keamanan Sesi)**: Pengguna dapat mendaftar, login, atau masuk sebagai tamu; server membatasi percobaan login gagal (rate limiting) dan mencegah login ganda.
- **FR-02 (Multi-Room & Pengaturan)**: Server mengelola banyak room aktif secara paralel; Host dapat mengatur durasi fase, kapasitas (6-12 pemain), serta menambah/mengurangi Bot AI sebelum pertandingan dimulai.
- **FR-03 (Gerak & Fisika Authoritative)**: Client mengirim input arah gerak & sudut aim; server menghitung posisi valid (mencegah nembus tembok/speedhack) dan menyiarkan snapshot posisi ke pemain dalam radius pandang.
- **FR-04 (Sistem Skill & Hitbox Server-Side)**: Saat pemain menekan `LMB`/`Q`/`E`/`R`, server memvalidasi fase aktif, status hidup, status CC (`STUN`), cooldown, dan benturan hitbox sebelum mengurangi HP atau menerapkan efek status.
- **FR-05 (Fog of War & Kerahasiaan Informasi)**: Pada Fase Malam, server menerapkan *interest management* atau membatasi informasi posisi/identitas pemain di luar radius penglihatan untuk mencegah cheat wallhack/ESP lewat inspeksi paket jaringan.
- **FR-06 (Fajar & Voting Siang)**: Pada pergantian ke Fajar, server memindahkan seluruh pemain hidup ke Alun-Alun, menonaktifkan combat lethal, mengumumkan korban malam, lalu membuka diskusi dan voting dengan mekanisme pilih sementara & kunci suara.
- **FR-07 (Bot AI Action)**: Bot AI mampu bernavigasi menghindari rintangan dasar, mengejar atau menghindar saat malam, memakai skill pada target valid, dan ikut melakukan voting saat siang.
- **FR-08 (Ketahanan Koneksi)**: Heartbeat mendeteksi koneksi terputus, reconnect grace period menyimpan status pemain selama 45 detik agar refresh tab tidak langsung menggugurkan pemain, dan Host migration menjaga room tetap hidup di lobby.
- **FR-09 (Meta Data)**: Setelah match selesai, hasil pertandingan, peran, statistik menang/kalah, dan ringkasan aksi tersimpan di database untuk Profil, Leaderboard, dan Riwayat Match.

---

## 8. Persyaratan Non-Fungsional (Non-Functional Requirements)

- **Performa Rendering 3D**:
  - Stabil 60 FPS di laptop kelas menengah; menyediakan preset grafis Rendah/Sedang/Tinggi (mengatur shadow, bloom, jumlah partikel kabut).
  - Ukuran total aset awal terkompresi (Draco `.glb`, tekstur WebP, audio `.ogg`) maksimal **20 MB**.
- **Performa Jaringan Real-Time**:
  - Server simulation tick rate: **20 Hz - 30 Hz** (update setiap 33-50 ms).
  - Client-side prediction untuk gerakan lokal + entity interpolation untuk pemain lain agar gerakan tetap halus pada ping 40-150 ms.
  - Payload snapshot ringkas (hanya mengirim delta perubahan posisi/HP/state, bukan seluruh peta).
- **Keamanan**:
  - Wajib HTTPS + WSS di produksi.
  - Anti-cheat dasar: seluruh validasi kecepatan gerak, cooldown skill, jarak serangan, dan perhitungan damage wajib dilakukan di server (client hanya mengirim intent/input).

---

## 9. Arsitektur Teknis & Tech Stack

Karena gameplay kini bersifat **real-time action 3D (20-30 tick/detik)**, arsitektur jaringan dirancang untuk sinkronisasi state real-time berlatensi rendah.

```mermaid
flowchart LR
    subgraph Browser["Web Client (Browser 60 FPS)"]
        Input["Input Controller (WASD + Mouse Aim + Q/E/R/Space)"]
        Render["3D Renderer (Three.js / React Three Fiber)"]
        Predict["Client Prediction & Entity Interpolation"]
        HUD["Action HUD (HP, Stamina, Cooldown, Chat, Vote)"]
        NetClient["WebSocket / Colyseus Client"]
        Input --> Predict
        Input --> NetClient
        NetClient --> Predict
        Predict --> Render
        NetClient --> HUD
    end

    subgraph GameServer["Authoritative Real-Time Server (20-30 Hz)"]
        Lobby["Room Manager & Auth Gateway"]
        Loop["Fixed Tick Simulation Loop (Collision + Hitbox + HP)"]
        State["MatchStateMachine (Night Hunt / Dawn / Day Vote)"]
        Registry["RoleRegistry & SkillRegistry"]
        Bot["Bot AI Controller"]
        Lobby --> Loop
        Loop --> State
        State --> Registry
        Loop --> Bot
    end

    DB[("PostgreSQL / MySQL")]
    NetClient <-->|"Binary/JSON Delta over WSS"| Lobby
    GameServer <--> DB
```

### Rekomendasi Tech Stack
- **Frontend 3D & UI**:
  - **TypeScript + Vite + React** (untuk Menu, Lobby, HUD HP/Skill Cooldown, Chat, Leaderboard).
  - **Three.js + React Three Fiber (`@react-three/fiber`, `@react-three/drei`)** untuk rendering 3D, lighting malam/siang, partikel serangan, dan animasi karakter `.glb`.
  - **Zustand** untuk state sinkronisasi super cepat tanpa membebani re-render React di dalam loop 60 FPS.
- **Backend Real-Time Action Server**:
  - **Rekomendasi Utama: TypeScript + Node.js/Bun + Colyseus** (framework game server multiplayer real-time khusus web yang sudah menyediakan multi-room, fixed tick loop, binary delta state sync, reconnect bawaan, dan integrasi browser mulus).
  - **Fisika/Collision Server**: Collision 2D pada bidang tanah (X, Z) memakai lingkaran & kotak AABB agar ringan, deterministik, dan mampu menampung puluhan room di satu VPS kecil.
- **Database**:
  - **MySQL** (dapat memakai skema inti dari [sql/schema.sql](../sql/schema.sql) untuk `player_accounts`, `matches`, `match_participants`, `player_statistics`, `player_profile_preferences`) atau **PostgreSQL**.

---

## 10. Alur Layar & Transisi Gameplay

```mermaid
flowchart TD
    Home["Landing & Invite Link"] --> Auth["Login / Register / Guest"]
    Auth --> Menu["Main Menu (Buat Room, Gabung, Profil, Leaderboard)"]
    Menu --> Lobby["3D Lobby Arena (Gerak Bebas, Pengaturan Host, +Bot)"]
    Lobby --> Reveal["Role & Skill Loadout Reveal (Q/E/R)"]
    Reveal --> NightHunt["Malam: Real-Time Action Hunt (Fog of War + Combat)"]
    NightHunt --> Dawn["Fajar: Kumpul Alun-Alun & Pengumuman Korban"]
    Dawn --> Check1{"Cek Kemenangan"}
    Check1 -- "Lanjut" --> DayPhase["Siang: Tugas Desa + Diskusi + Voting Eksekusi"]
    DayPhase --> Check2{"Cek Kemenangan"}
    Check2 -- "Lanjut" --> NightHunt
    Check1 -- "Selesai" --> Result["Layar Hasil, Reveal Peran & Statistik Combat"]
    Check2 -- "Selesai" --> Result
    Result --> Lobby
```

---

## 11. Roadmap Pengembangan (MVP dalam 4 Fase)

| Fase | Estimasi | Deliverable Utama | Target Uji |
| :--- | :--- | :--- | :--- |
| **Fase 1: Prototype Gerak & Combat 3D** | Minggu 1-2 | Setup monorepo (`client/` React+Three.js, `server/` Colyseus TS), peta kotak prototipe, gerak WASD + aim mouse + Dash + 1 Basic Attack + HP bar yang sinkron antar 2 browser | 2 browser bisa saling melihat gerak halus, menyerang, dan mengurangi HP secara authoritative |
| **Fase 2: Skill Engine & Siklus Malam-Siang** | Minggu 3-5 | Implementasi `SkillRegistry` (hitbox arc, projectile, AoE, shield, stun, cooldown), `RoleRegistry` modular, Fog of War malam, siklus Malam -> Fajar -> Diskusi & Voting Siang, dan Bot AI dasar | 1 pemain + 5 bot bisa menyelesaikan 1 match penuh (combat malam + voting siang hingga selesai) |
| **Fase 3: Peta Desa 3D, VFX, Audio & Meta** | Minggu 6-8 | Bangun 5 zona peta Desa 3D low-poly, animasi karakter & VFX skill, integrasi audio `.ogg` per fase, Auth + DB persistence, Profil + 12 Avatar, Leaderboard, dan Riwayat Match | Pengalaman visual/audio utuh dan statistik tersimpan ke database |
| **Fase 4: Anti-Cheat, Optimasi & Deploy** | Minggu 9-10 | Optimasi Fog of War server-side (interest culling), kompresi Draco `.glb`, preset grafis, uji reconnect & host migration, deploy produksi HTTPS/WSS | Stabil 60 FPS dan lancar diuji 8-12 pemain secara serentak |

---

## 12. Risiko Teknis & Mitigasi

| Risiko | Dampak | Mitigasi |
| :--- | :--- | :--- |
| **Lag / rubber-banding pada aksi real-time** | Serangan meleset, terasa tidak responsif | Gunakan client-side prediction untuk gerak, kompensasi hitbox kecil di server, dan binary delta sync (Colyseus) |
| **Ketidakseimbangan antara Action vs Deduksi** | Game jadi adu mekanik saja tanpa diskusi, atau sebaliknya terlalu mudah mati | Balancing ketat pada HP, cooldown panjang untuk skill lethal, dan mekanik Fog of War + saksi agar informasi tetap bernilai tinggi saat siang |
| **Cheat ESP/Wallhack di browser** | Pemain melihat lokasi lawan di dalam kabut lewat DevTools | Server tidak mengirim koordinat pemain yang berada di luar radius pandang malam (server-side visibility filtering) |
| **Scope aset animasi 3D membengkak** | Proyek tidak selesai | Gunakan 1 rig karakter dasar (Mixamo/stylized low-poly) yang dipakai ulang untuk 12 variasi avatar dengan warna/topi/efek partikel berbeda |

---

## 13. Metrik Keberhasilan (KPI)

- **Responsivitas Kontrol**: Input gerak dan dash terasa instan (< 50 ms feedback visual lokal) pada koneksi ping <= 100 ms.
- **Keseimbangan Gameplay**: Rasio kemenangan Kubu Desa vs Kubu Serigala berada di kisaran 45%-55% pada uji coba 6-12 pemain.
- **Performa Browser**: Minimal 50-60 FPS pada laptop kelas menengah (preset Sedang) saat 12 karakter aktif di arena.
- **Stabilitas Sesi**: >= 95% pemain yang me-refresh tab berhasil reconnect kembali ke pertandingan tanpa memutus room.
