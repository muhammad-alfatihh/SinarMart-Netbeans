package sinarmart.service;

import sinarmart.database.KoneksiDB;
import sinarmart.model.Barang;
import sinarmart.model.DetailTransaksi;
import sinarmart.model.Shift;
import sinarmart.model.Transaksi;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Simulasi layanan server pusat yang terhubung ke Laragon MySQL.
 * Mendukung mode Online/Offline, simulasi respons hilang, dan pencegahan duplikat via kunciUnik.
 */
public class LayananServer {

    public enum HasilKirim {
        BERHASIL_DISIMPAN,
        DUPLIKAT_DIABAIKAN
    }

    private final boolean gunakanDatabase;
    private boolean online = true;
    private boolean simulasiResponsHilang = false;

    // Penyimpanan memori (untuk mode unit test tanpa DB sekaligus cache cepat)
    private final Set<String> kunciDiterimaMemori = new HashSet<>();
    private final List<Transaksi> transaksiDiterimaMemori = new ArrayList<>();

    public LayananServer(boolean gunakanDatabase) {
        this.gunakanDatabase = gunakanDatabase;
    }

    public boolean isOnline() { return online; }
    public void setOnline(boolean online) { this.online = online; }

    public boolean isSimulasiResponsHilang() { return simulasiResponsHilang; }
    public void setSimulasiResponsHilang(boolean simulasiResponsHilang) {
        this.simulasiResponsHilang = simulasiResponsHilang;
    }

    /**
     * Menerima kiriman transaksi dari AntreanKirim secara idempoten.
     * Jika kunciUnik sudah ada, server mengabaikan insert baru sehingga tidak terjadi pencatatan ganda.
     */
    public HasilKirim terimaTransaksi(Transaksi trx) throws IOException {
        if (!online) {
            throw new IOException("Gagal terhubung ke server: status jaringan OFFLINE.");
        }
        if (trx == null || !trx.isLunas()) {
            throw new IllegalArgumentException("Hanya transaksi lunas yang boleh dikirim ke server.");
        }

        // Cek apakah kunci unik sudah pernah diterima sebelumnya
        if (sudahPernahDiterima(trx.getKunciUnik())) {
            if (simulasiResponsHilang) {
                throw new IOException("Respons server hilang (timeout) saat konfirmasi ulang.");
            }
            return HasilKirim.DUPLIKAT_DIABAIKAN;
        }

        // Simpan transaksi baru
        if (gunakanDatabase) {
            simpanKeDatabaseMySQL(trx);
        }
        kunciDiterimaMemori.add(trx.getKunciUnik());
        transaksiDiterimaMemori.add(trx);

        // Simulasi kejadian Bukti 1-2: data SUDAH tersimpan di server,
        // tetapi koneksi terputus sebelum balasan (ACK) sampai ke komputer kasir!
        if (simulasiResponsHilang) {
            this.online = false;
            throw new IOException(
                "Simulasi Respons Hilang (Bukti 1-2): Data sudah masuk server, tetapi koneksi terputus sebelum respons diterima kasir!"
            );
        }

        return HasilKirim.BERHASIL_DISIMPAN;
    }

    private boolean sudahPernahDiterima(String kunciUnik) throws IOException {
        if (kunciDiterimaMemori.contains(kunciUnik)) {
            return true;
        }
        if (!gunakanDatabase) {
            return false;
        }
        String sql = "SELECT 1 FROM transaksi_server WHERE kunci_unik = ? LIMIT 1";
        try (Connection conn = KoneksiDB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, kunciUnik);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new IOException("Gagal memeriksa kunci unik di database MySQL: " + e.getMessage(), e);
        }
    }

    private void simpanKeDatabaseMySQL(Transaksi trx) throws IOException {
        String sqlHeader = "INSERT INTO transaksi_server "
                + "(kunci_unik, nomor_transaksi, tanggal_waktu, kasir, id_shift, subtotal, diskon, total, metode_bayar, nominal_bayar, kembalian) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        String sqlDetail = "INSERT INTO detail_transaksi_server "
                + "(kunci_unik_transaksi, kode_barang, nama_barang, harga_satuan, jumlah, subtotal) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        String sqlUpdateStok = "UPDATE barang SET stok = GREATEST(0, stok - ?) WHERE kode = ?";

        try (Connection conn = KoneksiDB.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement(sqlHeader)) {
                    ps.setString(1, trx.getKunciUnik());
                    ps.setString(2, trx.getNomorTransaksi());
                    ps.setTimestamp(3, Timestamp.valueOf(trx.getTanggalWaktu()));
                    ps.setString(4, trx.getKasir());
                    ps.setString(5, trx.getShift().getIdShift());
                    ps.setLong(6, trx.hitungSubtotal());
                    ps.setLong(7, trx.hitungDiskon());
                    ps.setLong(8, trx.hitungTotal());
                    ps.setString(9, trx.getPembayaran().getMetode());
                    ps.setLong(10, trx.getPembayaran().getNominalBayar());
                    ps.setLong(11, trx.getKembalian());
                    ps.executeUpdate();
                }

                try (PreparedStatement psDetail = conn.prepareStatement(sqlDetail);
                     PreparedStatement psStok = conn.prepareStatement(sqlUpdateStok)) {
                    for (DetailTransaksi d : trx.getDaftarDetail()) {
                        psDetail.setString(1, trx.getKunciUnik());
                        psDetail.setString(2, d.getBarang().getKode());
                        psDetail.setString(3, d.getBarang().getNama());
                        psDetail.setLong(4, d.getHargaSatuanSaatTransaksi());
                        psDetail.setInt(5, d.getJumlah());
                        psDetail.setLong(6, d.hitungSubtotal());
                        psDetail.addBatch();

                        psStok.setInt(1, d.getJumlah());
                        psStok.setString(2, d.getBarang().getKode());
                        psStok.addBatch();
                    }
                    psDetail.executeBatch();
                    psStok.executeBatch();
                }

                conn.commit();
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        } catch (SQLException e) {
            throw new IOException("Gagal menyimpan transaksi ke MySQL Laragon: " + e.getMessage(), e);
        }
    }

    /** Memuat daftar barang aktif dari database MySQL Laragon. */
    public List<Barang> muatSemuaBarangDariDB() throws SQLException {
        List<Barang> hasil = new ArrayList<>();
        String sql = "SELECT kode, nama, kategori, satuan, harga_beli, harga_jual, stok, stok_minimum, aktif "
                   + "FROM barang WHERE aktif = 1 ORDER BY kode ASC";
        try (Connection conn = KoneksiDB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                hasil.add(new Barang(
                    rs.getString("kode"),
                    rs.getString("nama"),
                    rs.getString("kategori"),
                    rs.getString("satuan"),
                    rs.getLong("harga_beli"),
                    rs.getLong("harga_jual"),
                    rs.getInt("stok"),
                    rs.getInt("stok_minimum"),
                    rs.getInt("aktif") == 1
                ));
            }
        }
        return hasil;
    }

    /** Membaca nomor urut transaksi terakhir hari ini dari MySQL agar nomor tetap berurutan. */
    public int ambilUrutanTerakhirHariIni() {
        if (!gunakanDatabase) return 0;
        String prefix = "TRX-" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-";
        String sql = "SELECT MAX(nomor_transaksi) FROM transaksi_server WHERE nomor_transaksi LIKE ?";
        try (Connection conn = KoneksiDB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, prefix + "%");
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getString(1) != null) {
                    String maxNo = rs.getString(1);
                    String bagianAngka = maxNo.substring(maxNo.lastIndexOf('-') + 1);
                    return Integer.parseInt(bagianAngka);
                }
            }
        } catch (Exception ignored) {
            // Jika offline saat startup, mulai dari 0
        }
        return 0;
    }

    /** Menyimpan rekap tutup shift ke tabel shift_kasir MySQL. */
    public void simpanRekapShiftKeDB(Shift shift) throws SQLException {
        if (!gunakanDatabase || !online) return;
        String sql = "INSERT INTO shift_kasir "
                + "(id_shift, nama_kasir, modal_awal, waktu_buka, waktu_tutup, total_tunai, total_qris, total_transfer, jumlah_transaksi, uang_fisik, selisih, catatan, terkunci) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE waktu_tutup=VALUES(waktu_tutup), total_tunai=VALUES(total_tunai), "
                + "total_qris=VALUES(total_qris), total_transfer=VALUES(total_transfer), "
                + "jumlah_transaksi=VALUES(jumlah_transaksi), uang_fisik=VALUES(uang_fisik), "
                + "selisih=VALUES(selisih), catatan=VALUES(catatan), terkunci=VALUES(terkunci)";
        try (Connection conn = KoneksiDB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, shift.getIdShift());
            ps.setString(2, shift.getNamaKasir());
            ps.setLong(3, shift.getModalAwal());
            ps.setTimestamp(4, Timestamp.valueOf(shift.getWaktuBuka()));
            ps.setTimestamp(5, shift.getWaktuTutup() != null ? Timestamp.valueOf(shift.getWaktuTutup()) : null);
            ps.setLong(6, shift.getTotalTunai());
            ps.setLong(7, shift.getTotalQris());
            ps.setLong(8, shift.getTotalTransfer());
            ps.setInt(9, shift.getJumlahTransaksi());
            ps.setLong(10, shift.getUangFisik());
            ps.setLong(11, shift.getSelisih());
            ps.setString(12, shift.getCatatan());
            ps.setInt(13, shift.isTerkunci() ? 1 : 0);
            ps.executeUpdate();
        }
    }

    /** Mengambil semua transaksi tersimpan di server MySQL untuk ditampilkan di Tab Data Server. */
    public List<Object[]> ambilDaftarTransaksiServer() throws SQLException {
        List<Object[]> rows = new ArrayList<>();
        String sql = "SELECT nomor_transaksi, kunci_unik, tanggal_waktu, kasir, subtotal, diskon, total, metode_bayar "
                   + "FROM transaksi_server ORDER BY id DESC";
        try (Connection conn = KoneksiDB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                rows.add(new Object[]{
                    rs.getString("nomor_transaksi"),
                    rs.getString("kunci_unik"),
                    rs.getTimestamp("tanggal_waktu").toString(),
                    rs.getString("kasir"),
                    rs.getLong("subtotal"),
                    rs.getLong("diskon"),
                    rs.getLong("total"),
                    rs.getString("metode_bayar")
                });
            }
        }
        return rows;
    }

    /** Digunakan pada Unit Test untuk memverifikasi jumlah transaksi unik di server. */
    public int getJumlahTransaksiTersimpanMemori() {
        return transaksiDiterimaMemori.size();
    }
}