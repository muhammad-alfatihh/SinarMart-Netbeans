package sinarmart.model;

/**
 * Mewakili satu baris barang di dalam keranjang/transaksi.
 */
public class DetailTransaksi {
    private final Barang barang;
    private final long hargaSatuanSaatTransaksi;
    private int jumlah;

    public DetailTransaksi(Barang barang, int jumlah) {
        if (barang == null) {
            throw new IllegalArgumentException("Objek barang tidak boleh null.");
        }
        if (jumlah <= 0) {
            throw new IllegalArgumentException("Jumlah barang harus minimal 1.");
        }
        this.barang = barang;
        this.hargaSatuanSaatTransaksi = barang.getHargaJual();
        this.jumlah = jumlah;
    }

    public long hitungSubtotal() {
        return hargaSatuanSaatTransaksi * jumlah;
    }

    public Barang getBarang() { return barang; }
    public long getHargaSatuanSaatTransaksi() { return hargaSatuanSaatTransaksi; }
    public int getJumlah() { return jumlah; }

    public void setJumlah(int jumlahBaru) {
        if (jumlahBaru <= 0) {
            throw new IllegalArgumentException("Jumlah barang harus minimal 1.");
        }
        this.jumlah = jumlahBaru;
    }
}