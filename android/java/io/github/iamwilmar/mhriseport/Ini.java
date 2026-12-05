package io.github.iamwilmar.mhriseport;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// <data>/mhr.ini: every choice of the settings menu, one "name = value" per line, instead of a file per switch. The
// runtime reads the same file (runtime/src/nnsdk/ini.h) and still takes the old empty files for switches the ini doesn't
// name, so a folder from before keeps its settings; changing a setting here moves it into the ini and drops its file.
final class Ini {
    static final String NAME = "mhr.ini";
    private static final String HEADER = "# RE6 port settings, written by the settings menu. name = value; 1 is on.";

    private final File folder;
    private final LinkedHashMap<String, String> values = new LinkedHashMap<>();

    Ini(File folder) {
        this.folder = folder;
        load();
        if (folder != null) migrateDriverEnv();
    }

    // Again before each change: the in-game panel also writes the file (the FPS counter).
    private void load() {
        values.clear();
        if (folder == null) return;
        try {
            for (String line : Files.readAllLines(new File(folder, NAME).toPath(), StandardCharsets.UTF_8)) {
                String l = line.trim();
                int eq = l.indexOf('=');
                if (l.isEmpty() || l.startsWith("#") || l.startsWith(";") || l.startsWith("[") || eq <= 0) continue;
                values.put(l.substring(0, eq).trim(), l.substring(eq + 1).trim());
            }
        } catch (IOException ignored) {
            // (not there yet)
        }
    }

    // First launch of this experimental edition: preserve an explicit existing choice.
    void applyOptDisplayDefaults() {
        if (folder == null) return;
        load();
        if (values.containsKey("opt_display_initialized")) return;
        boolean selected = false;
        for (String key : new String[]{"resolution_360", "resolution_540", "resolution_900", "resolution_1080", "resolution_2608x1200"})
            selected |= on(key) || values.containsKey(key);
        if (!selected) values.put("resolution_2608x1200", "1");
        boolean aspectSelected = false;
        for (String key : new String[]{"aspect_4_3", "aspect_21_9", "aspect_16_10", "aspect_stretch", "aspect_fit"})
            aspectSelected |= on(key) || values.containsKey(key);
        if (!aspectSelected) values.put("aspect_fit", "1");
        if (!values.containsKey("cutout")) values.put("cutout", "1");
        values.put("opt_display_initialized", "1");
        save();
    }

    // A one-time default for new installs; no preset and no forced changes to user settings.
    void applyRe6TextureDefault() {
        if (folder == null) return;
        load();
        if (values.containsKey("re6_ultra_initialized") || values.containsKey("re6_texture_default_v1")) return;
        if (!values.containsKey("re6_texture_ultra") && !on("no_af") && !on("game_af") && !on("re6_texture_af8"))
            values.put("re6_texture_ultra", "1");
        values.put("re6_texture_default_v1", "1");
        save();
    }

    // A/B compatibility profile for RE6 black flashing surfaces. Existing runtime switches;
    // no shader binaries or game data are modified. Leave alpha tests and depth bias enabled.
    void applyTextureStability(boolean force, boolean conservativeTiles) {
        if (folder == null) return;
        load();
        if (!force && values.containsKey("opt_texture_initialized")) return;
        for (String key : new String[]{"fast_textures", "print_every_2", "fast_depth", "tight_barriers",
                "tight_barriers_pass", "barrier_bits", "no_split_overlays", "no_depth_bias", "no_alpha_test"}) {
            values.put(key, "0");
        }
        values.put("no_lazy_textures", "1");
        values.put("no_bindless_memo", "1");
        if (conservativeTiles) {
            values.put("no_store_ops", "1");
            values.put("no_area", "1");
            values.put("no_deferred_clear", "1");
        }
        values.put("opt_texture_initialized", "1");
        save();
    }

    // Gen8 Turnip: start with the narrower LRZ workaround, not sysmem.
    // Respect explicit driver variables; do not reapply a setting after the user changes it.
    void applyAdreno840Defaults() {
        if (folder == null) return;
        load();
        if (values.containsKey("opt_a840_initialized")) return;
        if (!values.containsKey("env.TU_DEBUG")) values.put("env.TU_DEBUG", "nolrz");
        values.put("fast_depth", "0");
        values.put("int_attribs", "0");
        values.put("opt_a840_initialized", "1");
        save();
    }

    // Targeted A/B test for intermittent black surfaces seen in the recorded RE6 intro.
    // Keep cached allocations, but verify all bytes and avoid skipping vertex checks.
    void applyA840BufferValidation() {
        if (folder == null) return;
        load();
        if (values.containsKey("opt_a840_buffer_v1")) return;
        if (!values.containsKey("exact_buffer_hash")) values.put("exact_buffer_hash", "1");
        if (!values.containsKey("no_lazy_vertices")) values.put("no_lazy_vertices", "1");
        if (!values.containsKey("log_skips")) values.put("log_skips", "1");
        values.put("opt_a840_buffer_v1", "1");
        save();
    }

    // One-time migration to the attachment/order A/B profile. Do not re-enable after
    // a user turns it off; do not change their selected driver, resolution or saves.
    void applyA840SafeRender() {
        if (folder == null) return;
        load();
        if (values.containsKey("opt_a840_safe_render_v1")) return;
        if (!values.containsKey("a840_safe_render") && !new File(folder, "a840_safe_render").exists())
            values.put("a840_safe_render", "1");
        if (!values.containsKey("log_skips")) values.put("log_skips", "1");
        values.put("opt_a840_safe_render_v1", "1");
        save();
    }

    // One-time, restart-only A/B profile for Adreno shadow comparison.
    void applyA840ShadowDefaults() {
        if (folder == null) return;
        load();
        if (values.containsKey("opt_a840_shadow_v1")) return;
        if (!values.containsKey("re6_shadow_safe")) values.put("re6_shadow_safe", "1");
        values.put("opt_a840_shadow_v1", "1");
        save();
    }

    // One-time geometry migration; leave the user's later A/B choice intact.
    void applyA840GeometryDefaults() {
        if (folder == null) return;
        load();
        if (values.containsKey("re6_a840_geometry_v1")) return;
        if (!values.containsKey("re6_strict_geometry")) values.put("re6_strict_geometry", "1");
        values.put("re6_a840_geometry_v1", "1");
        save();
    }

    // Replace the old experimental point-filter default with the game's own PCF.
    // Keep saved graphics choices, custom driver installations and all game data.
    void applyA840RefinedDefaults() {
        if (folder == null) return;
        load();
        if (values.containsKey("re6_a840_refined_v1")) return;
        values.put("re6_shadow_safe", "0");
        values.put("verbose_log", "0");
        values.put("log_skips", "0");
        values.put("re6_a840_refined_v1", "1");
        save();
    }

    // Retire the old always-on diagnostic default without changing rendering settings.
    void applyA840LightweightDiagnostics() {
        if (folder == null) return;
        load();
        if (values.containsKey("re6_a840_diagnostics_v2")) return;
        if (!values.containsKey("no_re6_shadow_log") && !new File(folder, "no_re6_shadow_log").exists())
            values.put("no_re6_shadow_log", "1");
        values.put("re6_a840_diagnostics_v2", "1");
        save();
    }

    String get(String name) {
        return values.get(name);
    }

    // On in the ini, or (when the ini doesn't name it) the old empty file is there.
    boolean on(String name) {
        String v = values.get(name);
        if (v == null) return folder != null && new File(folder, name).exists();
        if (v.equals("on") || v.equals("true") || v.equals("yes")) return true;
        try {
            return Float.parseFloat(v) != 0f;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    // null or empty removes the line. Drops the old file of that name too, so the two can't disagree.
    void set(String name, String value) {
        load();
        updateValue(name, value);
        save();
    }

    private void updateValue(String name, String value) {
        if (value == null || value.isEmpty()) values.remove(name);
        else values.put(name, value);
        if (folder != null) new File(folder, name).delete();
    }

    // A group of mutually exclusive switches is one settings transaction.
    // Reload once to retain changes from other menu instances, then publish once.
    void select(String[] names, String selected) {
        load();
        for (String name : names) {
            if (name != null) updateValue(name, name.equals(selected) ? "1" : null);
        }
        save();
    }

    void clear(String[] names) {
        load();
        for (String name : names) {
            if (name != null) updateValue(name, null);
        }
        save();
    }

    private static final String[] QUALITY_RES = {"resolution_360", "resolution_540", "resolution_900",
            "resolution_1080", "resolution_2608x1200"};
    private static final String[] QUALITY_AF = {"no_af", "game_af", "re6_texture_af8", "re6_texture_ultra"};

    // 0 = custom, 1 = low, 2 = medium, 3 = high. Match actual settings, not a stale preset label.
    int graphicsPreset() {
        if (on("dock_mode")) return 0;
        String res = null, af = null;
        for (String key : QUALITY_RES) {
            if (!on(key)) continue;
            if (res != null) return 0;
            res = key;
        }
        for (String key : QUALITY_AF) {
            if (!on(key)) continue;
            if (af != null) return 0;
            af = key;
        }
        if ("resolution_540".equals(res) && "no_af".equals(af) && on("no_shadows")) return 1;
        if (res == null && (af == null || "game_af".equals(af)) && !on("no_shadows")) return 2;
        if ("resolution_1080".equals(res) && "re6_texture_ultra".equals(af) && !on("no_shadows")) return 3;
        return 0;
    }

    void applyGraphicsPreset(int preset) {
        if (folder == null || preset < 1 || preset > 3) return;
        load();
        for (String key : QUALITY_RES) updateValue(key, null);
        for (String key : QUALITY_AF) updateValue(key, null);
        for (String key : new String[]{"low_end", "low_end_prev_res", "low_end_prev_fps", "low_end_prev_fast"})
            updateValue(key, null);
        // The resolution options are handheld render resolutions. Do not enable dock mode.
        updateValue("dock_mode", "0");
        updateValue("no_shadows", preset == 1 ? "1" : "0");
        if (preset == 1) {
            updateValue("resolution_540", "1");
            updateValue("no_af", "1");
        } else if (preset == 2) {
            updateValue("game_af", "1");
        } else {
            updateValue("resolution_1080", "1");
            updateValue("re6_texture_ultra", "1");
        }
        // Prevent one-time default initialization from overwriting explicit presets.
        values.put("opt_display_initialized", "1");
        values.put("re6_texture_default_v1", "1");
        save();
    }

    void disableRemovedBoost() {
        if(folder==null)return;
        load();
        if(values.containsKey("adreno_turbo") || new File(folder,"adreno_turbo").exists()) {
            updateValue("adreno_turbo",null);save();
        }
    }

    void setOn(String name, boolean on) {
        set(name, on ? "1" : null);
    }

    // Everything back to the defaults: the ini goes, and so do the old empty files of the given switches.
    void reset(String[] oldFiles) {
        values.clear();
        if (folder == null) return;
        new File(folder, NAME).delete();
        for (String name : oldFiles) new File(folder, name).delete();
    }

    // The driver variables (Debug → Driver environment) as NAME=value, from their "env.NAME" lines.
    List<String> env() {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, String> e : values.entrySet())
            if (e.getKey().startsWith("env.")) out.add(e.getKey().substring(4) + "=" + e.getValue());
        return out;
    }

    void setEnv(List<String> list) {
        load();
        values.keySet().removeIf(k -> k.startsWith("env."));
        for (String l : list) {
            int eq = l.indexOf('=');
            if (eq > 0) values.put("env." + l.substring(0, eq).trim(), l.substring(eq + 1).trim());
        }
        save();
    }

    boolean removeSystemMemoryOverride() {
        String key = "env.TU_DEBUG";
        String value = get(key);
        if (value == null) return true;
        List<String> tokens = new ArrayList<>();
        boolean removed = false;
        for (String token : value.split(",")) {
            token = token.trim();
            if (token.equals("sysmem")) removed = true;
            else if (!token.isEmpty()) tokens.add(token);
        }
        if (!removed) return true;
        String expected = String.join(",", tokens);
        set(key, expected);
        load();
        return expected.isEmpty() ? get(key) == null : expected.equals(get(key));
    }

    // driver_env.txt from earlier builds: its variables go into the ini.
    private void migrateDriverEnv() {
        File old = new File(folder, "driver_env.txt");
        if (!old.isFile()) return;
        try {
            List<String> list = env();
            for (String line : Files.readAllLines(old.toPath(), StandardCharsets.UTF_8)) {
                String l = line.trim();
                if (!l.isEmpty() && !l.startsWith("#") && l.indexOf('=') > 0) list.add(l);
            }
            setEnv(list);
            old.delete();
        } catch (IOException ignored) {
            // (unreadable: left where it is)
        }
    }

    private void save() {
        if (folder == null) return;
        StringBuilder out = new StringBuilder(HEADER).append('\n');
        for (Map.Entry<String, String> e : values.entrySet()) out.append(e.getKey()).append(" = ").append(e.getValue()).append('\n');
        File tmp = new File(folder, NAME + ".tmp");
        try {
            Files.write(tmp.toPath(), out.toString().getBytes(StandardCharsets.UTF_8));
            Files.move(tmp.toPath(), new File(folder, NAME).toPath(), StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException ignored) {
            // (storage refused: the row shows the old value next time)
            tmp.delete();
        }
    }
}
