package io.github.iamwilmar.mhriseport;

import android.content.ContentResolver;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

// RE6 native Switch save export and backups. No cross-game conversion.
final class SaveFiles {
    private SaveFiles() {}

    static File saveDir(File data) {
        return new File(data, "save");
    }

    static File backupsDir(File data) {
        return new File(data, "save_backups");
    }

    static final class Zip {
        byte[] bytes;
        String name, message;
    }

    // The port's save as a zip, for the Switch, Eden or Yuzu (or another copy of the port)
    static Zip exportSwitch(File data) throws IOException {
        File[] files = saveDir(data).listFiles(File::isFile);
        if (files == null || files.length == 0) throw new IOException("there's no save yet");
        Arrays.sort(files);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        List<String> names = new ArrayList<>(files.length);
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            for (File f : files) {
                zip.putNextEntry(new ZipEntry(f.getName()));
                Files.copy(f.toPath(), zip);
                zip.closeEntry();
                names.add(f.getName());
            }
        }
        Zip z = new Zip();
        z.bytes = out.toByteArray();
        z.name = "RE6 save " + stamp() + ".zip";
        z.message = "Save exportado: " + String.join(", ", names) + ".";
        return z;
    }

    // ---- backups --------------------------------------------------------------------------------------------------------

    static List<File> backups(File data) {
        return SaveBackupStore.list(backupsDir(data));
    }

    static String backup(File data) throws IOException {
        return SaveBackupStore.backup(saveDir(data), backupsDir(data));
    }

    static String restore(File data, File backup) throws IOException {
        String before = SaveBackupStore.restore(saveDir(data), backupsDir(data), backup);
        new File(new File(data, "save.bak"), ".pendiente").delete();
        return "Save de " + backup.getName() + " restaurado." + (before != null ? " Backup anterior: " + before + "." : "");
    }

    // What the menu says about the save that's here
    static String describe(File data, boolean chinese) {
        File[] files = saveDir(data).listFiles(File::isFile);
        if (files == null || files.length == 0) return "Nenhum save encontrado.";
        long newest = 0;
        for (File f : files) newest = Math.max(newest, f.lastModified());
        String date = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(new Date(newest));
        return "Save: " + files.length + " arquivo(s), última gravação em " + date + ".";
    }

    // What an import or restore said, for the next start (the game closes right after it, see GameActivity.saveOver)
    static File pendingMessage(File data) {
        return new File(data, "save_imported.txt");
    }

    // ---- files ----------------------------------------------------------------------------------------------------------

    static void write(ContentResolver cr, Uri uri, byte[] bytes) throws IOException {
        try (OutputStream o = cr.openOutputStream(uri, "wt")) {
            if (o == null) throw new IOException("can't write there");
            o.write(bytes);
        }
    }

    private static String stamp() {
        return new SimpleDateFormat("yyyy-MM-dd HH-mm-ss", Locale.ROOT).format(new Date());
    }

}
