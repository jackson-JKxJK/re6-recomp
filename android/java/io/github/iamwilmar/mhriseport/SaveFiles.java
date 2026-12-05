package io.github.iamwilmar.mhriseport;

import android.content.ContentResolver;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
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
    private static final int KEEP_BACKUPS = 10;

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
        List<File> out = new ArrayList<>();
        File[] dirs = backupsDir(data).listFiles(File::isDirectory);
        if (dirs == null) return out;
        Arrays.sort(dirs, (a, b) -> b.getName().compareTo(a.getName()));  // (newest first: the names are dates)
        out.addAll(Arrays.asList(dirs));
        return out;
    }

    // The save as it is now into a folder of its own; null if there's none. Only the last few are kept.
    static String backup(File data) throws IOException {
        File[] files = saveDir(data).listFiles(File::isFile);
        if (files == null || files.length == 0) return null;
        String name = stamp();
        File dir = new File(backupsDir(data), name);
        for (int i = 2; dir.exists(); i++) dir = new File(backupsDir(data), name + " (" + i + ")");
        if (!dir.mkdirs()) throw new IOException("can't write " + dir);
        for (File f : files) Files.copy(f.toPath(), new File(dir, f.getName()).toPath());
        List<File> all = backups(data);
        for (int i = KEEP_BACKUPS; i < all.size(); i++) Drivers.deleteTree(all.get(i));
        return dir.getName();
    }

    static String restore(File data, File backup) throws IOException {
        File[] files = backup.listFiles(File::isFile);
        if (files == null || files.length == 0) throw new IOException("that backup is empty");
        String before = backup(data);
        File dir = saveDir(data);
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("can't write " + dir);
        for (File f : files) writeFile(new File(dir, f.getName()), Files.readAllBytes(f.toPath()));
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

    // Written aside and renamed: never half a save file
    private static void writeFile(File f, byte[] bytes) throws IOException {
        File tmp = new File(f.getPath() + ".tmp");
        try (FileOutputStream o = new FileOutputStream(tmp)) {
            o.write(bytes);
            o.getFD().sync();
        }
        if (!tmp.renameTo(f)) {
            tmp.delete();
            throw new IOException("can't write " + f.getName());
        }
    }

    private static String stamp() {
        return new SimpleDateFormat("yyyy-MM-dd HH-mm-ss", Locale.ROOT).format(new Date());
    }

}
