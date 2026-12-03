package sinarmart.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Mewakili satu transaksi penjualan di kasir Toko Sinar Mart.
 */
public class Transaksi {
    public static final long BATAS_DISKON = 100_000L;
    public static final double PERSEN_DISKON = 0.05;

    public enum StatusKirim {
        MENUNGGU_KIRIM,
        TERKIRIM
    }

    // Counter berurutan per hari untuk format TRX-yyyymmdd-nnnn (Aturan 5)
    private static LocalDate tanggalCounter = LocalDate.now();
    private static int urutanHarian = 0;

    private final String kunciUnik; // Dibuat SEKALI saat transaksi dibuat (Idempotency Key)
    private final String nomorTransaksi;
    private final LocalDateTime tanggalWaktu;
    private final String kasir;
    private final Shift shift;
    private final List<DetailTransaksi> daftarDetail;

    private Pembayaran pembayaran;
    private long kembalian;
    private boolean lunas;
    private StatusKirim statusKirim;
    private boolean strukTercetak;

    public Transaksi(Shift shift) {
        if (shift == null || shift.isTerkunci()) {
            throw new IllegalStateException("Harap buka shift terlebih dahulu sebelum membuat transaksi.");
        }
        this.kunciUnik = UUID.randomUUID().toString();
        this.nomorTransaksi = buatNomorTransaksiBerikutnya();
        this.tanggalWaktu = LocalDateTime.now();
        this.shift = shift;
        this.kasir = shift.getNamaKasir();
        this.daftarDetail = new ArrayList<>();
        this.lunas = false;
        this.statusKirim = StatusKirim.MENUNGGU_KIRIM;
        this.strukTercetak = false;
    }

    /** Menyelaraskan counter awal dari database server saat aplikasi baru dijalankan. */
    public static synchronized void inisialisasiUrutanAwal(int nomorTerakhirHariIni) {
        tanggalCounter = LocalDate.now();
        urutanHarian = Math.max(0, nomorTerakhirHariIni);
    }

    private static synchronized String buatNomorTransaksiBerikutnya() {
        LocalDate hariIni = LocalDate.now();
        if (!hariIni.equals(tanggalCounter)) {
            tanggalCounter = hariIni;
            urutanHarian = 0;
        }
        urutanHarian++;
        String tgl = hariIni.format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        return String.format("TRX-%s-%04d", tgl, urutanHarian);
    }

    /** Memastikan transaksi belum lunas sebelum dimodifikasi (Aturan 6). */
    private void pastikanBelumLunas() {
        if (lunas) {
            throw new IllegalStateException(
                "Operasi ditolak (Aturan 6): Transaksi " + nomorTransaksi
                + " sudah lunas sehingga tidak boleh diubah atau dihapus. Koreksi hanya melalui retur."
            );
        }
    }

    /** Menambahkan barang ke keranjang dengan pemeriksaan stok (Aturan 2). */
    public void tambahBarang(Barang barang, int jumlah) {
        pastikanBelumLunas();
        if (barang == null) {
            throw new IllegalArgumentException("Pilih barang terlebih dahulu.");
        }
        if (jumlah <= 0) {
            throw new IllegalArgumentException("Jumlah barang harus lebih dari 0.");
        }

        // Cek apakah barang sudah ada di keranjang
        for (DetailTransaksi detail : daftarDetail) {
            if (detail.getBarang().getKode().equals(barang.getKode())) {
                int totalBaru = detail.getJumlah() + jumlah;
                if (!barang.cekStok(totalBaru)) {
                    throw new IllegalStateException(
                        "Stok tidak cukup (Aturan 2): '" + barang.getNama()
                        + "' tersisa " + barang.getStok() + ", total diminta " + totalBaru + "."
                    );
                }
                detail.setJumlah(totalBaru);
                return;
            }
        }

        if (!barang.cekStok(jumlah)) {
            throw new IllegalStateException(
                "Stok tidak cukup (Aturan 2): '" + barang.getNama()
                + "' tersisa " + barang.getStok() + ", diminta " + jumlah + "."
            );
        }
        daftarDetail.add(new DetailTransaksi(barang, jumlah));
    }

    /** Mengubah jumlah barang tertentu di keranjang. */
    public void ubahJumlahBarang(String kodeBarang, int jumlahBaru) {
        pastikanBelumLunas();
        for (DetailTransaksi detail : daftarDetail) {
            if (detail.getBarang().getKode().equals(kodeBarang)) {
                if (!detail.getBarang().cekStok(jumlahBaru)) {
                    throw new IllegalStateException(
                        "Stok tidak cukup (Aturan 2): '" + detail.getBarang().getNama()
                        + "' tersisa " + detail.getBarang().getStok() + "."
                    );
                }
                detail.setJumlah(jumlahBaru);
                return;
            }
        }
        throw new IllegalArgumentException("Barang tidak ditemukan di keranjang.");
    }

    /** Membatalkan/menghapus satu barang dari keranjang. */
    public void hapusBarang(String kodeBarang) {
        pastikanBelumLunas();
        boolean terhapus = daftarDetail.removeIf(d -> d.getBarang().getKode().equals(kodeBarang));
        if (!terhapus) {
            throw new IllegalArgumentException("Barang tidak ditemukan di keranjang.");
        }
    }

    /** Menolak penghapusan transaksi yang sudah lunas (Aturan 6). */
    public void hapusTransaksi() {
        pastikanBelumLunas();
        daftarDetail.clear();
    }

    /** Menghitung total seluruh subtotal item sebelum diskon. */
    public long hitungSubtotal() {
        long subtotal = 0;
        for (DetailTransaksi d : daftarDetail) {
            subtotal += d.hitungSubtotal();
        }
        return subtotal;
    }

    /**
     * Diskon 5% HANYA berlaku bila subtotal > Rp100.000 (Aturan 3).
     * Belanja tepat Rp100.000 mendapatkan diskon Rp0.
     */
    public long hitungDiskon() {
        long subtotal = hitungSubtotal();
        if (subtotal > BATAS_DISKON) {
            return Math.round(subtotal * PERSEN_DISKON);
        }
        return 0L;
    }

    /** Total akhir setelah dikurangi diskon. */
    public long hitungTotal() {
        return hitungSubtotal() - hitungDiskon();
    }

    /**
     * Melunasi transaksi:
     * 1. Memvalidasi keranjang tidak kosong dan transaksi belum lunas.
     * 2. Memvalidasi pembayaran lewat objek Pembayaran (polimorfisme).
     * 3. Memeriksa ulang & mengurangi stok tiap Barang.
     * 4. Mencatat ke Shift aktif dan mengunci transaksi sebagai lunas.
     */
    public void lunasi(Pembayaran pembayaran) {
        pastikanBelumLunas();
        if (daftarDetail.isEmpty()) {
            throw new IllegalStateException("Keranjang belanja masih kosong.");
        }
        if (pembayaran == null) {
            throw new IllegalArgumentException("Metode pembayaran belum dipilih.");
        }

        // Interaksi dengan Pembayaran: validasi & hitung kembalian
        pembayaran.validasi(this);
        long hitungKembali = pembayaran.hitungKembalian(this);

        // Interaksi dengan Barang: pastikan semua stok cukup sebelum mengurangi satu pun
        for (DetailTransaksi d : daftarDetail) {
            if (!d.getBarang().cekStok(d.getJumlah())) {
                throw new IllegalStateException(
                    "Stok tidak cukup saat pelunasan (Aturan 2): " + d.getBarang().getNama()
                );
            }
        }
        for (DetailTransaksi d : daftarDetail) {
            d.getBarang().kurangiStok(d.getJumlah());
        }

        this.pembayaran = pembayaran;
        this.kembalian = hitungKembali;
        this.lunas = true;

        // Interaksi dengan Shift
        this.shift.catatTransaksi(this);
    }

    public void tandaiTerkirim() {
        this.statusKirim = StatusKirim.TERKIRIM;
    }

    public void tandaiStrukTercetak() {
        this.strukTercetak = true;
    }

    // Getter
    public String getKunciUnik() { return kunciUnik; }
    public String getNomorTransaksi() { return nomorTransaksi; }
    public LocalDateTime getTanggalWaktu() { return tanggalWaktu; }
    public String getKasir() { return kasir; }
    public Shift getShift() { return shift; }
    public List<DetailTransaksi> getDaftarDetail() { return Collections.unmodifiableList(daftarDetail); }
    public Pembayaran getPembayaran() { return pembayaran; }
    public long getKembalian() { return kembalian; }
    public boolean isLunas() { return lunas; }
    public StatusKirim getStatusKirim() { return statusKirim; }
    public boolean isStrukTercetak() { return strukTercetak; }
}