package sinarmart.ui;

import sinarmart.model.*;
import sinarmart.service.AntreanKirim;
import sinarmart.service.LayananServer;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.nio.file.Path;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Antarmuka Grafis (GUI) Kasir Toko Sinar Mart.
 * Prinsip desain: GUI hanya memanggil method objek, bebas dari logika bisnis.
 **/
public class KasirFrame extends JFrame {

    private final LayananServer layananServer;
    private final AntreanKirim antreanKirim;
    private final List<Barang> katalogBarang = new ArrayList<>();

    private Shift shiftAktif;
    private Transaksi transaksiAktif;
    private Transaksi transaksiTerakhirLunas;

    // Header
    private JLabel lblInfoShift;
    private JLabel lblStatusKoneksi;
    private JButton btnToggleKoneksi;
    private JCheckBox chkSimulasiResponsHilang;

    // Tab 1: Buka Shift
    private JTextField txtNamaKasir;
    private JTextField txtModalAwal;
    private JTextArea txtInfoBukaShift;

    // Tab 2: Transaksi
    private JTextField txtCariBarang;
    private JTable tblBarang;
    private DefaultTableModel modelBarang;
    private JSpinner spnJumlah;

    private JTable tblKeranjang;
    private DefaultTableModel modelKeranjang;
    private JLabel lblNoTransaksi;
    private JLabel lblSubtotal;
    private JLabel lblDiskon;
    private JLabel lblTotal;

    private JComboBox<String> cmbMetodeBayar;
    private JTextField txtNominalBayar;
    private JCheckBox chkKonfirmasiNonTunai;
    private JLabel lblKembalian;
    private JButton btnCetakStruk;

    // Tab 3: Riwayat Lokal & Antrean
    private JTable tblRiwayatLokal;
    private DefaultTableModel modelRiwayatLokal;
    private JTextArea txtLogSinkronisasi;

    // Tab 4: Data Server MySQL
    private JTable tblDataServer;
    private DefaultTableModel modelDataServer;

    // Tab 5: Tutup Shift
    private JLabel lblRekapKasir, lblRekapModal, lblRekapJmlTrx;
    private JLabel lblRekapTunai, lblRekapQris, lblRekapTransfer, lblRekapSeharusnya;
    private JTextField txtUangFisik;
    private JLabel lblSelisihKas;
    private JTextField txtCatatanSelisih;
    private JButton btnKunciTutupShift;

    private JTabbedPane tabbedPane;

    public KasirFrame() {
        super("Aplikasi Kasir (POS) - Toko Sinar Mart");
        this.layananServer = new LayananServer(true);
        this.antreanKirim = new AntreanKirim("data/antrean_lokal.json");

        inisialisasiDataAwal();
        bangunAntarmuka();
        perbaruiIndikatorKoneksi();
        muatTabelBarang("");
        muatTabelDataServer();

        setSize(1180, 740);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
    }

    private void inisialisasiDataAwal() {
        try {
            katalogBarang.clear();
            katalogBarang.addAll(layananServer.muatSemuaBarangDariDB());
            int urutanTerakhir = layananServer.ambilUrutanTerakhirHariIni();
            Transaksi.inisialisasiUrutanAwal(urutanTerakhir);
        } catch (Exception ex) {
            // Fallback jika saat pertama kali buka Laragon belum aktif
            layananServer.setOnline(false);
            katalogBarang.add(new Barang("BRG001", "Beras 5 kg", "Sembako", "karung", 60000, 68000, 20, 5, true));
            katalogBarang.add(new Barang("BRG002", "Minyak 1 L", "Sembako", "pouch", 15000, 18000, 30, 8, true));
            katalogBarang.add(new Barang("BRG003", "Teh Botol", "Minuman", "botol", 3500, 5000, 50, 10, true));
            katalogBarang.add(new Barang("BRG006", "Paket Sembako A", "Sembako", "paket", 85000, 100000, 10, 3, true));
            JOptionPane.showMessageDialog(this,
                "MySQL Laragon tidak terdeteksi. Aplikasi berjalan pada mode OFFLINE dengan data contoh.\nDetail: " + ex.getMessage(),
                "Peringatan Koneksi Database", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void bangunAntarmuka() {
        setLayout(new BorderLayout(8, 8));

        // === PANEL HEADER ===
        JPanel panelHeader = new JPanel(new BorderLayout(10, 5));
        panelHeader.setBorder(new EmptyBorder(10, 14, 10, 14));
        panelHeader.setBackground(new Color(180, 28, 28));

        JPanel panelJudul = new JPanel(new GridLayout(2, 1));
        panelJudul.setOpaque(false);
        JLabel lblJudul = new JLabel("TOKO SINAR MART — POINT OF SALE (POS)");
        lblJudul.setFont(new Font("SansSerif", Font.BOLD, 18));
        lblJudul.setForeground(Color.WHITE);
        lblInfoShift = new JLabel("Status Shift: Belum ada shift terbuka");
        lblInfoShift.setForeground(new Color(255, 235, 235));
        panelJudul.add(lblJudul);
        panelJudul.add(lblInfoShift);

        JPanel panelJaringan = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        panelJaringan.setOpaque(false);
        lblStatusKoneksi = new JLabel("  ● ONLINE  ");
        lblStatusKoneksi.setOpaque(true);
        lblStatusKoneksi.setFont(new Font("SansSerif", Font.BOLD, 13));
        lblStatusKoneksi.setBorder(new EmptyBorder(4, 10, 4, 10));

        btnToggleKoneksi = new JButton("Putus Koneksi (Offline)");
        btnToggleKoneksi.addActionListener(e -> aksiToggleKoneksi());

        chkSimulasiResponsHilang = new JCheckBox("Simulasi Respons Hilang (Bukti 1-2)");
        chkSimulasiResponsHilang.setOpaque(false);
        chkSimulasiResponsHilang.setForeground(Color.WHITE);
        chkSimulasiResponsHilang.addActionListener(e ->
            layananServer.setSimulasiResponsHilang(chkSimulasiResponsHilang.isSelected())
        );

        panelJaringan.add(chkSimulasiResponsHilang);
        panelJaringan.add(lblStatusKoneksi);
        panelJaringan.add(btnToggleKoneksi);

        panelHeader.add(panelJudul, BorderLayout.WEST);
        panelHeader.add(panelJaringan, BorderLayout.EAST);
        add(panelHeader, BorderLayout.NORTH);

        // === TABBED PANE ===
        tabbedPane = new JTabbedPane();
        tabbedPane.addTab("1. Buka Shift", buatPanelBukaShift());
        tabbedPane.addTab("2. Transaksi Kasir", buatPanelTransaksi());
        tabbedPane.addTab("3. Riwayat Lokal & Antrean", buatPanelRiwayatLokal());
        tabbedPane.addTab("4. Data Server (MySQL)", buatPanelDataServer());
        tabbedPane.addTab("5. Tutup Shift", buatPanelTutupShift());

        tabbedPane.addChangeListener(e -> {
            int idx = tabbedPane.getSelectedIndex();
            if (idx == 2) muatTabelRiwayatLokal();
            if (idx == 3) muatTabelDataServer();
            if (idx == 4) perbaruiRekapTutupShift();
        });

        add(tabbedPane, BorderLayout.CENTER);
    }

    // ==================== TAB 1: BUKA SHIFT ====================
    private JPanel buatPanelBukaShift() {
        JPanel panel = new JPanel(new BorderLayout(12, 12));
        panel.setBorder(new EmptyBorder(20, 20, 20, 20));

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(new TitledBorder("Pembukaan Shift Kasir"));
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(8, 8, 8, 8);
        g.fill = GridBagConstraints.HORIZONTAL;

        txtNamaKasir = new JTextField("Rina", 22);
        txtModalAwal = new JTextField("200000", 22);
        JButton btnBukaShift = new JButton("Buka Shift Kasir");
        btnBukaShift.addActionListener(e -> aksiBukaShift());

        g.gridx = 0; g.gridy = 0; form.add(new JLabel("Nama Kasir:"), g);
        g.gridx = 1; form.add(txtNamaKasir, g);
        g.gridx = 0; g.gridy = 1; form.add(new JLabel("Modal Awal Laci (Rp):"), g);
        g.gridx = 1; form.add(txtModalAwal, g);
        g.gridx = 1; g.gridy = 2; form.add(btnBukaShift, g);

        txtInfoBukaShift = new JTextArea(8, 40);
        txtInfoBukaShift.setEditable(false);
        txtInfoBukaShift.setBorder(new TitledBorder("Catatan Shift"));
        txtInfoBukaShift.setText("Silakan isi nama kasir dan modal awal, lalu klik 'Buka Shift Kasir'.\n"
                + "Catatan Pengujian Aturan 9: Coba klik 'Buka Shift Kasir' dua kali untuk kasir yang sama.");

        panel.add(form, BorderLayout.NORTH);
        panel.add(new JScrollPane(txtInfoBukaShift), BorderLayout.CENTER);
        return panel;
    }

    // ==================== TAB 2: TRANSAKSI KASIR ====================
    private JPanel buatPanelTransaksi() {
        JPanel panel = new JPanel(new GridLayout(1, 2, 12, 12));
        panel.setBorder(new EmptyBorder(10, 10, 10, 10));

        // --- SISI KIRI: KATALOG BARANG ---
        JPanel panelKiri = new JPanel(new BorderLayout(8, 8));
        panelKiri.setBorder(new TitledBorder("Katalog Barang"));

        JPanel panelCari = new JPanel(new BorderLayout(6, 6));
        txtCariBarang = new JTextField();
        JButton btnCari = new JButton("Cari");
        btnCari.addActionListener(e -> muatTabelBarang(txtCariBarang.getText()));
        txtCariBarang.addActionListener(e -> muatTabelBarang(txtCariBarang.getText()));
        panelCari.add(new JLabel("Cari Kode/Nama: "), BorderLayout.WEST);
        panelCari.add(txtCariBarang, BorderLayout.CENTER);
        panelCari.add(btnCari, BorderLayout.EAST);

        modelBarang = new DefaultTableModel(
            new Object[]{"Kode", "Nama Barang", "Harga Jual", "Stok", "Status"}, 0
        ) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tblBarang = new JTable(modelBarang);
        tblBarang.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JPanel panelTambah = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        spnJumlah = new JSpinner(new SpinnerNumberModel(1, 1, 999, 1));
        JButton btnTambahKeranjang = new JButton("+ Tambah ke Keranjang");
        btnTambahKeranjang.addActionListener(e -> aksiTambahBarangKeKeranjang());
        panelTambah.add(new JLabel("Jumlah:"));
        panelTambah.add(spnJumlah);
        panelTambah.add(btnTambahKeranjang);

        panelKiri.add(panelCari, BorderLayout.NORTH);
        panelKiri.add(new JScrollPane(tblBarang), BorderLayout.CENTER);
        panelKiri.add(panelTambah, BorderLayout.SOUTH);

        // --- SISI KANAN: KERANJANG, RINGKASAN, PEMBAYARAN ---
        JPanel panelKanan = new JPanel(new BorderLayout(8, 8));

        // Keranjang
        JPanel panelKeranjang = new JPanel(new BorderLayout(6, 6));
        panelKeranjang.setBorder(new TitledBorder("Keranjang Belanja"));
        lblNoTransaksi = new JLabel("No. Transaksi: (Belum ada transaksi aktif)");
        lblNoTransaksi.setFont(new Font("SansSerif", Font.BOLD, 13));

        modelKeranjang = new DefaultTableModel(
            new Object[]{"Kode", "Nama Barang", "Harga", "Qty", "Subtotal"}, 0
        ) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tblKeranjang = new JTable(modelKeranjang);

        JPanel panelAksiKeranjang = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        JButton btnUbahQty = new JButton("Ubah Jumlah");
        JButton btnHapusItem = new JButton("Batalkan 1 Barang");
        JButton btnTrxBaru = new JButton("Transaksi Baru");
        btnUbahQty.addActionListener(e -> aksiUbahJumlahItem());
        btnHapusItem.addActionListener(e -> aksiBatalkanSatuItem());
        btnTrxBaru.addActionListener(e -> mulaiTransaksiBaru());
        panelAksiKeranjang.add(btnUbahQty);
        panelAksiKeranjang.add(btnHapusItem);
        panelAksiKeranjang.add(btnTrxBaru);

        panelKeranjang.add(lblNoTransaksi, BorderLayout.NORTH);
        panelKeranjang.add(new JScrollPane(tblKeranjang), BorderLayout.CENTER);
        panelKeranjang.add(panelAksiKeranjang, BorderLayout.SOUTH);

        // Ringkasan & Pembayaran
        JPanel panelBawahKanan = new JPanel(new BorderLayout(6, 6));

        JPanel panelRingkasan = new JPanel(new GridLayout(3, 2, 4, 4));
        panelRingkasan.setBorder(new TitledBorder("Ringkasan Belanja"));
        lblSubtotal = new JLabel("Rp 0", SwingConstants.RIGHT);
        lblDiskon = new JLabel("Rp 0", SwingConstants.RIGHT);
        lblTotal = new JLabel("Rp 0", SwingConstants.RIGHT);
        lblTotal.setFont(new Font("SansSerif", Font.BOLD, 16));
        lblTotal.setForeground(new Color(180, 28, 28));

        panelRingkasan.add(new JLabel("Subtotal:"));
        panelRingkasan.add(lblSubtotal);
        panelRingkasan.add(new JLabel("Diskon 5% (Belanja > Rp100.000):"));
        panelRingkasan.add(lblDiskon);
        panelRingkasan.add(new JLabel("TOTAL BAYAR:"));
        panelRingkasan.add(lblTotal);

        JPanel panelBayar = new JPanel(new GridBagLayout());
        panelBayar.setBorder(new TitledBorder("Pembayaran"));
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 6, 4, 6);
        g.fill = GridBagConstraints.HORIZONTAL;

        cmbMetodeBayar = new JComboBox<>(new String[]{"Tunai", "QRIS", "Transfer Bank"});
        txtNominalBayar = new JTextField(14);
        chkKonfirmasiNonTunai = new JCheckBox("Bukti QRIS/Transfer sudah lunas");
        chkKonfirmasiNonTunai.setEnabled(false);
        lblKembalian = new JLabel("Rp 0");
        lblKembalian.setFont(new Font("SansSerif", Font.BOLD, 14));

        cmbMetodeBayar.addActionListener(e -> {
            boolean isTunai = "Tunai".equals(cmbMetodeBayar.getSelectedItem());
            txtNominalBayar.setEnabled(isTunai);
            chkKonfirmasiNonTunai.setEnabled(!isTunai);
            if (!isTunai && transaksiAktif != null) {
                txtNominalBayar.setText(String.valueOf(transaksiAktif.hitungTotal()));
            }
        });

        JButton btnBayar = new JButton("Bayar & Lunasi");
        btnBayar.setBackground(new Color(34, 139, 34));
        btnBayar.setForeground(Color.WHITE);
        btnBayar.addActionListener(e -> aksiProsesPembayaran());

        btnCetakStruk = new JButton("Pratinjau & Simpan Struk (.txt)");
        btnCetakStruk.setEnabled(false);
        btnCetakStruk.addActionListener(e -> aksiTampilkanDanSimpanStruk(transaksiTerakhirLunas, false));

        g.gridx = 0; g.gridy = 0; panelBayar.add(new JLabel("Metode:"), g);
        g.gridx = 1; panelBayar.add(cmbMetodeBayar, g);
        g.gridx = 0; g.gridy = 1; panelBayar.add(new JLabel("Nominal Bayar (Rp):"), g);
        g.gridx = 1; panelBayar.add(txtNominalBayar, g);
        g.gridx = 1; g.gridy = 2; panelBayar.add(chkKonfirmasiNonTunai, g);
        g.gridx = 0; g.gridy = 3; panelBayar.add(new JLabel("Kembalian:"), g);
        g.gridx = 1; panelBayar.add(lblKembalian, g);
        g.gridx = 0; g.gridy = 4; panelBayar.add(btnBayar, g);
        g.gridx = 1; panelBayar.add(btnCetakStruk, g);

        panelBawahKanan.add(panelRingkasan, BorderLayout.NORTH);
        panelBawahKanan.add(panelBayar, BorderLayout.CENTER);

        panelKanan.add(panelKeranjang, BorderLayout.CENTER);
        panelKanan.add(panelBawahKanan, BorderLayout.SOUTH);

        panel.add(panelKiri);
        panel.add(panelKanan);
        return panel;
    }

    // ==================== TAB 3: RIWAYAT LOKAL & ANTREAN ====================
    private JPanel buatPanelRiwayatLokal() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(new EmptyBorder(10, 10, 10, 10));

        modelRiwayatLokal = new DefaultTableModel(
            new Object[]{"No. Transaksi", "Kunci Unik (UUID)", "Waktu", "Subtotal", "Diskon", "Total", "Metode", "Status Kirim", "Struk"}, 0
        ) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tblRiwayatLokal = new JTable(modelRiwayatLokal);

        JPanel panelTombol = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        JButton btnKirimUlang = new JButton("Kirim Ulang Antrean ke Server");
        JButton btnUjiHapusLunas = new JButton("Uji Ubah/Hapus Transaksi Lunas (Aturan 6)");
        JButton btnLihatStruk = new JButton("Lihat Pratinjau Struk");

        btnKirimUlang.addActionListener(e -> aksiKirimUlangAntrean());
        btnUjiHapusLunas.addActionListener(e -> aksiUjiModifikasiTransaksiLunas());
        btnLihatStruk.addActionListener(e -> {
            int row = tblRiwayatLokal.getSelectedRow();
            if (row < 0) {
                tampilkanError("Pilih salah satu transaksi pada tabel terlebih dahulu.");
                return;
            }
            Transaksi trx = antreanKirim.getDaftarTransaksiLokal().get(row);
            aksiTampilkanDanSimpanStruk(trx, true);
        });

        panelTombol.add(btnKirimUlang);
        panelTombol.add(btnUjiHapusLunas);
        panelTombol.add(btnLihatStruk);

        txtLogSinkronisasi = new JTextArea(7, 40);
        txtLogSinkronisasi.setEditable(false);
        txtLogSinkronisasi.setBorder(new TitledBorder("Log Sinkronisasi Offline-to-Online"));

        panel.add(panelTombol, BorderLayout.NORTH);
        panel.add(new JScrollPane(tblRiwayatLokal), BorderLayout.CENTER);
        panel.add(new JScrollPane(txtLogSinkronisasi), BorderLayout.SOUTH);
        return panel;
    }

    // ==================== TAB 4: DATA SERVER (MYSQL) ====================
    private JPanel buatPanelDataServer() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(new EmptyBorder(10, 10, 10, 10));

        JButton btnRefresh = new JButton("Refresh Data Server MySQL");
        btnRefresh.addActionListener(e -> muatTabelDataServer());
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(btnRefresh);

        modelDataServer = new DefaultTableModel(
            new Object[]{"No. Transaksi", "Kunci Unik (UUID)", "Tanggal/Waktu", "Kasir", "Subtotal", "Diskon", "Total", "Metode"}, 0
        ) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tblDataServer = new JTable(modelDataServer);

        panel.add(top, BorderLayout.NORTH);
        panel.add(new JScrollPane(tblDataServer), BorderLayout.CENTER);
        return panel;
    }

    // ==================== TAB 5: TUTUP SHIFT ====================
    private JPanel buatPanelTutupShift() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(new EmptyBorder(20, 20, 20, 20));

        JPanel panelRekap = new JPanel(new GridLayout(7, 2, 8, 8));
        panelRekap.setBorder(new TitledBorder("Rekapitulasi Shift Aktif"));

        lblRekapKasir = new JLabel("-");
        lblRekapModal = new JLabel("Rp 0");
        lblRekapJmlTrx = new JLabel("0");
        lblRekapTunai = new JLabel("Rp 0");
        lblRekapQris = new JLabel("Rp 0");
        lblRekapTransfer = new JLabel("Rp 0");
        lblRekapSeharusnya = new JLabel("Rp 0");
        lblRekapSeharusnya.setFont(new Font("SansSerif", Font.BOLD, 14));

        panelRekap.add(new JLabel("Kasir:")); panelRekap.add(lblRekapKasir);
        panelRekap.add(new JLabel("Modal Awal:")); panelRekap.add(lblRekapModal);
        panelRekap.add(new JLabel("Jumlah Transaksi:")); panelRekap.add(lblRekapJmlTrx);
        panelRekap.add(new JLabel("Penjualan Tunai:")); panelRekap.add(lblRekapTunai);
        panelRekap.add(new JLabel("Penjualan QRIS:")); panelRekap.add(lblRekapQris);
        panelRekap.add(new JLabel("Penjualan Transfer:")); panelRekap.add(lblRekapTransfer);
        panelRekap.add(new JLabel("Uang Seharusnya di Laci (Modal + Tunai):")); panelRekap.add(lblRekapSeharusnya);

        JPanel panelInput = new JPanel(new GridBagLayout());
        panelInput.setBorder(new TitledBorder("Pencocokan Kas Fisik & Kunci Shift"));
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(6, 6, 6, 6);
        g.fill = GridBagConstraints.HORIZONTAL;

        txtUangFisik = new JTextField(18);
        JButton btnHitungSelisih = new JButton("Hitung Selisih");
        lblSelisihKas = new JLabel("Rp 0");
        lblSelisihKas.setFont(new Font("SansSerif", Font.BOLD, 14));
        txtCatatanSelisih = new JTextField(25);
        btnKunciTutupShift = new JButton("Kunci & Tutup Shift");
        btnKunciTutupShift.setBackground(new Color(180, 28, 28));
        btnKunciTutupShift.setForeground(Color.WHITE);

        btnHitungSelisih.addActionListener(e -> aksiHitungSelisihShift());
        btnKunciTutupShift.addActionListener(e -> aksiTutupShift());

        g.gridx = 0; g.gridy = 0; panelInput.add(new JLabel("Uang Fisik di Laci (Rp):"), g);
        g.gridx = 1; panelInput.add(txtUangFisik, g);
        g.gridx = 2; panelInput.add(btnHitungSelisih, g);
        g.gridx = 0; g.gridy = 1; panelInput.add(new JLabel("Selisih Kas:"), g);
        g.gridx = 1; panelInput.add(lblSelisihKas, g);
        g.gridx = 0; g.gridy = 2; panelInput.add(new JLabel("Catatan Selisih (opsional):"), g);
        g.gridx = 1; g.gridwidth = 2; panelInput.add(txtCatatanSelisih, g);
        g.gridx = 1; g.gridy = 3; g.gridwidth = 1; panelInput.add(btnKunciTutupShift, g);

        panel.add(panelRekap, BorderLayout.NORTH);
        panel.add(panelInput, BorderLayout.CENTER);
        return panel;
    }

    // ==================== EVENT HANDLERS (HANYA MEMANGGIL OBJEK) ====================

    private void aksiBukaShift() {
        try {
            String nama = txtNamaKasir.getText();
            long modal = Long.parseLong(txtModalAwal.getText().trim());

            // Memanggil method bisnis pada kelas Shift
            shiftAktif = Shift.bukaShift(nama, modal);
            transaksiAktif = new Transaksi(shiftAktif);

            lblInfoShift.setText("Shift Aktif: " + shiftAktif.getNamaKasir()
                    + " | Modal Awal: " + formatRupiah(shiftAktif.getModalAwal()));
            txtInfoBukaShift.append("\n[BERHASIL] Shift " + shiftAktif.getIdShift()
                    + " dibuka untuk kasir " + shiftAktif.getNamaKasir() + ".");
            perbaruiTampilanKeranjang();
            tabbedPane.setSelectedIndex(1);
        } catch (NumberFormatException ex) {
            tampilkanError("Modal awal harus berupa angka bulat yang valid.");
        } catch (Exception ex) {
            tampilkanError(ex.getMessage());
        }
    }

    private void mulaiTransaksiBaru() {
        try {
            if (shiftAktif == null || shiftAktif.isTerkunci()) {
                tampilkanError("Buka shift terlebih dahulu sebelum memulai transaksi baru.");
                return;
            }
            transaksiAktif = new Transaksi(shiftAktif);
            txtNominalBayar.setText("");
            chkKonfirmasiNonTunai.setSelected(false);
            lblKembalian.setText("Rp 0");
            perbaruiTampilanKeranjang();
        } catch (Exception ex) {
            tampilkanError(ex.getMessage());
        }
    }

    private void aksiTambahBarangKeKeranjang() {
        try {
            if (transaksiAktif == null || transaksiAktif.isLunas()) {
                mulaiTransaksiBaru();
                if (transaksiAktif == null) return;
            }
            int row = tblBarang.getSelectedRow();
            if (row < 0) {
                tampilkanError("Pilih barang pada tabel katalog terlebih dahulu.");
                return;
            }
            String kode = modelBarang.getValueAt(row, 0).toString();
            Barang barangDipilih = cariBarangByKode(kode);
            int jumlah = (int) spnJumlah.getValue();

            // GUI hanya memanggil method milik objek Transaksi
            transaksiAktif.tambahBarang(barangDipilih, jumlah);
            perbaruiTampilanKeranjang();
        } catch (Exception ex) {
            tampilkanError(ex.getMessage());
        }
    }

    private void aksiUbahJumlahItem() {
        try {
            if (transaksiAktif == null) return;
            int row = tblKeranjang.getSelectedRow();
            if (row < 0) {
                tampilkanError("Pilih barang di keranjang yang ingin diubah jumlahnya.");
                return;
            }
            String kode = modelKeranjang.getValueAt(row, 0).toString();
            String input = JOptionPane.showInputDialog(this, "Masukkan jumlah baru:", modelKeranjang.getValueAt(row, 3));
            if (input == null) return;
            int jumlahBaru = Integer.parseInt(input.trim());

            transaksiAktif.ubahJumlahBarang(kode, jumlahBaru);
            perbaruiTampilanKeranjang();
        } catch (NumberFormatException ex) {
            tampilkanError("Jumlah harus berupa angka.");
        } catch (Exception ex) {
            tampilkanError(ex.getMessage());
        }
    }

    private void aksiBatalkanSatuItem() {
        try {
            if (transaksiAktif == null) return;
            int row = tblKeranjang.getSelectedRow();
            if (row < 0) {
                tampilkanError("Pilih satu barang di keranjang untuk dibatalkan.");
                return;
            }
            String kode = modelKeranjang.getValueAt(row, 0).toString();
            transaksiAktif.hapusBarang(kode);
            perbaruiTampilanKeranjang();
        } catch (Exception ex) {
            tampilkanError(ex.getMessage());
        }
    }

    private void aksiProsesPembayaran() {
        try {
            if (transaksiAktif == null) {
                tampilkanError("Belum ada transaksi aktif. Buka shift terlebih dahulu.");
                return;
            }

            // Buat objek Pembayaran sesuai metode (polimorfisme)
            String metode = (String) cmbMetodeBayar.getSelectedItem();
            Pembayaran pembayaran;
            if ("Tunai".equals(metode)) {
                long nominal = Long.parseLong(txtNominalBayar.getText().trim());
                pembayaran = new Tunai(nominal);
            } else {
                pembayaran = new NonTunai(metode, transaksiAktif.hitungTotal(), chkKonfirmasiNonTunai.isSelected());
            }

            // 1. Pelunasan transaksi (validasi, kurangi stok, catat shift)
            transaksiAktif.lunasi(pembayaran);
            lblKembalian.setText(formatRupiah(transaksiAktif.getKembalian()));

            // 2. Cetak & simpan struk SATU KALI
            transaksiTerakhirLunas = transaksiAktif;
            btnCetakStruk.setEnabled(true);
            Struk struk = new Struk(transaksiTerakhirLunas);
            Path pathStruk = struk.simpanKeFileTxt("struk");

            // 3. Simpan ke antrean lokal (JSON) lalu coba kirim ke server
            antreanKirim.tambahTransaksi(transaksiTerakhirLunas);
            String hasilLog = antreanKirim.kirimSatuTransaksi(transaksiTerakhirLunas, layananServer);
            txtLogSinkronisasi.append(hasilLog + "\n");

            perbaruiIndikatorKoneksi();
            muatTabelBarang(txtCariBarang.getText());
            muatTabelRiwayatLokal();

            JOptionPane.showMessageDialog(this,
                "Pembayaran BERHASIL!\n"
                + "No. Transaksi: " + transaksiTerakhirLunas.getNomorTransaksi() + "\n"
                + "Kembalian: " + formatRupiah(transaksiTerakhirLunas.getKembalian()) + "\n"
                + "Struk tersimpan di: " + pathStruk.toAbsolutePath() + "\n"
                + "Status Kirim: " + transaksiTerakhirLunas.getStatusKirim(),
                "Transaksi Lunas", JOptionPane.INFORMATION_MESSAGE);

            // Tampilkan pratinjau struk sekali
            aksiTampilkanDanSimpanStruk(transaksiTerakhirLunas, true);

            // Siapkan transaksi baru untuk pembeli berikutnya
            mulaiTransaksiBaru();
        } catch (NumberFormatException ex) {
            tampilkanError("Nominal pembayaran harus berupa angka valid.");
        } catch (Exception ex) {
            tampilkanError(ex.getMessage());
        }
    }

    private void aksiTampilkanDanSimpanStruk(Transaksi trx, boolean hanyaPratinjau) {
        try {
            if (trx == null) {
                tampilkanError("Belum ada transaksi lunas untuk dicetak struknya.");
                return;
            }
            Struk struk = new Struk(trx);
            if (!hanyaPratinjau) {
                struk.simpanKeFileTxt("struk");
            }
            JTextArea area = new JTextArea(struk.buatTeksStruk());
            area.setFont(new Font("Monospaced", Font.PLAIN, 13));
            area.setEditable(false);
            JOptionPane.showMessageDialog(this, new JScrollPane(area),
                "Pratinjau Struk - " + trx.getNomorTransaksi(), JOptionPane.PLAIN_MESSAGE);
        } catch (Exception ex) {
            tampilkanError(ex.getMessage());
        }
    }

    private void aksiToggleKoneksi() {
        boolean statusBaru = !layananServer.isOnline();
        layananServer.setOnline(statusBaru);
        if (statusBaru) {
            chkSimulasiResponsHilang.setSelected(false);
            layananServer.setSimulasiResponsHilang(false);
        }
        perbaruiIndikatorKoneksi();
    }

    private void aksiKirimUlangAntrean() {
        List<String> hasil = antreanKirim.kirimSemuaAntrean(layananServer);
        for (String baris : hasil) {
            txtLogSinkronisasi.append(baris + "\n");
        }
        perbaruiIndikatorKoneksi();
        muatTabelRiwayatLokal();
        muatTabelDataServer();
        JOptionPane.showMessageDialog(this, String.join("\n", hasil),
            "Hasil Sinkronisasi Antrean", JOptionPane.INFORMATION_MESSAGE);
    }

    private void aksiUjiModifikasiTransaksiLunas() {
        int row = tblRiwayatLokal.getSelectedRow();
        if (row < 0) {
            tampilkanError("Pilih satu transaksi lunas pada tabel riwayat untuk diuji.");
            return;
        }
        Transaksi trx = antreanKirim.getDaftarTransaksiLokal().get(row);
        try {
            // Sengaja mencoba menghapus transaksi lunas untuk membuktikan Aturan 6
            trx.hapusTransaksi();
        } catch (Exception ex) {
            tampilkanError(ex.getMessage());
        }
    }

    private void aksiHitungSelisihShift() {
        try {
            if (shiftAktif == null) {
                tampilkanError("Tidak ada shift aktif.");
                return;
            }
            long fisik = Long.parseLong(txtUangFisik.getText().trim());
            long selisih = shiftAktif.hitungSelisih(fisik);
            lblSelisihKas.setText(formatRupiah(selisih) + (selisih == 0 ? " (Klop)" : (selisih < 0 ? " (Kurang)" : " (Lebih)")));
        } catch (NumberFormatException ex) {
            tampilkanError("Masukkan nominal uang fisik dalam bentuk angka.");
        }
    }

    private void aksiTutupShift() {
        try {
            if (shiftAktif == null) {
                tampilkanError("Tidak ada shift aktif untuk ditutup.");
                return;
            }
            long fisik = Long.parseLong(txtUangFisik.getText().trim());
            shiftAktif.tutupShift(fisik, txtCatatanSelisih.getText());
            try {
                layananServer.simpanRekapShiftKeDB(shiftAktif);
            } catch (Exception ignored) {}

            perbaruiRekapTutupShift();
            lblInfoShift.setText("Shift " + shiftAktif.getIdShift() + " TERKUNCI (Ditutup)");
            transaksiAktif = null;
            perbaruiTampilanKeranjang();

            JOptionPane.showMessageDialog(this,
                "Shift berhasil ditutup dan DIKUNCI permanen.\nSelisih Kas: " + formatRupiah(shiftAktif.getSelisih()),
                "Tutup Shift Berhasil", JOptionPane.INFORMATION_MESSAGE);
        } catch (NumberFormatException ex) {
            tampilkanError("Uang fisik harus diisi dengan angka valid.");
        } catch (Exception ex) {
            tampilkanError(ex.getMessage());
        }
    }

    // ==================== HELPER TAMPILAN ====================

    private void perbaruiIndikatorKoneksi() {
        if (layananServer.isOnline()) {
            lblStatusKoneksi.setText("  ● ONLINE  ");
            lblStatusKoneksi.setBackground(new Color(46, 160, 67));
            lblStatusKoneksi.setForeground(Color.WHITE);
            btnToggleKoneksi.setText("Putus Koneksi (Offline)");
        } else {
            lblStatusKoneksi.setText("  ● OFFLINE  ");
            lblStatusKoneksi.setBackground(new Color(220, 38, 38));
            lblStatusKoneksi.setForeground(Color.WHITE);
            btnToggleKoneksi.setText("Sambungkan Koneksi (Online)");
        }
    }

    private void muatTabelBarang(String kataKunci) {
        modelBarang.setRowCount(0);
        String key = kataKunci == null ? "" : kataKunci.trim().toLowerCase();
        for (Barang b : katalogBarang) {
            if (key.isEmpty() || b.getKode().toLowerCase().contains(key) || b.getNama().toLowerCase().contains(key)) {
                modelBarang.addRow(new Object[]{
                    b.getKode(),
                    b.getNama(),
                    formatRupiah(b.getHargaJual()),
                    b.getStok(),
                    b.stokMenipis() ? "STOK MENIPIS!" : "Aman"
                });
            }
        }
    }

    private void perbaruiTampilanKeranjang() {
        modelKeranjang.setRowCount(0);
        if (transaksiAktif == null) {
            lblNoTransaksi.setText("No. Transaksi: (Belum ada transaksi aktif)");
            lblSubtotal.setText("Rp 0");
            lblDiskon.setText("Rp 0");
            lblTotal.setText("Rp 0");
            return;
        }
        lblNoTransaksi.setText("No. Transaksi: " + transaksiAktif.getNomorTransaksi());
        for (DetailTransaksi d : transaksiAktif.getDaftarDetail()) {
            modelKeranjang.addRow(new Object[]{
                d.getBarang().getKode(),
                d.getBarang().getNama(),
                formatRupiah(d.getHargaSatuanSaatTransaksi()),
                d.getJumlah(),
                formatRupiah(d.hitungSubtotal())
            });
        }
        lblSubtotal.setText(formatRupiah(transaksiAktif.hitungSubtotal()));
        lblDiskon.setText(formatRupiah(transaksiAktif.hitungDiskon()));
        lblTotal.setText(formatRupiah(transaksiAktif.hitungTotal()));
    }

    private void muatTabelRiwayatLokal() {
        modelRiwayatLokal.setRowCount(0);
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
        for (Transaksi t : antreanKirim.getDaftarTransaksiLokal()) {
            modelRiwayatLokal.addRow(new Object[]{
                t.getNomorTransaksi(),
                t.getKunciUnik(),
                t.getTanggalWaktu().format(fmt),
                formatRupiah(t.hitungSubtotal()),
                formatRupiah(t.hitungDiskon()),
                formatRupiah(t.hitungTotal()),
                t.getPembayaran().getMetode(),
                t.getStatusKirim().name(),
                t.isStrukTercetak() ? "Tercetak (1x)" : "Belum"
            });
        }
    }

    private void muatTabelDataServer() {
        modelDataServer.setRowCount(0);
        if (!layananServer.isOnline()) return;
        try {
            for (Object[] row : layananServer.ambilDaftarTransaksiServer()) {
                modelDataServer.addRow(row);
            }
        } catch (Exception ignored) {}
    }

    private void perbaruiRekapTutupShift() {
        if (shiftAktif == null) return;
        lblRekapKasir.setText(shiftAktif.getNamaKasir() + (shiftAktif.isTerkunci() ? " [TERKUNCI]" : " [AKTIF]"));
        lblRekapModal.setText(formatRupiah(shiftAktif.getModalAwal()));
        lblRekapJmlTrx.setText(String.valueOf(shiftAktif.getJumlahTransaksi()));
        lblRekapTunai.setText(formatRupiah(shiftAktif.getTotalTunai()));
        lblRekapQris.setText(formatRupiah(shiftAktif.getTotalQris()));
        lblRekapTransfer.setText(formatRupiah(shiftAktif.getTotalTransfer()));
        lblRekapSeharusnya.setText(formatRupiah(shiftAktif.hitungUangSeharusnya()));
        btnKunciTutupShift.setEnabled(!shiftAktif.isTerkunci());
    }

    private Barang cariBarangByKode(String kode) {
        for (Barang b : katalogBarang) {
            if (b.getKode().equals(kode)) return b;
        }
        return null;
    }

    private void tampilkanError(String pesan) {
        JOptionPane.showMessageDialog(this, pesan, "Validasi / Kesalahan", JOptionPane.ERROR_MESSAGE);
    }

    private String formatRupiah(long nilai) {
        DecimalFormatSymbols simbol = new DecimalFormatSymbols();
        simbol.setGroupingSeparator('.');
        DecimalFormat df = new DecimalFormat("#,##0", simbol);
        return "Rp " + df.format(nilai);
    }
}