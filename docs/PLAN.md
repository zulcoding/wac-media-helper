# Rencana Implementasi Sistem Media wac — 2026-12-17

Status: rencana, menunggu review Sol High ≥90 sebelum implementasi.
Keputusan Rizky: TIDAK bulk zip; app Android upload media diminimalkan;
tus di wac disk lokal Oracle cukup (S3 opsi migrasi nanti, key=hash);
setelah plan lolos ≥90 lanjut develop fondasi server dulu.

## 1. Konteks & tujuan
- wac arsip WhatsApp Oracle: 324 ribu pesan, 8 grup history import teks,
  ~73 ribu placeholder media `missing`, M2MPD live via GOWA webhook.
- Sudah ada: placeholder eksplisit, request-from-phone, halaman upload HP,
  PWA share-target, reader virtualized+pagination, fase0 people/dedupe/redaksi.
- Prototipe Android private AI Studio: SAF WhatsApp Media, WorkManager,
  matching nama file, browse/download reference. Belum publish.
- Tujuan: placeholder terisi versi minimize (referensi visual cukup),
  original tetap di HP, full quality on-demand, antrean HP ringan,
  upload cepat+resumable, matching aman tidak salah kait.

## 2. Arsitektur
```
HP Android                     wac Oracle (Bun/Elysia+SQLite)
WhatsApp Media (SAF)
  -> scan+manifest lokal       POST /api/media/check-hashes (batch)
  -> hash original+minimized   tus: POST/PATCH/HEAD /api/tus/*
  -> minimize WebP/poster      blob store disk lokal key=sha256
  -> antrean Room+WorkManager  matching engine + review queue
  -> upload tus chunk 4MiB     Reader: thumbnail via signed URL pendek
```
- Blob store: `data/blobs/sha256/ab/cd/<hash>` + metadata SQLite.
  Key=hash => dedupe fisik otomatis, migrasi S3 nanti salin objek saja.
- Estimasi: 73k x 100-300KB ≈ 7-22GB (label estimasi, ukur batch pilot).
  Cek ruang disk Oracle sebelum fase massal; alert 80%.
- Status terpisah: `uploaded` (blob terverifikasi) != `linked`
  (terkait placeholder). Tidak ada overwrite kaitan terkonfirmasi.

## 3. Pipeline minimize di HP
| Jenis | Profil |
|---|---|
| Foto | sisi maks 1600px WebP q75-80, JPEG q80 fallback, strip EXIF, koreksi orientasi, decode sampling |
| Screenshot/teks | 2000-2400px q85-90, uji OCR sampel sebelum kunci profil |
| Video | poster 640-960px + durasi default; transcode H264 hw 360p 300-600kbps hanya on-demand playback |
| Audio | voice note apa adanya; audio besar AAC mono 24-32kbps |
| Dokumen | jangan rasterisasi; metadata+teks+preview hal.1; kecil kirim utuh |
- Simpan URI SAF persisten, nama asli, ukuran, mtime, SHA-256 original.
  Hash memverifikasi, bukan memulihkan original terhapus.
- Minimize sekali di worker, staging privat kuota 250MiB, tidak kompres
  ulang saat retry. Reduksi foto 70-95%, poster >95%.

## 4. Antrean & background (hemat CPU/RAM)
- Room + satu antrean unik WorkManager, satu item per giliran,
  streaming, tidak muat file utuh ke RAM. Run 2-5 menit checkpoint/item.
- Jalur ringan UNMETERED default; transcode/hash besar +charging.
  Seluler opt-in kuota 100MB/hari. Backoff eksponensial, hormati Retry-After.
- Android 14+: expedited hanya batch kecil user; FGS dataSync transfer
  panjang dimulai user (Android 15 batas 6 jam/24 jam background).
- Reboot: WorkManager reschedule, state dari Room. OEM battery killer:
  status UI + tombol Lanjutkan, saran pengecualian hanya bila terbukti.
- Budget uji HP kelas bawah: RAM tambahan ≤64MiB, CPU <25% satu inti
  saat transfer, baterai ≤3 poin/100MB Wi-Fi layar mati. Panas: turunkan
  paralel, tunda minimize; baterai ≤20% tanpa charger: jeda.

## 5. Upload: tus + hash-first
- Manifest pull: app kirim batch hash (quick hash lalu SHA-256 minimized)
  ke check-hashes; server balas mana yang sudah ada => skip transfer,
  tetap proses linking.
- tus standar: POST buat sesi (ukuran+hash+metadata), PATCH chunk 4MiB,
  HEAD resume offset. HTTP/2 reuse, maks 2 file paralel Wi-Fi, 1 seluler.
- Progress dari byte diakui server. Selesai hanya setelah server verifikasi
  ukuran+SHA-256 dan blob persisten (fsync/rename atomik).
- Idempotensi: kunci sesi+hash; retry tidak duplikasi blob/link.
- Validasi server: sniff tipe byte, batas ukuran per jenis, tolak
  overwrite blob terverifikasi, karantina mismatch hash.

## 6. Matching aman
- Metadata sebelum minimize: nama asli, timestamp+zona, sender, tipe,
  chat bila diketahui. Indeks SQLite kolom kandidat, bukan scan 73k/file.
- Auto-link hanya: ID sumber tepercaya cocok, ATAU kandidat tunggal +
  metadata independen pendukung. Nama file tunggal saja TIDAK cukup.
- Ambigu => review queue UI wac: kandidat (grup/pengirim/waktu/preview),
  Pilih/Lewati/Batalkan. Kaitan terkonfirmasi tidak ditimpa otomatis.
- Audit log setiap link/unlink: siapa/kapan/dasar (auto/manual/skor).

## 7. Keamanan
- Helper token scoped khusus app: hanya check-hashes/tus/matching-submit,
  bukan sesi admin wac; rotasi+revoke; simpan EncryptedSharedPreferences;
  token tidak masuk chat/AI Studio/log.
- Izin grup dicek server-side di semua endpoint media/request/share.
- Media serving: signed URL umur pendek, bukan path publik permanen.
- Redaction flags bukan kontrol akses; media terflag secret tidak
  disajikan nilainya. Log tanpa isi pesan/token/nomor.
- Rate limit per token, batas sesi tus konkuren, TTL sesi tus terbengkalai
  + GC chunk yatim.

## 8. Fase implementasi
0. Plan lolos Sol ≥90 (gate; <90 setelah 3 loop = berhenti, lapor).
1. Fondasi server: migrasi aditif blob/tus-session/link/review/audit,
   check-hashes, tus endpoint disk lokal, blob store key=hash,
   helper token scoped, signed media serving. Backup DB sebelum write,
   tes copy-DB+synthetic, deploy restart, health+401 unauth verifikasi.
2. Matching+review queue UI, reader placeholder terisi thumbnail.
3. Android: lanjut prototipe (manifest, minimize, antrean, tus client,
   status/ambigu), sideload uji HP Rizky, TIDAK publish (gate Rizky).
4. Pilot batch nyata: cocok/ambigu/duplikat/putus jaringan/kill/resume,
   ukur budget HP + ukuran rata-rata + akurasi matching.
5. Skala bertahap per grup, pantau disk/antrean/review backlog.
   S3 hanya bila disk/tekanan membuktikan perlu.

## 9. Acceptance criteria
- Upload putus/kill/reboot resume dari offset server, blob hash cocok.
- Dedupe: hash sama tidak transfer ulang, linking tetap jalan.
- Matching: 0 auto-link dari nama saja; ambigu masuk review; audit ada.
- Budget HP pilot terukur vs target §4, hasil dicatat apa adanya.
- Unauth 401, token scoped tidak bisa endpoint admin, signed URL kedaluwarsa.
- Reader: thumbnail tampil, placeholder sisa tetap eksplisit, scroll stabil.
- Rollback: migrasi aditif, fitur flag off, blob/link bisa diabaikan
  reader kembali placeholder; backup DB pra-deploy tersedia.

## 10. Risiko & mitigasi
- Metadata export kurang => review manual jadi jalur normal, ukur di pilot.
- SAF izin dicabut/file hilang => status perlu tindakan, bukan retry loop.
- Disk Oracle penuh => kuota staging, alert, pilot ukur sebelum massal.
- OEM kill background => status transparan + Lanjutkan manual.
- Salah kait media sensitif => matching ketat §6 + audit + unlink.
- Proxy tus tidak mendukung PATCH/HEAD => uji fase1 sebelum Android.

## 11. Di luar scope / gate Rizky
Publish app, registrasi nomor WhatsApp lain, spend, bulk zip (ditolak),
backfill thread (NO-GO sampai golden lolos), full-quality massal.

## 12. Revisi loop 1 Sol High (82/82/80) — wajib sebelum implementasi
### 12.1 Konsistensi tus & crash recovery (P1)
- State machine sesi: UPLOADING -> VERIFYING -> READY; link hanya dari READY.
- Offset diakui hanya setelah byte chunk durabel (write+fsync file sesi).
  PATCH per sesi diserialisasi (lock), offset mismatch = 409 + HEAD ulang.
- Finalisasi idempoten: verifikasi panjang+SHA-256 payload di server,
  rename atomik filesystem sama ke blob key=hash, commit DB READY dalam
  transaksi; urutan rename->commit aman karena rekonsiliasi startup:
  blob tanpa row READY diadopsi/dikarantina, row READY tanpa blob = error
  terdeteksi, sesi offset-penuh belum READY difinalisasi ulang.
- Uji crash di tiap transisi: tengah PATCH, setelah PATCH terakhir,
  setelah rename sebelum commit, disk penuh tengah PATCH/finalisasi.
### 12.2 Otorisasi dedupe & akses (P1)
- check-hashes tidak membocorkan keberadaan blob di luar scope token:
  jawaban hanya untuk hash dalam grup yang token berhak; dedupe fisik
  global internal server, bukan hak akses. Hash bukan bukti izin.
- Validasi izin grup di: check-hashes, buat sesi tus, HEAD/PATCH sesi,
  linking, penerbitan signed URL, dan penyajian media (cek ulang,
  URL diteruskan tidak memberi akses grup lain). Unlink: URL lama
  kedaluwarsa maks 5 menit / invalidasi versi link.
- Uji token lintas grup: grup A tidak tahu/tidak bisa link blob grup B,
  termasuk hash sama di dua grup.
### 12.3 Matching diperketat (P1)
- Pisahkan hash original (klaim HP), hash payload minimized (verifikasi
  server), ID placeholder. Dedupe bukan bukti kecocokan.
- Auto-link hanya ID sumber tepercaya ter-scope akun/chat terverifikasi
  server. Tanpa itu: review, walau kandidat tunggal nama+waktu+pengirim
  (impor parsial/forward bisa menipu). Keunikan pencarian bukan identitas.
- Kaitan terkonfirmasi: conditional update DB (versi/status), worker
  paralel tidak bisa menimpa.
### 12.4 Kapasitas disk (P2)
- Reservasi kuota sebelum terima sesi (ukuran deklarasi), tolak sesi baru
  bila ruang bebas < ambang (mis. 2GB atau 10%, mana lebih besar),
  TTL sesi terbengkalai 7 hari + GC, kuota blob per token/grup.
- Uji restore DB+blob dari backup sebelum pilot massal.
### 12.5 Resume Android byte-identik (P2)
- Artefak minimized immutable di staging (hash+panjang+ID sesi tus di
  Room) dipakai resume; staging hilang = sesi lama dibatalkan, mulai baru.
  Refresh token tanpa ulang transfer. FGS onTimeout: checkpoint+stopSelf;
  tidak andalkan start FGS dataSync dari boot API 35+.
- Paralel: mulai serial 1 file; naik 2 Wi-Fi hanya setelah pilot ukur.
  Kuota seluler: reservasi byte sebelum PATCH, hitung retransmisi,
  cek jaringan+sisa kuota tiap chunk.
### 12.6 Gate pilot terukur (P2)
Ambang lulus sebelum tambah grup: budget HP §4 terukur, auto-link salah
0 pada sampel pilot berlabel, backlog review <10% batch, restore teruji.

## 13. Transparansi app: Watched folders/files (Rizky 2026-12-17 15:53)
- Layar "Dipantau": folder SAF yang di-watch (path tampil, izin status,
  jumlah file, terakhir scan), tambah/hapus folder, pause/resume folder.
- Daftar file terdeteksi per file: nama, grup dugaan, ukuran, status
  (terdeteksi/hash/minimize/antre/upload %/selesai/ambigu/gagal/perlu akses),
  filter grup/status, cari nama, urut terbaru.
- Aksi per file: pause/resume, lewati (skip permanen tercatat), retry,
  lihat detail (hash, placeholder terkait, riwayat status).
- Log aktivitas app: scan/hash/upload/link/gagal dengan waktu, bisa
  diekspor untuk debug tanpa isi media/token.
- Prinsip: tidak ada upload diam-diam — setiap file yang naik wajib
  terlihat di daftar sebelum/saat upload; file di luar folder watch
  tidak pernah disentuh.

## 14. Revisi loop 2 Sol High (89/85)
- Durabilitas: fsync file chunk + fsync direktori sesi sebelum offset
  diakui; fsync direktori blob sebelum commit READY durabel. Offset
  otoritatif tunggal di DB sesi, HEAD/resume memakainya, PATCH offset
  tidak sama ditolak 409 tanpa menulis byte (tidak ada duplikasi).
  Uji power-loss simulasi di: chunk durabel sebelum offset tercatat,
  rename sebelum commit, commit READY sebelum fsync direktori.
- Signed URL: identitas peminta dicek saat penyajian terhadap izin grup
  link terkait (bukan hanya signature/penerbit), cache privat no-store
  untuk respons media, TTL 5 menit + invalidasi versi saat unlink/revoke.
- Multi-lampiran: auto-link hanya bila identitas lampiran tepercaya
  terikat pesan+urutan lampiran; ID pesan saja tanpa identitas lampiran
  => review. Sampel pilot wajib mencakup forward, impor parsial,
  multi-lampiran, hash sama lintas grup; minimum 100 kasus berlabel,
  0 salah auto-link, backlog tidak boleh dilonggarkan matching-nya.
- Kuota/GC: sesi aktif/resume/finalisasi dilindungi dari TTL GC (lease),
  reservasi dilepas teruji saat crash/batal/dedupe-hit.
- Watched files ditegakkan di worker, bukan hanya UI: entri daftar
  persisten dibuat sebelum byte pertama; worker cek ulang folder watch
  aktif + izin SAF + pause/skip saat mulai/resume tiap file; folder
  dihapus/izin dicabut => berhenti, status perlu akses. Pause/skip
  persisten melewati restart+rescan, terikat identitas file
  (URI+ukuran+mtime+hash) sehingga file terganti terdeteksi baru.
  Ekspor log disanitasi: nama/path di-hash/dipotong, tanpa token/isi.

## 15. Perbaikan temuan loop 3 (87) — belum direview ulang
- Byte durabel di luar offset DB: saat resume/finalisasi server truncate
  file sesi ke offset DB otoritatif sebelum menerima PATCH berikutnya;
  penulisan selalu pwrite pada offset eksplisit, bukan append. Urutan:
  pwrite chunk -> fsync file -> commit offset DB -> ack. READY mustahil
  sebelum fsync direktori blob (assert di kode+uji).
- Bukti ikatan file-lampiran: auto-link hanya bila server bisa verifikasi
  ikatan (ID lampiran tepercaya + hash original terdaftar dari sumber
  tepercaya/live ingest). ID valid dari app saja bukan bukti; tanpa
  ikatan terverifikasi server => review. Uji tukar dua file ID valid.
- Pause/skip/hapus folder saat upload aktif: chunk berjalan boleh selesai,
  tidak ada PATCH baru setelah perubahan terdeteksi (cek sebelum tiap
  chunk), teruji restart/rescan.
- Gate pilot anti semu: laporkan auto-link benar/salah, proporsi masuk
  review, backlog tersisa terpisah; bila manual-only nyatakan eksplisit
  + ukur kapasitas review sebelum tambah grup.
Status: loop review 3x (82/82/80 -> 89/85 -> 87), gate >=90 belum lolos,
implementasi DITAHAN sesuai instruksi maks 3 loop. Perlu izin loop ke-4.

## 16. Perbaikan temuan loop 4 (88)
- Ikatan payload-lampiran (P1, aturan normatif tunggal, menggantikan
  jalur kandidat tunggal §6): auto-link HANYA bila hash payload
  minimized sudah terikat ke lampiran oleh sumber tepercaya/live ingest,
  ATAU payload dihasilkan server dari original terverifikasi server.
  Hash original klaim HP + ID lampiran valid TIDAK cukup (payload bisa
  tertukar). Selain itu wajib review. Uji: payload tertukar dengan ID
  dan hash original sama-sama benar => tidak auto-link.
- Recovery rename (P1): persist intent finalisasi (sesi, scope token/
  grup, hash payload, panjang, tujuan blob) di DB sebelum rename.
  Recovery di bawah lock sesi yang dihormati GC: verifikasi blob tujuan
  (panjang+hash) lalu lanjutkan commit READY; blob yatim tanpa intent
  sah tidak memberi akses, dikarantina. Urutan durabilitas tunggal:
  pwrite->fsync file sesi->commit offset; intent->rename->fsync
  direktori blob+direktori sesi->commit READY. Status sesi terautentikasi
  bisa dipoll membedakan offset==ukuran vs READY; uji respons PATCH
  terakhir hilang + restart antara rename dan commit.
- Race kontrol (P2): generasi persisten per file/folder; perubahan
  pause/skip/hapus menaikkan generasi, izin mulai PATCH membawa generasi
  dan diserialkan dengan perubahan kontrol; hanya chunk yang sudah
  dimulai sebelum perubahan boleh selesai. Uji perubahan di antara cek
  dan kirim + restart/rescan.
- Gate pilot (P2, tunggal di sini menggantikan §9/§12.6/§15): jalur
  auto-link lulus hanya bila >=100 kasus berlabel dicoba auto-link,
  0 salah; nol percobaan = manual-only dinyatakan eksplisit. Backlog
  review diukur 7 hari setelah batch pilot selesai, <10% batch; kapasitas
  reviewer terukur >= laju masuk rata-rata 7 hari sebelum tambah grup.

## 17. Perbaikan temuan loop 5 (88)
- Recovery finalisasi lengkap (P1): koordinasi per hash (lock hash)
  melindungi publikasi+GC, bukan hanya lock sesi. Keadaan recovery:
  intent durabel + tujuan belum ada => verifikasi file sesi
  (panjang+hash) lalu ulangi publikasi rename; tujuan sudah ada
  (sesi lain se-hash) => verifikasi panjang+hash tujuan, pakai tanpa
  overwrite; file sesi+tujuan hilang => status perlu unggah ulang,
  bukan READY. Semua jalur recovery fsync direktori blob+sesi sebelum
  commit READY. Uji crash setelah intent sebelum rename; dua sesi
  se-hash bersamaan dengan GC.
- Titik mulai PATCH (P2): mulai = request diserahkan ke transport,
  diserialkan dengan perubahan kontrol; izin generasi saja belum mulai.
  Request masih antre saat pause/skip/hapus => dibatalkan. Setiap retry
  = PATCH baru wajib cek generasi lagi. Uji pause setelah izin terbit
  sebelum kirim + retry setelah restart.
- Gate pilot (P2): klausul §16 hanya menggantikan kriteria matching/
  review; budget HP terukur §4 + restore DB+blob teruji tetap syarat
  perluasan. Percobaan auto-link 1-99 = tidak lulus: tambah sampel
  sampai >=100 atau nonaktifkan auto-link + validasi manual-only
  (backlog <10% diukur 7 hari pasca-batch, kapasitas reviewer >= laju
  masuk rata-rata 7 hari).

## 18. Perbaikan temuan loop 6 (88)
- GC vs intent (P1): GC di bawah lock hash sama wajib baca ulang state
  persisten, lewati blob dengan intent finalisasi aktif atau referensi
  READY. Uji restart GC jalan sebelum recovery.
- Durabilitas shard (P1): sebelum commit READY fsync direktori tujuan,
  sesi, dan setiap direktori induk yang entri anaknya baru dibuat
  (shard ab/cd baru). Uji power-loss unggahan pertama shard baru,
  termasuk tepat setelah commit READY.
- Titik mulai kirim aktual (P2): serialkan perubahan kontrol dengan
  mulai pengiriman aktual di transport, bukan enqueue; request belum
  mulai dibatalkan; retry transparan klien HTTP dinonaktifkan, semua
  retry lewat cek generasi. Uji pause saat request tertahan antrean
  transport => tidak ada PATCH baru terkirim.
- Budget HP ambang lulus (P2): RAM/CPU/baterai §4 adalah ambang lulus
  HP kelas bawah, bukan metrik laporan; terlampaui => perluasan ditahan
  sampai perbaikan diuji ulang atau pengecualian Rizky eksplisit.
- Android+repo (Rizky 15:56): setelah gate, update prototipe Android
  ikut plan final (tus client, hash-first, minimize, WorkManager,
  Watched/Uploaded, review ambigu), repo publik
  zulcoding/wac-media-helper MIT, scan secret/data pribadi nol sebelum
  push, token placeholder saja, tidak publish app.
