# Perubahan dari kode asli (folder `DriveSafe_asli`)

## Masalah: false positive saat alat didiamkan

Hasil ukur pada alat (perintah `baseline 20`, alat diam total di meja, kode asli):

| Fitur | Nilai maks saat DIAM | Ambang (profil motor) |
|---|---|---|
| G | 1,07 g | 3,2 g |
| J (jerk) | 21,2 m/s³ | 40 m/s³ |
| R (rotational jerk) | 563 deg/s² | 800 deg/s² |

Penyebab ada dua, dan keduanya diperlukan untuk terjadi false positive:

1. **J dan R adalah turunan per cuplikan** (dibagi Ts = 0,01 s), sehingga derau sensor diperbesar 100×. Dalam keadaan diam, derau saja sudah mencapai 50–70 % ambang. Ketukan ringan di meja, getaran, atau lonjakan derau sesaat cukup untuk melewatinya.
2. **Tahap 1 memakai OR**: G **atau** J **atau** R **atau** shock. Setelah terpicu, tahap verifikasi `f2` (diam 3 detik) **langsung terpenuhi** karena alatnya memang diam. Akibatnya, satu lonjakan derau J/R pada alat yang diam langsung dianggap kecelakaan valid.

## Perbaikan

| Berkas | Perubahan |
|---|---|
| `config.h` | `DERIV_WINDOW_SAMPLES 5`: J dan R dihitung atas jendela 50 ms, bukan antar-cuplikan. Derau turun sekitar 5×; lonjakan benturan (puluhan ms) tetap tertangkap. |
| `config.h` | `REQUIRE_IMPACT_TRIGGER 1`: tahap 1 hanya terpicu oleh **benturan nyata** (G > Gth atau shock). J dan R tetap dihitung dan dicatat di event log sebagai data pendukung. Jalur rollover (miring > 60° selama 1,5 s) tidak diubah. |
| `config.h` | `PIN_BUTTON 4`: sesuai PCB DriveSafe v1.2 (J3 BTN → GPIO4). Kode asli memakai GPIO33, yang tidak tersambung ke tombol di PCB. |
| `config.h` | `PIN_GSM_RST -1`: pin RST SIM800L tidak disambung di PCB. |
| `detector.h/.cpp` | Riwayat 5 cuplikan untuk perhitungan J dan R di atas jendela tersebut; `stageEventDetection` mengikuti `REQUIRE_IMPACT_TRIGGER`. |

Hasil ukur setelah perbaikan (alat diam, `baseline 30`): J maks 13 m/s³, R maks 313 deg/s². Nilai khasnya J 1–3 m/s³ dan R 3–17 deg/s² (sebelumnya J 0–18, R 36–227). Yang lebih penting, J dan R tidak bisa lagi memicu deteksi sendirian.

## Catatan

- Untuk mengembalikan perilaku asli: `REQUIRE_IMPACT_TRIGGER 0` dan `DERIV_WINDOW_SAMPLES 1`.
- Usulan dari perintah `baseline` (margin 1,3×) bisa **menurunkan** ambang, misalnya saran J_th 28 saat alat diam. Jangan dipakai dari rekaman alat diam. Rekam saat **berkendara normal** (polisi tidur, jalan rusak, rem mendadak), lalu pilih G_th dengan margin yang lebih besar dari 1,3×.
## Perbaikan 2: sinyal GSM selalu 0 % dan baterai 0 %

| Berkas | Perubahan |
|---|---|
| `gsm.cpp` `refreshStatus()` | **Bug:** `waitFor("+CSQ:")` langsung kembali begitu teks `+CSQ:` muncul, **sebelum angkanya terkirim**. Akibatnya RSSI selalu terbaca 0, dan status jaringan selalu "tidak terdaftar" (masalah yang sama di `+CREG:`). Sekarang menunggu `OK` (akhir jawaban) baru diparsing. SMS tetap terkirim karena `sendSMS` tidak memeriksa status ini. Itu sebabnya aplikasi menampilkan "GSM 0%" padahal SMS berhasil. |
| `gsm.cpp` `refreshStatus()` | Menambahkan `AT+CBC`: SIM800L melaporkan tegangan catunya sendiri. SIM800L dicatu langsung dari baterai lewat saklar (VSW), jadi nilai ini sama dengan **tegangan baterai**. Tidak perlu tambahan hardware. |
| `DriveSafe.ino` `readBatteryPercent()` | Memakai tegangan dari SIM800L (sebelumnya ADC GPIO34, yang di PCB tidak tersambung ke apa pun) dengan kurva Li-ion 18650. Perintah `status` menampilkan mV-nya. |

Catatan baterai:
- Nilai diperbarui tiap 30 detik (bersama sinyal GSM). Saat baru menyala, nilainya 0 % sampai pembacaan pertama.
- Saat **dicas**, tegangan terbaca lebih tinggi dari isi sebenarnya. Saat SIM800L memancar, tegangan turun sesaat. Persentase ini perkiraan, cukup untuk indikator penuh, setengah, atau hampir habis.

## Perbaikan 3: pengiriman SMS lebih andal + log

| Berkas | Perubahan |
|---|---|
| `gsm.cpp` `prepare()` | Sebelum **setiap** percobaan kirim: cek modul menjawab `AT`, kirim ulang `ATE0`, `AT+CMGF=1`, `AT+CSCS="GSM"`, cek SIM, lalu **tunggu terdaftar ke jaringan** (maks 30 s, percobaan ulang 15 s). SIM800L bisa reset sendiri saat tegangan turun ketika memancar, dan pengaturannya hilang. Kode lama hanya mengirim pengaturan sekali saat boot. |
| `gsm.cpp` `sendSMS()` | SMS hanya dianggap terkirim bila ada jawaban `+CMGS:`. Kode lama juga menerima teks "OK" di mana saja, sehingga bisa salah lapor terkirim. Batas tunggu dinaikkan dari 15 s ke 60 s (sesuai datasheet SIM800L). |
| `gsm.cpp` log | Setiap langkah (sinyal, baterai, error dari modul, hasil) dicatat ke `/gsm.log` di LittleFS, sehingga tetap tersimpan walaupun alat dimatikan. Baca dengan perintah Serial **`gsmlog`**. |

## Perbaikan 4: aplikasi bisa membaca nama alat dan daftar kontak

Sub-bab 10.2.5 mengharuskan halaman Kontak menampilkan daftar kontak
terdaftar beserta nama, nomor telepon, dan indikator kapasitas (contoh:
"3/5"), serta memungkinkan pengguna mengedit, menghapus, dan mengatur
prioritas. Semua itu mustahil kalau aplikasi tidak bisa membaca balik isi NVS.

Sebelumnya characteristic CONFIG hanya punya properti `WRITE`, sehingga
aplikasi dapat mengirim konfigurasi tetapi tidak pernah bisa menanyakan apa
yang tersimpan.

| Berkas | Perubahan |
|---|---|
| `config.h` | `BLE_CONFIG_JSON_LEN 480`: buffer penyusun JSON read-back. |
| `bleif.h` | Metode publik `refreshConfigValue()`. |
| `bleif.cpp` | `buildConfigJson()` dan `jsonAppendEscaped()`: menyusun JSON dari isi NVS dengan escape aman. |
| `bleif.cpp` | `ConfigCb::onRead()`: nilai disegarkan tepat sebelum dilayankan, jadi aplikasi tidak pernah menerima salinan basi. |
| `bleif.cpp` | Nilai juga disegarkan setiap kali CONFIG ditulis, dan sekali saat service dimulai agar pembacaan pertama tidak kosong. |
| `bleif.cpp` | Properti CONFIG menjadi `READ + WRITE + WRITE_NR`. |

Bentuk balasan saat dibaca:

```json
{"dev":"DriveSafe-4B70","own":"Budi","prof":"motor","cd":30,
 "cnt":2,"max":5,
 "c":[{"n":"Ayah","p":"+6285815196835","pr":1},
      {"n":"Ibu","p":"+6281234567891","pr":2}]}
```

| Field | Isi |
|---|---|
| `dev` | Nama perangkat, sama dengan nama advertising BLE |
| `own` | Nama pemilik |
| `prof` | Profil kendaraan |
| `cd` | Durasi hitung mundur, detik |
| `cnt` / `max` | Indikator kapasitas, membentuk "2/5" pada Sub-bab 10.2.5 |
| `c[]` | Daftar kontak: `n` nama, `p` nomor, `pr` prioritas |

Kunci di dalam `c[]` sengaja sama persis dengan skema tulis, sehingga
aplikasi cukup memiliki satu kelas model untuk dua arah. Kunci tingkat atas
berbeda antara tulis dan baca: `owner` saat menulis, `own` saat membaca.

Diuji di host dengan tiga kasus: tanpa kontak (87 byte), dua kontak
(167 byte), dan lima kontak penuh (339 byte). Ketiganya menghasilkan JSON
yang valid, dengan sisa buffer 141 byte pada kasus terburuk.

**Catatan untuk sisi aplikasi:** dengan lima kontak, balasan mencapai 339
byte — lebih besar dari satu paket ATT meski MTU 247. Android menangani
*Read Long Characteristic Value* secara otomatis, tetapi pustaka yang
memotong di batas MTU akan menerima JSON terpotong.

Versi firmware dinaikkan ke **1.1.0** agar build ini dapat dibedakan dari
yang sebelumnya langsung dari banner boot.

## Perbaikan 5: aplikasi tidak lagi menampilkan kecelakaan yang sama berulang

Aplikasi sempat terus-menerus menampilkan layar kecelakaan padahal alat hanya
mengirim satu kejadian. Dua hal di sisi firmware yang memperparahnya:

1. Nilai characteristic EVENT tetap tersimpan selamanya setelah kejadian
   selesai, sehingga pembacaan kapan pun mengembalikan kecelakaan lama.
2. Satu kecelakaan menghasilkan dua notifikasi (`SENDING` lalu `SENT`), dan
   aplikasi tidak punya cara pasti mengenali keduanya sebagai satu kejadian.
   Field `ts` tidak bisa dipakai karena bernilai 0 selama GPS belum fix.

| Berkas | Perubahan |
|---|---|
| `bleif.h` / `bleif.cpp` | Field `seq`: nomor urut yang naik tepat sekali per kecelakaan, pada fase `SENDING`. Fase `SENT` memakai nomor yang sama. |
| `bleif.cpp` | Metode `clearEvent()`: menyetel nilai EVENT menjadi `{}`. |
| `DriveSafe.ino` | `setState()` memanggil `clearEvent()` setiap kali sistem kembali ke `MONITOR`. |
| `bleif.cpp` | Buffer EVENT dinaikkan dari 300 ke 360 byte untuk menampung field baru. |

Bentuk EVENT sekarang:

```json
{"seq":3,"ph":"SENDING","ts":1793045160,"g":1.16,"j":94.6,"r":3064.9,
 "roll":-3.1,"pitch":-2.7,"sev":0,"sevn":"Ringan",
 "type":2,"typen":"Ditabrak belakang",
 "lat":-7.765934,"lon":110.383779,
 "map":"maps.google.com/?q=-7.765934,110.383779"}
```

Diuji di host: 236 byte dari kapasitas 360, JSON valid.

**Catatan untuk sisi aplikasi:** pengosongan di firmware hanya membereskan
nilai yang dibaca lewat BLE. Aplikasi tetap perlu mengosongkan salinan
lokalnya sendiri (`_lastEvent` di `BleManager.kt`), karena salinan itu tidak
ikut terhapus.

Versi firmware dinaikkan ke **1.1.1**.

## Perbaikan 6: cek sisa pulsa lewat USSD

Alat yang pulsanya habis akan gagal mengirim SMS darurat tanpa tanda apa pun.
Sub-bab 5.5.1 memilih pulsa reguler sebagai model biaya justru supaya
pengeluaran mudah diprediksi, tetapi dokumen tidak menyebutkan cara
memeriksanya. Pemeriksaan ini melengkapi pilihan itu.

| Berkas | Perubahan |
|---|---|
| `gsm.h` / `gsm.cpp` | `checkBalance(const char *ussd)`: mengirim `AT+CUSD=1,"<kode>",15` lalu menyimpan balasan operator. Hasil terakhir disimpan di memori beserta waktu pengambilannya. |
| `gsm.cpp` | `decodeUcs2Hex()`: sebagian operator membalas dalam pengkodean UCS2, yang muncul sebagai deretan heks. Fungsi ini mengubahnya menjadi teks UTF-8; balasan teks biasa dilewatkan apa adanya. |
| `config.h` | `GSM_USSD_TIMEOUT_MS 20000` dan `BALANCE_TEXT_MAX 120`. |
| `DriveSafe.ino` | Perintah Serial `pulsa <kode USSD>`, misalnya `pulsa *888#`. Tanpa argumen, perintah menampilkan hasil pemeriksaan terakhir beserta umurnya. |
| `bleif.h` / `bleif.cpp` | Perintah BLE `PULSA <kode>` pada characteristic CMD. |
| `bleif.cpp` | Field `bal` dan `balage` pada read-back CONFIG. |
| `config.h` | `BLE_CONFIG_JSON_LEN` dinaikkan dari 480 ke 640 byte untuk menampung teks pulsa. |

Kode USSD tidak ditanam di firmware karena berbeda tiap operator dan dapat
berubah sewaktu-waktu. Kode dikirim bersama perintah, sehingga penggantian
kartu tidak memerlukan unggah ulang.

Hasil pemeriksaan dibaca aplikasi lewat CONFIG, bukan STATUS. STATUS dikirim
setiap detik, sedangkan teks pulsa dapat mencapai 120 karakter dan hanya
berubah sesekali; menaruhnya di STATUS akan membengkakkan setiap notifikasi.

```json
{"dev":"DriveSafe-4B70","own":"Budi",
 "bal":"Pulsa Anda Rp15.000 berlaku s/d 30/11/2026","balage":123,
 "prof":"motor","cd":30,"cnt":2,"max":5,
 "c":[{"n":"Ayah","p":"+6285815196835","pr":1}]}
```

`balage` adalah umur hasil pemeriksaan dalam detik, bernilai 0 bila belum
pernah diperiksa.

Pemeriksaan ditolak selama sistem sedang menangani kejadian, karena prosesnya
memakai modem yang sama dan dapat memakan puluhan detik.

Diuji di host: kasus terburuk — lima kontak penuh, nama pemilik 16 karakter,
dan teks pulsa 120 karakter — menghasilkan 482 byte dari kapasitas 640, JSON
valid.

**Di luar dokumen.** Fitur ini tidak disebutkan di C-251 dan perlu
dicantumkan bila dipakai pada laporan.

Versi firmware dinaikkan ke **1.2.0**.
