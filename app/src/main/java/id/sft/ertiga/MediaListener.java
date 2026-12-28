package id.sft.ertiga;

import android.service.notification.NotificationListenerService;

/**
 * Tidak memproses notifikasi apa pun. Keberadaannya (dan izin "Akses notifikasi" dari pengguna)
 * diperlukan Android agar launcher boleh membaca sesi media yang aktif: judul lagu, artis,
 * gambar album, dan mengendalikan play/pause/next.
 */
public class MediaListener extends NotificationListenerService { }
