package sinarmart.model;

/**
 * Kelas induk abstrak untuk metode pembayaran.
 */

public abstract class Pembayaran {
    protected final String metode;
    protected final long nominalBayar;

    public Pembayaran(String metode, long nominalBayar) {
        if (nominalBayar < 0) {
            throw new IllegalArgumentException("Nominal pembayaran tidak boleh negatif.");
        }
        this.metode = metode;
        this.nominalBayar = nominalBayar;
    }

    /** Memvalidasi apakah pembayaran sah terhadap total transaksi. */
    public abstract void validasi(Transaksi transaksi);

    /** Menghitung uang kembalian. */
    public abstract long hitungKembalian(Transaksi transaksi);

    public String getMetode() { return metode; }
    public long getNominalBayar() { return nominalBayar; }
}