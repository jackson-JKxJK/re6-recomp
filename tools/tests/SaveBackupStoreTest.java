package io.github.iamwilmar.mhriseport;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

public final class SaveBackupStoreTest {
    private static void check(boolean value) {
        if (!value) throw new AssertionError();
    }

    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("re6-save-test");
        try {
            Path save = Files.createDirectory(tmp.resolve("save"));
            Path root = Files.createDirectory(tmp.resolve("backups"));
            Files.writeString(save.resolve("SAVEDATA"), "current");
            for (int i = 1; i <= 10; i++) {
                Path old = Files.createDirectory(root.resolve(String.format("2000-01-%02d 00-00-00", i)));
                Files.writeString(old.resolve("SAVEDATA"), "old" + i);
            }
            Path partial = Files.createDirectory(root.resolve(".backup-incomplete"));
            Files.writeString(partial.resolve("SAVEDATA"), "partial");
            check(SaveBackupStore.list(root.toFile()).size() == 10);
            Path oldest = root.resolve("2000-01-01 00-00-00");
            String before = SaveBackupStore.restore(save.toFile(), root.toFile(), oldest.toFile());
            check(Files.readString(save.resolve("SAVEDATA")).equals("old1"));
            check(Files.readString(root.resolve(before).resolve("SAVEDATA")).equals("current"));
            check(SaveBackupStore.list(root.toFile()).size() == 10);
            check(Files.isDirectory(partial));
            String again = SaveBackupStore.backup(save.toFile(), root.toFile());
            check(Files.readString(root.resolve(again).resolve("SAVEDATA")).equals("old1"));
            check(SaveBackupStore.list(root.toFile()).size() == 10);
        } finally {
            try (var paths = Files.walk(tmp)) {
                for (Path p : paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new))
                    Files.deleteIfExists(p);
            }
        }
    }
}
