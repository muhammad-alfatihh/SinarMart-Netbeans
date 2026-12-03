package sinarmart.model;

/**
 * Pembayaran non-tunai (QRIS / Transfer Bank):
 * mensyaratkan konfirmasi bukti bayar dan kembalian selalu Rp0.
 */
public class NonTunai extends Pembayaran {
    private final boolean buktiTerkonfirmasi;

    public NonTunai(String jenisMetode, long totalBelanja, boolean buktiTerkonfirmasi) {
        super(jenisMetode, totalBelanja);
        if (!jenisMetode.equalsIgnoreCase("QRIS") && !jenisMetode.equalsIgnoreCase("Transfer Bank")) {
            throw new IllegalArgumentException("Metode non-tunai hanya mendukung QRIS atau Transfer Bank.");
        }
        this.buktiTerkonfirmasi = buktiTerkonfirmasi;
    }

    @Override
    public void validasi(Transaksi transaksi) {
        if (!buktiTerkonfirmasi) {
            throw new IllegalArgumentException(
                "Pembayaran " + metode + " ditolak: harap pastikan bukti pembayaran sudah dikonfirmasi lunas."
            );
        }
        if (nominalBayar != transaksi.hitungTotal()) {
            throw new IllegalArgumentException(
                "Nominal " + metode + " harus sesuai dengan total belanja."
            );
        }
    }

    @Override
    public long hitungKembalian(Transaksi transaksi) {
        validasi(transaksi);
        return 0;
    }

    public boolean isBuktiTerkonfirmasi() { return buktiTerkonfirmasi; }
}