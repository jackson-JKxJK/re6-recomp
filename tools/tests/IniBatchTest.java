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
            saved.setOn("fps_45", true);
            saved.setOn("a840_safe_render", true);
            saved.setOn("resolution_2608x1200", true);
            Files.createFile(dir.resolve("resolution_900"));
            saved.applyGraphicsPreset(1);
            saved = new Ini(dir.toFile());
            check(saved.graphicsPreset() == 1 && saved.on("no_shadows") && saved.on("no_af"));
            check(!saved.on("resolution_900") && !Files.exists(dir.resolve("resolution_900")));
            check(saved.on("fps_45") && saved.on("a840_safe_render"));
            saved.applyGraphicsPreset(2);
            saved.applyOptDisplayDefaults();
            saved.applyRe6TextureDefault();
            check(saved.graphicsPreset() == 2 && !saved.on("no_shadows") && saved.on("game_af"));
            saved.applyGraphicsPreset(3);
            check(saved.graphicsPreset() == 3 && saved.on("resolution_1080") && saved.on("re6_texture_ultra"));
            saved.setOn("no_shadows", true);
            check(saved.graphicsPreset() == 0);
            saved.applyGraphicsPreset(1);
            check(new Ini(dir.toFile()).graphicsPreset() == 1);
            check("keep".equals(saved.get("unrelated")) && saved.on("fps_45"));
        } finally {
            try (var paths = Files.walk(dir)) {
                for (Path p : paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new))
                    Files.deleteIfExists(p);
            }
        }
    }
}
