package sinarmart.model;

/**
 * Pembayaran tunai: menolak nominal kurang dari total (Aturan 4)
 * dan menghitung kembalian jika berlebih.
 */
public class Tunai extends Pembayaran {

    public Tunai(long nominalDiterima) {
        super("Tunai", nominalDiterima);
    }

    @Override
    public void validasi(Transaksi transaksi) {
        long total = transaksi.hitungTotal();
        if (nominalBayar < total) {
            throw new IllegalArgumentException(
                String.format(
                    "Pembayaran tunai ditolak (Aturan 4): uang diterima Rp%,d kurang dari total belanja Rp%,d.",
                    nominalBayar, total
                )
            );
        }
    }

    @Override
    public long hitungKembalian(Transaksi transaksi) {
        validasi(transaksi);
        return nominalBayar - transaksi.hitungTotal();
    }
}