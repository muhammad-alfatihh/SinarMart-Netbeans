package sinarmart.service;

import sinarmart.model.DetailTransaksi;
import sinarmart.model.Transaksi;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Mengelola penyimpanan lokal (berkas JSON) dan antrean pengiriman transaksi ke LayananServer.
 */
public class AntreanKirim {
    private final Path lokasiFileJson;
    private final List<Transaksi> daftarTransaksiLokal = new ArrayList<>();

    public AntreanKirim(String pathFileJson) {
        this.lokasiFileJson = Paths.get(pathFileJson);
    }

    /** Menambahkan transaksi lunas ke antrean lokal dan langsung menyimpannya ke berkas JSON. */
    public void tambahTransaksi(Transaksi trx) throws IOException {
        if (trx == null || !trx.isLunas()) {
            throw new IllegalArgumentException("Transaksi harus berstatus lunas sebelum masuk antrean.");
        }
        daftarTransaksiLokal.add(trx);
        simpanKeJsonLokal();
    }

    /** Mengirim satu transaksi tertentu ke LayananServer. */
    public String kirimSatuTransaksi(Transaksi trx, LayananServer server) {
        if (trx.getStatusKirim() == Transaksi.StatusKirim.TERKIRIM) {
            return "[" + trx.getNomorTransaksi() + "] Sudah berstatus TERKIRIM.";
        }
        try {
            LayananServer.HasilKirim hasil = server.terimaTransaksi(trx);
            trx.tandaiTerkirim();
            simpanKeJsonLokal();

            if (hasil == LayananServer.HasilKirim.DUPLIKAT_DIABAIKAN) {
                return "[" + trx.getNomorTransaksi() + "] Kunci unik sudah ada di server -> Duplikat DICEGAH! Status lokal diperbarui ke TERKIRIM.";
            }
            return "[" + trx.getNomorTransaksi() + "] Berhasil dikirim & disimpan ke server -> TERKIRIM.";
        } catch (IOException ex) {
            try { simpanKeJsonLokal(); } catch (IOException ignored) {}
            return "[" + trx.getNomorTransaksi() + "] Tetap MENUNGGU_KIRIM (" + ex.getMessage() + ")";
        }
    }

    /** Mengirim seluruh transaksi berstatus MENUNGGU_KIRIM ke LayananServer. */
    public List<String> kirimSemuaAntrean(LayananServer server) {
        List<String> log = new ArrayList<>();
        int jumlahAntre = 0;

        for (Transaksi trx : daftarTransaksiLokal) {
            if (trx.getStatusKirim() == Transaksi.StatusKirim.MENUNGGU_KIRIM) {
                jumlahAntre++;
                log.add(kirimSatuTransaksi(trx, server));
            }
        }
        if (jumlahAntre == 0) {
            log.add("Tidak ada transaksi menunggu kirim. Semua antrean sudah sinkron.");
        }
        return log;
    }

    public List<Transaksi> getDaftarTransaksiLokal() {
        return Collections.unmodifiableList(daftarTransaksiLokal);
    }

    public int hitungMenungguKirim() {
        int count = 0;
        for (Transaksi t : daftarTransaksiLokal) {
            if (t.getStatusKirim() == Transaksi.StatusKirim.MENUNGGU_KIRIM) count++;
        }
        return count;
    }

    /** Menulis seluruh antrean lokal ke berkas JSON yang rapi tanpa library eksternal tambahan. */
    public void simpanKeJsonLokal() throws IOException {
        Path parent = lokasiFileJson.getParent();
        if (parent != null && !Files.exists(parent)) {
            Files.createDirectories(parent);
        }

        DateTimeFormatter fmt = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
        StringBuilder json = new StringBuilder();
        json.append("[\n");

        for (int i = 0; i < daftarTransaksiLokal.size(); i++) {
            Transaksi t = daftarTransaksiLokal.get(i);
            json.append("  {\n");
            json.append("    \"kunciUnik\": \"").append(escape(t.getKunciUnik())).append("\",\n");
            json.append("    \"nomorTransaksi\": \"").append(escape(t.getNomorTransaksi())).append("\",\n");
            json.append("    \"tanggalWaktu\": \"").append(t.getTanggalWaktu().format(fmt)).append("\",\n");
            json.append("    \"kasir\": \"").append(escape(t.getKasir())).append("\",\n");
            json.append("    \"subtotal\": ").append(t.hitungSubtotal()).append(",\n");
            json.append("    \"diskon\": ").append(t.hitungDiskon()).append(",\n");
            json.append("    \"total\": ").append(t.hitungTotal()).append(",\n");
            json.append("    \"metodeBayar\": \"").append(escape(t.getPembayaran().getMetode())).append("\",\n");
            json.append("    \"nominalBayar\": ").append(t.getPembayaran().getNominalBayar()).append(",\n");
            json.append("    \"kembalian\": ").append(t.getKembalian()).append(",\n");
            json.append("    \"statusKirim\": \"").append(t.getStatusKirim().name()).append("\",\n");
            json.append("    \"strukTercetak\": ").append(t.isStrukTercetak()).append(",\n");
            json.append("    \"items\": [\n");

            List<DetailTransaksi> details = t.getDaftarDetail();
            for (int j = 0; j < details.size(); j++) {
                DetailTransaksi d = details.get(j);
                json.append("      {\"kode\": \"").append(escape(d.getBarang().getKode()))
                    .append("\", \"nama\": \"").append(escape(d.getBarang().getNama()))
                    .append("\", \"harga\": ").append(d.getHargaSatuanSaatTransaksi())
                    .append(", \"jumlah\": ").append(d.getJumlah()).append("}");
                if (j < details.size() - 1) json.append(",");
                json.append("\n");
            }
            json.append("    ]\n");
            json.append("  }");
            if (i < daftarTransaksiLokal.size() - 1) json.append(",");
            json.append("\n");
        }
        json.append("]\n");

        Files.write(lokasiFileJson, json.toString().getBytes(StandardCharsets.UTF_8));
    }

    private String escape(String teks) {
        return teks == null ? "" : teks.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}