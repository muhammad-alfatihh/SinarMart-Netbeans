package sinarmart.model;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;

/**
 * Membentuk tampilan struk penjualan dan menyimpannya ke berkas .txt.
 */
public class Struk {
    private static final String GARIS = "----------------------------------";
    private final Transaksi transaksi;

    public Struk(Transaksi transaksi) {
        if (transaksi == null || !transaksi.isLunas()) {
            throw new IllegalStateException("Struk hanya dapat dibuat dari transaksi yang sudah lunas.");
        }
        this.transaksi = transaksi;
    }

    private static String formatAngka(long nilai) {
        DecimalFormatSymbols simbol = new DecimalFormatSymbols();
        simbol.setGroupingSeparator('.');
        DecimalFormat df = new DecimalFormat("#,##0", simbol);
        return df.format(nilai);
    }

    /** Menghasilkan isi struk sesuai format contoh soal Toko Sinar Mart. */
    public String buatTeksStruk() {
        StringBuilder sb = new StringBuilder();
        DateTimeFormatter fmtTgl = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

        sb.append("        TOKO SINAR MART\n");
        sb.append("   Jl. Mawar No. 12, Kota Contoh\n");
        sb.append(GARIS).append("\n");
        sb.append("No   : ").append(transaksi.getNomorTransaksi()).append("\n");
        sb.append("Tgl  : ").append(transaksi.getTanggalWaktu().format(fmtTgl)).append("\n");
        sb.append("Kasir: ").append(transaksi.getKasir()).append("\n");
        sb.append(GARIS).append("\n");

        for (DetailTransaksi d : transaksi.getDaftarDetail()) {
            String nama = d.getBarang().getNama();
            if (nama.length() > 15) {
                nama = nama.substring(0, 15);
            }
            String hargaSat = formatAngka(d.getHargaSatuanSaatTransaksi());
            String sub = formatAngka(d.hitungSubtotal());
            sb.append(String.format("%-15s %1d x %6s %7s\n", nama, d.getJumlah(), hargaSat, sub));
        }

        sb.append(GARIS).append("\n");
        sb.append(String.format("%-16s %17s\n", "Subtotal", formatAngka(transaksi.hitungSubtotal())));

        long diskon = transaksi.hitungDiskon();
        String teksDiskon = (diskon > 0) ? ("-" + formatAngka(diskon)) : "0";
        sb.append(String.format("%-16s %17s\n", "Diskon 5%", teksDiskon));

        sb.append(String.format("%-16s %17s\n", "TOTAL", formatAngka(transaksi.hitungTotal())));
        sb.append(String.format("%-16s %17s\n",
            transaksi.getPembayaran().getMetode(),
            formatAngka(transaksi.getPembayaran().getNominalBayar())));
        sb.append(String.format("%-16s %17s\n", "Kembali", formatAngka(transaksi.getKembalian())));
        sb.append(GARIS).append("\n");
        sb.append("  Terima kasih, selamat belanja\n");

        return sb.toString();
    }

    /**
     * Menyimpan struk ke berkas .txt.
     * Menandai strukTercetak pada Transaksi agar tidak tercetak ganda otomatis saat sinkronisasi ulang.
     */
    public Path simpanKeFileTxt(String folderTujuan) throws IOException {
        Path dir = Paths.get(folderTujuan);
        if (!Files.exists(dir)) {
            Files.createDirectories(dir);
        }
        String namaFile = "struk_" + transaksi.getNomorTransaksi() + ".txt";
        Path filePath = dir.resolve(namaFile);
        Files.write(filePath, buatTeksStruk().getBytes(StandardCharsets.UTF_8));
        transaksi.tandaiStrukTercetak();
        return filePath;
    }
}