/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package sinarmart.model;


/**
 *
 * @author muham
 */
public class Barang {
    private final String kode;
    private String nama;
    private String kategori;
    private String satuan;
    private long hargaBeli;
    private long hargaJual;
    private int stok;
    private int stokMinimum;
    private boolean aktif;

    public Barang(String kode, String nama, String kategori, String satuan,
                  long hargaBeli, long hargaJual, int stok, int stokMinimum, boolean aktif) {
        if (kode == null || kode.trim().isEmpty()) {
            throw new IllegalArgumentException("Kode barang tidak boleh kosong.");
        }
        if (hargaJual < hargaBeli) {
            throw new IllegalArgumentException(
                "Harga jual tidak boleh lebih rendah dari harga beli (Aturan 1)."
            );
        }
        if (stok < 0) {
            throw new IllegalArgumentException("Stok barang tidak boleh negatif.");
        }
        this.kode = kode.trim();
        this.nama = nama;
        this.kategori = kategori;
        this.satuan = satuan;
        this.hargaBeli = hargaBeli;
        this.hargaJual = hargaJual;
        this.stok = stok;
        this.stokMinimum = stokMinimum;
        this.aktif = aktif;
    }

    /** Memeriksa apakah stok mencukupi untuk jumlah yang diminta. */
    public boolean cekStok(int jumlah) {
        return aktif && jumlah > 0 && this.stok >= jumlah;
    }

    /** Mengurangi stok saat transaksi dilunasi (Aturan 2). */
    public void kurangiStok(int jumlah) {
        if (jumlah <= 0) {
            throw new IllegalArgumentException("Jumlah pengurangan stok harus lebih dari 0.");
        }
        if (!cekStok(jumlah)) {
            throw new IllegalStateException(
                "Stok barang '" + nama + "' tidak mencukupi! Tersedia: " + stok + ", diminta: " + jumlah
            );
        }
        this.stok -= jumlah;
    }

    /** Menambah stok (untuk penerimaan barang atau retur layak jual). */
    public void tambahStok(int jumlah) {
        if (jumlah <= 0) {
            throw new IllegalArgumentException("Jumlah penambahan stok harus lebih dari 0.");
        }
        this.stok += jumlah;
    }

    /** Mengecek apakah stok berada di bawah atau sama dengan batas minimum (Aturan 8). */
    public boolean stokMenipis() {
        return this.stok <= this.stokMinimum;
    }

    // Getter
    public String getKode() { return kode; }
    public String getNama() { return nama; }
    public String getKategori() { return kategori; }
    public String getSatuan() { return satuan; }
    public long getHargaBeli() { return hargaBeli; }
    public long getHargaJual() { return hargaJual; }
    public int getStok() { return stok; }
    public int getStokMinimum() { return stokMinimum; }
    public boolean isAktif() { return aktif; }

    public void setAktif(boolean aktif) { this.aktif = aktif; }
}