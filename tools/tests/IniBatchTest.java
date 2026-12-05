package io.github.iamwilmar.mhriseport;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

public final class IniBatchTest {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("re6-ini-batch");
        try {
            Ini ini = new Ini(dir.toFile());
            ini.set("unrelated", "keep");
            ini.setOn("fps_30", true);
            Files.createFile(dir.resolve("fps_45"));
            // A second writer updates a key after the first instance loaded.
            new Ini(dir.toFile()).set("fps_on", "1");
            String[] caps = {null, "fps_30", "fps_45", "60fps"};
            ini.select(caps, "60fps");
            Ini saved = new Ini(dir.toFile());
            check(saved.on("60fps") && !saved.on("fps_30") && !saved.on("fps_45"));
            check(!Files.exists(dir.resolve("fps_45")));
            check("keep".equals(saved.get("unrelated")) && saved.on("fps_on"));
            ini.select(caps, null);
            saved = new Ini(dir.toFile());
            check(!saved.on("60fps") && !saved.on("fps_30"));
            saved.set("color_hue", "5");
            Files.createFile(dir.resolve("color_tint"));
            ini.clear(new String[]{"color_hue", "color_tint"});
            saved = new Ini(dir.toFile());
            check(saved.get("color_hue") == null && !saved.on("color_tint"));
            check("keep".equals(saved.get("unrelated")));
        } finally {
            try (var paths = Files.walk(dir)) {
                for (Path p : paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new))
                    Files.deleteIfExists(p);
            }
        }
    }
}
