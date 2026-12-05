package io.github.iamwilmar.mhriseport;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;

// File-only save backup logic, kept independent of Android for regression tests.
final class SaveBackupStore {
    private static final int KEEP = 10;
    private static final Pattern GENERATED = Pattern.compile("\\d{4}-\\d{2}-\\d{2} \\d{2}-\\d{2}-\\d{2}(?: \\(\\d+\\))?");
    private SaveBackupStore() {}

    private static int sequence(String name) {
        if (name.length() <= 19) return 1;
        try { return Integer.parseInt(name.substring(21, name.length() - 1)); }
        catch (RuntimeException ignored) { return 1; }
    }

    static List<File> list(File root) {
        File[] dirs = root.listFiles(f -> f.isDirectory() && !Files.isSymbolicLink(f.toPath())
                && !f.getName().startsWith("."));
        List<File> result = new ArrayList<>();
        if (dirs == null) return result;
        Arrays.sort(dirs, (a, b) -> {
            String x = a.getName(), y = b.getName();
            boolean gx = GENERATED.matcher(x).matches(), gy = GENERATED.matcher(y).matches();
            if (gx != gy) return gx ? -1 : 1;
            if (gx) {
                int date = y.substring(0, 19).compareTo(x.substring(0, 19));
                return date != 0 ? date : Integer.compare(sequence(y), sequence(x));
            }
            return y.compareTo(x);
        });
        result.addAll(Arrays.asList(dirs));
        return result;
    }

    private static void deleteTree(Path path) throws IOException {
        try (Stream<Path> paths = Files.walk(path)) {
            for (Path p : paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new))
                Files.deleteIfExists(p);
        }
    }

    private static void prune(File root, File preserve) {
        int kept = 0;
        for (File dir : list(root)) {
            if (!GENERATED.matcher(dir.getName()).matches()) continue;
            // Never delete the backup just created, even if the device clock went backwards.
            if (dir.equals(preserve)) continue;
            if (++kept > (preserve == null ? KEEP : KEEP - 1)) {
                try { deleteTree(dir.toPath()); }
                catch (IOException ignored) { /* Keep an extra backup on failure. */ }
            }
        }
    }

    // Publish only after every file was copied; hidden staging dirs aren't listed as backups.
    private static File create(File source, File root) throws IOException {
        File[] files = source.listFiles(File::isFile);
        if (files == null || files.length == 0) return null;
        Files.createDirectories(root.toPath());
        String stamp = new SimpleDateFormat("yyyy-MM-dd HH-mm-ss", Locale.ROOT).format(new Date());
        File dest = new File(root, stamp);
        for (int i = 2; dest.exists(); i++) dest = new File(root, stamp + " (" + i + ")");
        Path stage = Files.createTempDirectory(root.toPath(), ".backup-");
        boolean published = false;
        try {
            for (File f : files) Files.copy(f.toPath(), stage.resolve(f.getName()));
            Files.move(stage, dest.toPath());
            published = true;
            return dest;
        } finally {
            if (!published) deleteTree(stage);
        }
    }

    static synchronized String backup(File source, File root) throws IOException {
        File created = create(source, root);
        if (created == null) return null;
        prune(root, created);
        return created.getName();
    }

    static synchronized String restore(File source, File root, File selected) throws IOException {
        File[] files = selected.listFiles(File::isFile);
        if (files == null || files.length == 0) throw new IOException("Backup vazio");
        // Do not prune until the selected backup has been read successfully.
        File before = create(source, root);
        Files.createDirectories(source.toPath());
        for (File f : files) {
            Path target = source.toPath().resolve(f.getName());
            Path tmp = Files.createTempFile(source.toPath(), ".restore-", ".tmp");
            try {
                try (FileOutputStream out = new FileOutputStream(tmp.toFile())) {
                    Files.copy(f.toPath(), out);
                    out.getFD().sync();
                }
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } finally {
                Files.deleteIfExists(tmp);
            }
        }
        prune(root, before);
        return before == null ? null : before.getName();
    }
}
