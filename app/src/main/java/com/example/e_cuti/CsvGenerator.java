package com.example.e_cuti;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.util.Log;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.util.List;
import java.util.Map;

public class CsvGenerator
{

    public static void generateAndShareCsv(Context context, List<Map<String, Object>> dataList, String tahun) {
        try {
            String fileName = "Laporan_Cuti_" + tahun + ".csv";
            File cacheFile = new File(context.getCacheDir(), fileName);
            FileOutputStream fos = new FileOutputStream(cacheFile);

            // Header
            String header = "ID,Nama Pemohon,NIP,Jenis Cuti,Tanggal Mulai,Tanggal Selesai,Jumlah Hari,Alasan,Status\n";
            fos.write(header.getBytes());

            // Data
            for (Map<String, Object> data : dataList) {
                String row = String.format("\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\"\n",
                        safeStr(data.get("id")), safeStr(data.get("nama")), safeStr(data.get("nip")),
                        safeStr(data.get("jenis_cuti")), safeStr(data.get("tanggal_mulai")), safeStr(data.get("tanggal_selesai")),
                        safeStr(data.get("jumlah_hari")), safeStr(data.get("alasan")), safeStr(data.get("status")));
                fos.write(row.getBytes());
            }

            fos.close();

            // Share / View
            Uri fileUri = FileProvider.getUriForFile(context, "com.example.e_cuti.fileprovider", cacheFile);
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("text/csv");
            intent.putExtra(Intent.EXTRA_STREAM, fileUri);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            context.startActivity(Intent.createChooser(intent, "Bagikan Laporan CSV"));

        } catch (Exception e) {
            Log.e("CSV_GEN", "Error: " + e.getMessage());
            Toast.makeText(context, "Gagal membuat CSV.", Toast.LENGTH_SHORT).show();
        }
    }

    private static String safeStr(Object obj) {
        if (obj == null) return "";
        return obj.toString().replace("\"", "\"\"");
    }
}
