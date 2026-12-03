package sinarmart;

import org.junit.Before;
import org.junit.Test;
import sinarmart.model.*;
import sinarmart.service.AntreanKirim;
import sinarmart.service.LayananServer;

import java.io.IOException;
import static org.junit.Assert.*;

/**
 * 8 Unit Test otomatis untuk memverifikasi seluruh aturan bisnis & sinkronisasi Sinar Mart.
 */
public class PosSinarMartTest {

    private Shift shiftRina;
    private Barang beras;
    private Barang minyak;
    private Barang tehBotol;
    private Barang paket100rb;

    @Before
    public void setUp() {
        Shift.resetShiftAktifUntukUji();
        Transaksi.inisialisasiUrutanAwal(0);

        shiftRina = Shift.bukaShift("Rina", 200_000L);
        beras = new Barang("BRG001", "Beras 5 kg", "Sembako", "karung", 60_000, 68_000, 10, 2, true);
        minyak = new Barang("BRG002", "Minyak 1 L", "Sembako", "pouch", 15_000, 18_000, 10, 2, true);
        tehBotol = new Barang("BRG003", "Teh Botol", "Minuman", "botol", 3_500, 5_000, 10, 2, true);
        paket100rb = new Barang("BRG006", "Paket Sembako", "Sembako", "paket", 85_000, 100_000, 5, 1, true);
    }

    // 1. Uji Transaksi Bukti 1 (Diskon 5% > Rp100.000, Kembalian, dan Pengurangan Stok)
    @Test
    public void testPerhitunganBukti1DenganDiskon5Persen() {
        Transaksi trx = new Transaksi(shiftRina);
        trx.tambahBarang(beras, 1);    // 68.000
        trx.tambahBarang(minyak, 2);   // 36.000
        trx.tambahBarang(tehBotol, 3); // 15.000

        assertEquals(119_000L, trx.hitungSubtotal());
        assertEquals(5_950L, trx.hitungDiskon());
        assertEquals(113_050L, trx.hitungTotal());

        trx.lunasi(new Tunai(120_000L));
        assertEquals(6_950L, trx.getKembalian());
        assertEquals(9, beras.getStok());
        assertEquals(8, minyak.getStok());
        assertEquals(7, tehBotol.getStok());
    }

    // 2. Uji Kasus Batas: Belanja Tepat Rp100.000 TIDAK Mendapat Diskon (Aturan 3)
    @Test
    public void testBelanjaTepat100RibuTanpaDiskon() {
        Transaksi trx = new Transaksi(shiftRina);
        trx.tambahBarang(paket100rb, 1);

        assertEquals(100_000L, trx.hitungSubtotal());
        assertEquals(0L, trx.hitungDiskon());
        assertEquals(100_000L, trx.hitungTotal());
    }

    // 3. Uji Penolakan Stok Tidak Cukup (Aturan 2)
    @Test(expected = IllegalStateException.class)
    public void testTolakStokTidakCukup() {
        Transaksi trx = new Transaksi(shiftRina);
        trx.tambahBarang(beras, 99); // Stok hanya 10
    }

    // 4. Uji Penolakan Pembayaran Tunai Kurang (Aturan 4)
    @Test(expected = IllegalArgumentException.class)
    public void testTolakPembayaranTunaiKurang() {
        Transaksi trx = new Transaksi(shiftRina);
        trx.tambahBarang(beras, 1); // Total 68.000
        trx.lunasi(new Tunai(50_000L));
    }

    // 5. Uji Penolakan Pembukaan Shift Kedua oleh Kasir yang Sama (Aturan 9)
    @Test(expected = IllegalStateException.class)
    public void testTolakBukaShiftKeduaKasirSama() {
        // shiftRina sudah terbuka di @Before
        Shift.bukaShift("Rina", 150_000L);
    }

    // 6. Uji Penolakan Perubahan/Penghapusan Transaksi yang Sudah Lunas (Aturan 6)
    @Test(expected = IllegalStateException.class)
    public void testTolakUbahAtauHapusTransaksiLunas() {
        Transaksi trx = new Transaksi(shiftRina);
        trx.tambahBarang(tehBotol, 2);
        trx.lunasi(new Tunai(10_000L));
        trx.hapusTransaksi(); // Harus melempar IllegalStateException
    }

    // 7. Uji Nomor Transaksi Otomatis Berurutan TRX-yyyymmdd-nnnn (Aturan 5)
    @Test
    public void testNomorTransaksiBerurutan() {
        Transaksi t1 = new Transaksi(shiftRina);
        Transaksi t2 = new Transaksi(shiftRina);

        assertTrue(t1.getNomorTransaksi().endsWith("-0001"));
        assertTrue(t2.getNomorTransaksi().endsWith("-0002"));
        assertNotEquals(t1.getKunciUnik(), t2.getKunciUnik());
    }

    // 8. Uji Offline, Respons Hilang, dan Kirim Ulang Aman Tanpa Duplikat (Bukti 1-2)
    @Test
    public void testKirimUlangResponsHilangTidakGanda() throws IOException {
        LayananServer server = new LayananServer(false); // Mode memori untuk unit test cepat
        AntreanKirim antrean = new AntreanKirim("data/test_antrean.json");

        Transaksi trx = new Transaksi(shiftRina);
        trx.tambahBarang(beras, 1);
        trx.tambahBarang(minyak, 2);
        trx.tambahBarang(tehBotol, 3);
        trx.lunasi(new Tunai(120_000L));

        // Simulasikan Bukti 1: respons hilang tepat setelah server menyimpan
        server.setOnline(true);
        server.setSimulasiResponsHilang(true);

        antrean.tambahTransaksi(trx);
        antrean.kirimSatuTransaksi(trx, server);

        // Server sudah menerima 1 transaksi, namun kasir mengira gagal (MENUNGGU_KIRIM)
        assertEquals(1, server.getJumlahTransaksiTersimpanMemori());
        assertEquals(Transaksi.StatusKirim.MENUNGGU_KIRIM, trx.getStatusKirim());

        // Koneksi kembali normal, kasir kirim ulang antrean
        server.setOnline(true);
        server.setSimulasiResponsHilang(false);
        antrean.kirimSemuaAntrean(server);

        // Hasil: lokal TERKIRIM, server tetap HANYA 1 transaksi (tidak ganda!)
        assertEquals(Transaksi.StatusKirim.TERKIRIM, trx.getStatusKirim());
        assertEquals(1, server.getJumlahTransaksiTersimpanMemori());
    }
}