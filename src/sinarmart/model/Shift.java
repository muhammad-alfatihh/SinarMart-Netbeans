package sinarmart.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Mengelola siklus shift kasir: buka shift, catat penjualan, tutup & kunci shift.
 */
public class Shift {
    // Menyimpan daftar kasir yang saat ini memiliki shift terbuka (Aturan 9)
    private static final Set<String> KASIR_SHIFT_AKTIF = new HashSet<>();

    private final String idShift;
    private final String namaKasir;
    private final long modalAwal;
    private final LocalDateTime waktuBuka;

    private LocalDateTime waktuTutup;
    private long totalTunai;
    private long totalQris;
    private long totalTransfer;
    private int jumlahTransaksi;
    private long uangFisik;
    private long selisih;
    private String catatan;
    private boolean terkunci;

    private Shift(String namaKasir, long modalAwal) {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        this.idShift = "SHF-" + timestamp + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        this.namaKasir = namaKasir.trim();
        this.modalAwal = modalAwal;
        this.waktuBuka = LocalDateTime.now();
        this.terkunci = false;
    }

    /** Membuka shift baru dan menolak jika kasir sama masih punya shift terbuka (Aturan 9). */
    public static Shift bukaShift(String namaKasir, long modalAwal) {
        if (namaKasir == null || namaKasir.trim().isEmpty()) {
            throw new IllegalArgumentException("Nama kasir wajib diisi.");
        }
        if (modalAwal < 0) {
            throw new IllegalArgumentException("Modal awal tidak boleh negatif.");
        }
        String kunciKasir = namaKasir.trim().toLowerCase();
        if (KASIR_SHIFT_AKTIF.contains(kunciKasir)) {
            throw new IllegalStateException(
                "Pembukaan shift ditolak (Aturan 9): Kasir '" + namaKasir.trim()
                + "' masih memiliki shift yang terbuka!"
            );
        }
        KASIR_SHIFT_AKTIF.add(kunciKasir);
        return new Shift(namaKasir, modalAwal);
    }

    /** Mencatat transaksi lunas ke dalam rekap shift aktif. */
    public void catatTransaksi(Transaksi transaksi) {
        if (terkunci) {
            throw new IllegalStateException("Shift sudah ditutup dan terkunci. Tidak dapat mencatat transaksi.");
        }
        if (!transaksi.isLunas()) {
            throw new IllegalStateException("Hanya transaksi lunas yang dapat dicatat ke shift.");
        }
        String metode = transaksi.getPembayaran().getMetode();
        long total = transaksi.hitungTotal();

        if ("Tunai".equalsIgnoreCase(metode)) {
            totalTunai += total;
        } else if ("QRIS".equalsIgnoreCase(metode)) {
            totalQris += total;
        } else {
            totalTransfer += total;
        }
        jumlahTransaksi++;
    }

    /** Menghitung uang tunai yang seharusnya ada di laci (Modal Awal + Penjualan Tunai). */
    public long hitungUangSeharusnya() {
        return modalAwal + totalTunai;
    }

    /** Menghitung selisih (Uang Fisik - Uang Seharusnya). Negatif = kurang, Positif = lebih. */
    public long hitungSelisih(long nominalUangFisik) {
        return nominalUangFisik - hitungUangSeharusnya();
    }

    /** Menutup dan mengunci shift agar tidak dapat diubah kembali (Proses P6). */
    public void tutupShift(long nominalUangFisik, String catatanSelisih) {
        if (terkunci) {
            throw new IllegalStateException("Shift ini sudah ditutup dan terkunci permanen.");
        }
        if (nominalUangFisik < 0) {
            throw new IllegalArgumentException("Uang fisik tidak boleh negatif.");
        }
        this.uangFisik = nominalUangFisik;
        this.selisih = hitungSelisih(nominalUangFisik);
        this.catatan = (catatanSelisih == null) ? "" : catatanSelisih.trim();
        this.waktuTutup = LocalDateTime.now();
        this.terkunci = true;
        KASIR_SHIFT_AKTIF.remove(this.namaKasir.toLowerCase());
    }

    /** Khusus untuk membersihkan state antar pengujian di Unit Test. */
    public static void resetShiftAktifUntukUji() {
        KASIR_SHIFT_AKTIF.clear();
    }

    // Getter
    public String getIdShift() { return idShift; }
    public String getNamaKasir() { return namaKasir; }
    public long getModalAwal() { return modalAwal; }
    public LocalDateTime getWaktuBuka() { return waktuBuka; }
    public LocalDateTime getWaktuTutup() { return waktuTutup; }
    public long getTotalTunai() { return totalTunai; }
    public long getTotalQris() { return totalQris; }
    public long getTotalTransfer() { return totalTransfer; }
    public int getJumlahTransaksi() { return jumlahTransaksi; }
    public long getUangFisik() { return uangFisik; }
    public long getSelisih() { return selisih; }
    public String getCatatan() { return catatan; }
    public boolean isTerkunci() { return terkunci; }
}