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
            // Retiring logs must leave the user's manual quality settings intact.
            saved.setOn("fps_45", true);
            saved.setOn("a840_safe_render", true);
            saved.setOn("resolution_900", true);
            saved.setOn("no_shadows", true);
            saved.setOn("re6_texture_af8", true);
            saved.setOn("verbose_log", true);
            saved.setOn("perf_stats", true);
            Files.createFile(dir.resolve("log_skips"));
            Files.createFile(dir.resolve("capture_button"));
            saved.disableOptionalDiagnostics();
            saved = new Ini(dir.toFile());
            check(!saved.on("verbose_log") && !saved.on("perf_stats"));
            check(!saved.on("log_skips") && !saved.on("capture_button"));
            check(!Files.exists(dir.resolve("log_skips")) && !Files.exists(dir.resolve("capture_button")));
            check(saved.on("no_re6_shadow_log"));
            check(saved.on("fps_45") && saved.on("a840_safe_render"));
            check(saved.on("resolution_900") && saved.on("no_shadows") && saved.on("re6_texture_af8"));
            check("keep".equals(saved.get("unrelated")));
            String before=Files.readString(dir.resolve(Ini.NAME));
            saved.disableOptionalDiagnostics();
            check(before.equals(Files.readString(dir.resolve(Ini.NAME))));
        } finally {
            try (var paths = Files.walk(dir)) {
                for (Path p : paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new))
                    Files.deleteIfExists(p);
            }
        }
    }
}
