package io.github.iamwilmar.mhriseport;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import android.provider.Settings;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

// The start screen. The first time it asks for the files permission and two folders:
//   - the game folder, where the user copied the game files (ExeFS and RomFS already extracted on their own console, and
//     any DLC). DumpScanner checks what's there; the app only reads it, so it can be anywhere, even read-only.
//   - the data folder, the port's own: saves, the shader cache, log.txt, the settings switches. It can be the game folder
//     itself (how older versions worked) or any other. Where the game files are goes in its rutas.txt (rutas.h).
// files/game_folder.txt and files/carpeta.txt remember them; the game (GameActivity, a NativeActivity: libnier.so) reads
// the data folder from carpeta.txt. Without game_folder.txt (an install from before), the game folder is the data folder.
// After that, the operations launcher offers an explicit Start action. The app decrypts nothing and takes no NSP/XCI.
// Looks like the in-game settings menu: dark glass panels, accent outlines, light headings. Every page is the same frame: a title
// and a line under it, the page itself (scrolls), a status line and the buttons at the bottom, above the system's bar.
// With a controller: the d-pad moves the focus and A presses (Android turns A into DPAD_CENTER).
public final class SetupActivity extends Activity {

    private static final String GAME_FILE = "game_folder.txt", DATA_FILE = "carpeta.txt";

    // (the names are roles, as in SettingsMenu: WINE the page, PANEL a box, ROW a row, LIT a focused row, BRONZE a
    // chosen fill)
    private static final int PANEL = 0xE60C1822, ROW = 0xEE152733, LIT = 0xFF294B5A;
    private static final int BRONZE = 0xF0192C38, EDGE = 0xFF456674, GOLD = 0xFF8ED5E1;
    private static final int CREAM = 0xFFF1F4F1, DIM = 0xFFB4C7CF, GOOD = 0xFF9BD9BD, ALERT = 0xFFFFA383;
    private static final int CRIMSON = 0xFFB84E51, AMBER = 0xFFE6B77C;

    private File browsing;      // the browser's folder; null: the list of storages
    private boolean forData;    // what the browser is choosing
    private boolean inBrowser;
    private boolean shown, waitingAccess, dataSetupFailed;
    private boolean chinese;
    private DumpScanner.Result found;  // the game files of the game folder, once scanned

    private LinearLayout body, buttons;
    private TextView status, selectedDriverLine;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        chinese = SettingsMenu.usesChinese(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!Environment.isExternalStorageManager()) {
            showPermission();
            shown = false;
            return;
        }
        if (shown) {
            if (selectedDriverLine != null) selectedDriverLine.setText(driverSummary());
            return;
        }  // coming back from the background does not rescan game files
        shown = true;
        File data = saved(DATA_FILE);
        DumpScanner.Result saved = data != null ? DumpScanner.load(data) : null;
        if (saved != null) {
            found = saved;
            // Always show the operations launcher, including after the initial setup.
            new File(data, "elegir_carpeta").delete();
            new File(getFilesDir(), "ultimo_arranque.txt").delete();
            showResult();
            return;
        }
        File game = gameFolder();
        if (game != null && game.isDirectory()) scan(game);  // something moved since last time
        else if (waitingAccess) showBrowser(null, false);  // (back from the permission screen with it on)
        else showWelcome();
        waitingAccess = false;
    }

    @Override
    @SuppressWarnings("deprecation")  // still delivered with targetSdk 33; a controller sends BACK with B
    public void onBackPressed() {
        if (inBrowser && browsing != null) showBrowser(parentOf(browsing), forData);
        else if (inBrowser && found != null && found.ready()) showResult();
        else super.onBackPressed();
    }

    // ---- the pages ------------------------------------------------------------------------------------------------------

    private String tr(String english, String simplifiedChinese) {
        return SettingsMenu.localize(this, english, simplifiedChinese);
    }

    private void showPermission() {
        inBrowser = false;
        page(tr("FILE ACCESS", "文件访问权限"),
                tr("Allow file access in Android settings, then return here to choose your game folder.",
                   "请在系统设置中开启“允许访问所有文件”，再返回此处选择游戏文件夹。"), this::showPermission);
        gameGuide();
        Button grant = action(tr("Open permission settings", "打开权限设置"), true, v -> {
            waitingAccess = true;
            say(tr("Allow access to all files, then return here.", "开启“允许访问所有文件”后返回此处。"), GOLD);
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
            } catch (ActivityNotFoundException e) {
                startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            }
        });
        action(tr("Exit", "退出"), false, v -> finish());
        grant.requestFocus();
    }

    private void showWelcome() {
        inBrowser = false;
        page(tr("GAME FILES", "游戏文件"),
                tr("Choose the folder containing your extracted ExeFS and RomFS. The game reads the files in place.",
                   "请选择包含已提取的 ExeFS 和 RomFS 的文件夹。游戏会直接从这里读取文件。"), this::showWelcome);
        gameGuide();
        Button pick = action(tr("Choose game folder", "选择游戏文件夹"), true, v -> showBrowser(Environment.getExternalStorageDirectory(), false));
        action(tr("GPU driver", "GPU 驱动"), false, v -> startActivity(new Intent(this, DriverActivity.class)));
        action(tr("Exit", "退出"), false, v -> finish());
        pick.requestFocus();
    }

    // What the game folder has to look like, and what each part is
    private void gameGuide() {
        LinearLayout cols = columns();
        LinearLayout left = panel(cols, tr("EXAMPLE FOLDER", "游戏文件夹示例"));
        left.addView(tree(new String[] {
            tr("Your game folder", "游戏文件夹"),
            "├─ exefs",
            "│    main, main.npdm",
            "│    rtld, sdk, subsdk0",
            "├─ romfs",
            "│    " + Game.ROMFS_MARKER,
            Game.UPDATE_MARKER != null ? "│    … " + Game.UPDATE_MARKER : "│    …",
            tr("└─ DLC (optional)", "└─ DLC（可选）"),
            tr("     <title ID>/romfs", "     <标题 ID>/romfs"),
        }, 0, 1, 4, 7));
        LinearLayout right = column(cols, tr("GAME VERSION " + Game.VERSION, "游戏版本 " + Game.VERSION));
        right.addView(notes(tr((Game.UPDATE_MARKER == null ? "Use the base game's ExeFS and RomFS, or both from the 1.0.2 update (the RomFS with the update applied).\n\n"
                        : "Use the ExeFS from this update and the base RomFS with the update applied.\n\n")
                        + "Setup searches the folder you choose and its subfolders. Keep each DLC’s title ID in its folder name.\n\n"
                        + "Saves and settings are configured automatically.",
                (Game.UPDATE_MARKER == null ? "请使用本体的 ExeFS 和 RomFS，或者都用 1.0.2 更新版的（RomFS 要合并更新）。\n\n" : "请使用此版本的 ExeFS，以及已合并此更新的完整 RomFS。\n\n")
                        + "程序会检查所选文件夹及其子文件夹。若有 DLC，请保留文件夹名称中的标题 ID。\n\n"
                        + "存档和设置文件夹将自动配置。")));
    }

    // ---- the folder browser ---------------------------------------------------------------------------------------------

    private void showBrowser(File dir, boolean data) {
        inBrowser = true;
        browsing = dir;
        forData = data;
        page(data ? tr("DATA FOLDER", "数据文件夹") : tr("CHOOSE YOUR GAME FOLDER", "选择游戏文件夹"),
                data ? tr("Choose a writable folder for your saves, shader cache, log and settings.",
                          "请选择一个可写入的文件夹，用于存放存档、着色器缓存、日志和设置。")
                     : tr("Open the folder containing ExeFS and RomFS, then select “Use this folder”.",
                          "打开包含 ExeFS 和 RomFS 的文件夹，然后选择“使用此文件夹”。"),
                () -> showBrowser(dir, data));
        LinearLayout where = panel(body, tr("CURRENT FOLDER", "当前文件夹"));
        TextView path = text(dir == null ? tr("Storage", "存储设备") : dir.getPath(), 14, GOLD, true);
        path.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        where.addView(path);
        if (dir == null) {
            for (StorageVolume volume : getSystemService(StorageManager.class).getStorageVolumes()) {
                File d = volume.getDirectory();
                if (d != null) item(where, "[DISCO]  " + volume.getDescription(this), v -> showBrowser(d, data));
            }
        } else {
            item(where, tr("⬆   Up", "⬆   上一级"), v -> showBrowser(parentOf(dir), data));
            if (!data) item(where, tr("Storage locations", "存储位置"), v -> showBrowser(null, false));
            File[] subs = dir.listFiles(File::isDirectory);
            int n = 0;
            if (subs != null) {
                Arrays.sort(subs, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
                for (File sub : subs) {
                    if (sub.getName().startsWith(".")) continue;
                    item(where, "»  " + sub.getName(), v -> showBrowser(sub, data));
                    n++;
                }
            }
            if (n == 0) where.addView(notes(tr("No subfolders", "没有子文件夹")));
        }
        Button first = null;
        if (dir != null) {
            first = action(tr("Use this folder", "使用此文件夹"), true, v -> {
                if (data) useDataFolder(dir);
                else scan(dir);
            });
            if (data) action(tr("New folder here", "新建文件夹"), false, v -> {
                File fresh = new File(dir, "RE6 port");
                for (int k = 2; fresh.exists() && !fresh.isDirectory(); k++) fresh = new File(dir, "RE6 port " + k);
                if (fresh.isDirectory() || fresh.mkdirs()) showBrowser(fresh, true);
                else say(tr("Could not create a folder in ", "无法在此位置新建文件夹：") + dir.getPath(), ALERT);
            });
        }
        boolean back = found != null && found.ready();
        action(back ? tr("Cancel", "取消") : tr("Exit", "退出"), false, v -> {
            if (back) showResult();
            else finish();
        });
        if (where.getChildCount() > 1) where.getChildAt(1).requestFocus();
        else if (first != null) first.requestFocus();
    }

    private void showBusy(String title, String what) {
        inBrowser = false;
        page(title, what, null);
        LinearLayout p = panel(body, null);
        p.addView(new android.widget.ProgressBar(this));
    }

    // ---- the game folder ------------------------------------------------------------------------------------------------

    private void scan(File dir) {
        showBusy(tr("CHECKING GAME FILES…", "正在检查游戏文件…"), dir.getPath());
        new Thread(() -> {
            DumpScanner.Result r = DumpScanner.scan(dir);
            String error = null;
            if (r.ready()) {
                try {
                    File data = automaticDataFolder(dir);
                    DumpScanner.writePaths(data, r);
                    write(DATA_FILE, data);
                    write(GAME_FILE, dir);
                } catch (IOException | SecurityException e) {
                    error = e.toString();
                }
            }
            String failure = error;
            runOnUiThread(() -> {
                found = r;
                dataSetupFailed = failure != null;
                if (failure != null) showResult(() -> tr("Could not save the folder selection. ", "无法保存所选文件夹。") + failure, ALERT);
                else showResult();
            });
        }, "FindGame").start();
    }

    // One folder selection. Keep an existing data path and legacy saves intact.
    private File automaticDataFolder(File game) throws IOException {
        File previous = saved(DATA_FILE);
        if (previous != null && previous.isDirectory()) {
            verifyWritable(previous);
            return previous;
        }
        if (new File(game, "save").isDirectory() || new File(game, "save.bak").isDirectory()
                || new File(game, Ini.NAME).isFile()) {
            verifyWritable(game);
            return game;
        }
        File local = new File(game, "RE6-data");
        try {
            verifyWritable(local);
            return local;
        } catch (IOException | SecurityException e) {
            File fallback = new File(Environment.getExternalStorageDirectory(), "RE6 Opt Test");
            verifyWritable(fallback);
            return fallback;
        }
    }

    private static void verifyWritable(File dir) throws IOException {
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot create " + dir);
        File probe = File.createTempFile(".re6-write-", ".tmp", dir);
        if (!probe.delete()) throw new IOException("Cannot remove write test in " + dir);
    }

    // ---- the data folder ------------------------------------------------------------------------------------------------

    private void useDataFolder(File dir) {
        File old = saved(DATA_FILE);
        if (old != null && (sameFolder(old, dir) || !old.isDirectory())) old = null;
        showBusy(old != null ? tr("COPYING SAVES…", "正在复制存档…") : tr("SETTING UP…", "正在设置…"), dir.getPath());
        final File from = old;
        final DumpScanner.Result r = found;
        new Thread(() -> {
            String error = null;
            Supplier<String> note = null;
            try {
                if (r == null || !r.ready()) throw new IOException(tr("Choose a valid game folder first.", "请先选择有效的游戏文件夹。"));
                if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException(tr("Could not create the folder.", "无法创建文件夹。"));
                if (from != null) note = copyPortFiles(from, dir, r);
                DumpScanner.writePaths(dir, r);
                write(DATA_FILE, dir);
            } catch (IOException e) {
                error = e.toString();
            }
            String failure = error;
            Supplier<String> done = note;
            runOnUiThread(() -> {
                if (failure != null) showResult(() -> tr("Could not use ", "无法使用文件夹 ") + dir + " — " + failure, ALERT);
                else showResult(done, GOLD);
            });
        }, "DataFolder").start();
    }

    // The old data folder's contents, copied (not moved) to the new one: everything except the game files themselves.
    // A folder that already has saves keeps them: nothing is copied over them.
    private Supplier<String> copyPortFiles(File from, File to, DumpScanner.Result r) throws IOException {
        if (new File(to, "save").isDirectory())
            return () -> tr("Using the saves already in ", "已使用这里的现有存档：") + to;
        List<String> game = new ArrayList<>();
        game.add(r.exefs);
        game.add(r.romfs);
        game.addAll(r.dlc.values());
        File[] items = from.listFiles();
        if (items == null) return null;
        int copied = 0;
        for (File item : items) {
            String name = item.getName();
            if (name.equals("rutas.txt") || name.equals("rutas.txt.tmp") || name.equals("elegir_carpeta")) continue;
            if (holdsGame(item, game)) continue;
            copy(item, new File(to, name));
            copied++;
        }
        return copied == 0 ? null
                : () -> tr("Saves and settings copied. The originals are in ", "存档和设置已复制。原文件仍位于 ") + from;
    }

    // Is this a game folder, or one with game files somewhere inside?
    private static boolean holdsGame(File item, List<String> game) {
        String path = canonical(item);
        for (String g : game) {
            if (g == null) continue;
            String gp = canonical(new File(g));
            if (gp.equals(path) || gp.startsWith(path + File.separator)) return true;
        }
        return false;
    }

    private static void copy(File from, File to) throws IOException {
        if (from.isDirectory()) {
            if (!to.isDirectory() && !to.mkdirs()) throw new IOException("can't make " + to);
            File[] items = from.listFiles();
            if (items == null) return;
            for (File item : items) copy(item, new File(to, item.getName()));
        } else {
            Files.copy(from.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.COPY_ATTRIBUTES);
        }
    }

    // ---- what's chosen --------------------------------------------------------------------------------------------------

    private void showResult() {
        showResult(null, GOLD);
    }

    private void showResult(Supplier<String> message, int color) {
        inBrowser = false;
        browsing = null;
        DumpScanner.Result r = found != null ? found : new DumpScanner.Result();
        File game = gameFolder(), data = saved(DATA_FILE);
        boolean dataOk = data != null && data.isDirectory();
        boolean ready = r.ready() && dataOk && !dataSetupFailed;
        page("CENTRAL DE OPERAÇÕES",
                ready ? "SISTEMA PRONTO  /  Arquivos verificados. Aguardando início da missão."
                      : "ATENÇÃO  /  Verifique os itens assinalados antes de iniciar.",
                () -> showResult(message, color));
        LinearLayout cols = columns();

        LinearLayout left = panel(cols, "01  /  ARQUIVOS DA MISSÃO");
        left.addView(pathLine(game != null ? game.getPath() : tr("None selected", "尚未选择")));
        left.addView(check(r.exefs != null, r.exefs != null ? tr("Game version ", "游戏版本 ") + Game.VERSIONS[Math.max(r.exefsVersion, 0)]
                : r.exefsProblem != null ? r.exefsProblem.text(chinese)
                : tr("ExeFS not found. Look for the folder with main and main.npdm.", "未找到 ExeFS。请检查是否包含 main 和 main.npdm。")));
        left.addView(check(r.romfs != null, r.romfs != null ? tr("Game RomFS", "游戏 RomFS")
                : r.romfsProblem != null ? r.romfsProblem.text(chinese) : tr("RomFS not found.", "未找到 RomFS。")));
        if (Game.DLC_MARKER != null) {
            left.addView(r.dlc.isEmpty() ? line(tr("·  No DLC (optional)", "·  未找到 DLC（可选）"), DIM)
                    : check(true, r.dlc.size() + tr(" DLC", " 个 DLC")));
            if (r.unknownDlc > 0)
                left.addView(line("·  " + r.unknownDlc + tr(" DLC skipped. Keep the title ID in each folder name.",
                        " 个 DLC 已跳过。请保留文件夹名称中的标题 ID。"), DIM));
        }

        LinearLayout right = panel(cols, "02  /  DADOS E RENDERIZAÇÃO");
        right.addView(pathLine(dataOk ? data.getPath() : tr("None selected", "尚未选择")));
        if (dataOk) {
            boolean same = game != null && sameFolder(game, data);
            right.addView(check(true, same ? tr("Saves, cache and log alongside game files", "存档、缓存和日志与游戏文件一起存放")
                    : tr("Saves, cache and log", "存档、缓存和日志")));
            right.addView(line(new File(data, "save").isDirectory() ? tr("·  Has saves", "·  已有存档")
                    : tr("·  No saves yet", "·  暂无存档"), DIM));
        } else {
            right.addView(check(false, tr("Select the game folder again to configure saves automatically.", "重新选择游戏文件夹以自动配置存档。")));
        }

        right.addView(divider(EDGE));
        right.addView(technical("DRIVER GRÁFICO", 11, AMBER));
        selectedDriverLine = line(driverSummary(), GOLD);
        right.addView(selectedDriverLine);

        Button first = null;
        if (ready) first = action("▶  INICIAR MISSÃO", true, v -> startGame());
        Button changeGame = action(r.ready() ? tr("Game folder", "游戏文件夹") : tr("Choose game folder", "选择游戏文件夹"), !r.ready(),
                v -> showBrowser(game != null && game.isDirectory() ? game : null, false));
        if (first == null) first = changeGame;
        action("DRIVER GRÁFICO", false, v -> startActivity(new Intent(this, DriverActivity.class)));
        action("SAIR", false, v -> finish());
        if (message != null) say(message.get(), color);
        first.requestFocus();
    }

    private String driverSummary() {
        String chosen = Drivers.chosen(this);
        String name = tr("System driver", "系统驱动");
        if (chosen != null) for (Drivers.Driver driver : Drivers.list(this)) {
            if (driver.dir.getName().equals(chosen)) { name = driver.name; break; }
        }
        return "VULKAN  /  " + name;
    }

    private void startGame() {
        File data = saved(DATA_FILE);
        if (data != null) {
            String migration = "scissoredClears:" + data.getAbsolutePath();
            SharedPreferences prefs = getPreferences(MODE_PRIVATE);
            if (!prefs.getBoolean(migration, false)) {
                if (!new Ini(data).removeSystemMemoryOverride()) {
                    showResult(() -> tr("Could not update TU_DEBUG in ", "无法更新 TU_DEBUG，文件为 ") + new File(data, Ini.NAME), ALERT);
                    return;
                }
                prefs.edit().putBoolean(migration, true).apply();
            }
            Ini launchIni = new Ini(data);
            launchIni.applyOptDisplayDefaults();
            launchIni.applyTextureStability(false, false);
            launchIni.applyRe6TextureDefault();
            if (isPocoF8Ultra()) {
                if (SettingsMenu.turnip(this)) launchIni.applyAdreno840Defaults();
                launchIni.applyA840SafeRender();
                launchIni.applyA840ShadowDefaults();
                launchIni.applyA840GeometryDefaults();
                launchIni.applyA840RefinedDefaults();
                launchIni.applyA840LightweightDiagnostics();
            }
            try {
                ModFiles.prepareForLaunch(data);
            } catch (IOException e) {
                showResult();
                android.widget.Toast.makeText(this, tr("Could not prepare PC mod patches: ", "无法准备 PC MOD 补丁：") + e.getMessage(),
                        android.widget.Toast.LENGTH_LONG).show();
                return;
            }
        }
        startActivity(new Intent(this, GameActivity.class));
        overridePendingTransition(0, 0);
        finish();
    }

    private static boolean isPocoF8Ultra() {
        String model = android.os.Build.MODEL.toLowerCase(java.util.Locale.ROOT);
        return model.contains("poco f8 ultra") || (android.os.Build.VERSION.SDK_INT >= 31
                && "SM8850".equalsIgnoreCase(android.os.Build.SOC_MODEL));
    }

    // ---- files/ ---------------------------------------------------------------------------------------------------------

    private File saved(String name) {
        try {
            String path = new String(Files.readAllBytes(new File(getFilesDir(), name).toPath())).trim();
            return path.isEmpty() ? null : new File(path);
        } catch (IOException e) {
            return null;
        }
    }

    private File gameFolder() {
        File game = saved(GAME_FILE);
        return game != null ? game : saved(DATA_FILE);
    }

    private void write(String name, File dir) throws IOException {
        try (FileWriter w = new FileWriter(new File(getFilesDir(), name))) {
            w.write(dir.getPath() + "\n");
        }
    }

    private static String canonical(File f) {
        try {
            return f.getCanonicalPath();
        } catch (IOException e) {
            return f.getAbsolutePath();
        }
    }

    private static boolean sameFolder(File a, File b) {
        return canonical(a).equals(canonical(b));
    }

    // Up one folder; from a storage's root, back to the list of storages.
    private File parentOf(File dir) {
        if (dir == null) return null;
        for (StorageVolume volume : getSystemService(StorageManager.class).getStorageVolumes())
            if (dir.equals(volume.getDirectory())) return null;
        return dir.getParentFile();
    }

    // ---- the frame ------------------------------------------------------------------------------------------------------

    // A new page: title, the line under it, an empty body, the status line and an empty row of buttons
    private void page(String title, String intro, Runnable redraw) {
        selectedDriverLine = null;
        int pad = dp(14);
        LinearLayout whole = new LinearLayout(this);
        whole.setOrientation(LinearLayout.VERTICAL);
        whole.setBackground(new Re6LauncherArt());

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.VERTICAL);
        top.setPadding(pad * 2, dp(6), pad * 2, dp(4));
        LinearLayout identity = new LinearLayout(this);
        identity.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout wordmark = new LinearLayout(this);
        wordmark.setOrientation(LinearLayout.VERTICAL);
        TextView overline = technical("BIOHAZARD  /  CENTRAL TÁTICA", 10, AMBER);
        wordmark.addView(overline);
        TextView brand = text("RESIDENT EVIL", 27, CREAM, true);
        brand.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        brand.setLetterSpacing(0.16f);
        brand.setIncludeFontPadding(false);
        wordmark.addView(brand);
        identity.addView(wordmark);
        TextView six = text("6", 45, GOLD, true);
        six.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC));
        six.setIncludeFontPadding(false);
        six.setPadding(dp(8), 0, dp(20), 0);
        identity.addView(six);
        View space = new View(this);
        identity.addView(space, new LinearLayout.LayoutParams(0, 1, 1));
        LinearLayout telemetry = new LinearLayout(this);
        telemetry.setOrientation(LinearLayout.VERTICAL);
        telemetry.setPadding(dp(10), dp(4), dp(10), dp(4));
        telemetry.setBackground(Re6LauncherArt.plate(0xD012232D, EDGE, GOLD, dp(1), dp(8)));
        telemetry.addView(technical("RECOMP  /  ARM64", 11, GOLD));
        telemetry.addView(technical("VULKAN  •  " + Game.VERSION, 10, DIM));
        identity.addView(telemetry);
        top.addView(identity);
        top.addView(divider(CRIMSON));
        LinearLayout heading = new LinearLayout(this);
        heading.setOrientation(LinearLayout.VERTICAL);
        heading.setPadding(0, dp(4), 0, dp(2));
        TextView t = text("»  " + title.toUpperCase(java.util.Locale.ROOT), 17, GOLD, true);
        t.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        t.setLetterSpacing(0.06f);
        heading.addView(t);
        TextView i = text(intro, 13, CREAM, false);
        i.setPadding(dp(12), 0, 0, 0);
        heading.addView(i);
        top.addView(heading);
        whole.addView(top);

        ScrollView scroll = new ScrollView(this);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(pad * 2, 0, pad * 2, pad);
        scroll.addView(body);
        whole.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        status = text("", 14, GOLD, false);
        status.setGravity(Gravity.CENTER);
        status.setPadding(pad * 2, dp(6), pad * 2, dp(6));
        status.setVisibility(View.GONE);
        whole.addView(status);

        buttons = new LinearLayout(this);
        buttons.setGravity(Gravity.CENTER);
        buttons.setPadding(pad, dp(4), pad, dp(6));
        buttons.setBackgroundColor(0xDF07131B);
        whole.addView(divider(EDGE));
        whole.addView(buttons);

        whole.setOnApplyWindowInsetsListener((v, insets) -> {  // (the buttons stay above the system's bar)
            v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });
        setContentView(whole);
    }

    private void say(String s, int color) {
        status.setText(s);
        status.setTextColor(color);
        status.setVisibility(View.VISIBLE);
    }

    // A button at the bottom; the main one in gold
    private Button action(String label, boolean main, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(label.toUpperCase(java.util.Locale.ROOT));
        b.setAllCaps(false);
        b.setTextColor(CREAM);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        b.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        b.setLetterSpacing(0.035f);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setStateListAnimator(null);
        b.setBackgroundTintList(null);
        b.setBackground(states(main ? 0xFF702B35 : BRONZE, main ? 0xFFAD4854 : LIT, 1, 8, main));
        b.setPadding(dp(12), 0, dp(12), 0);
        b.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(46), main ? 1.4f : 1f);
        lp.setMargins(dp(4), 0, dp(4), 0);
        buttons.addView(b, lp);
        return b;
    }

    // Two columns side by side in the body (a phone is in landscape here)
    private LinearLayout columns() {
        LinearLayout cols = new LinearLayout(this);
        cols.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        body.addView(cols, lp);
        return cols;
    }

    // A dark plate with a gold heading (none: just the plate), in the body or in a column
    private LinearLayout panel(LinearLayout parent, String heading) {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setBackground(Re6LauncherArt.plate(PANEL, EDGE, GOLD, dp(1), dp(11)));
        p.setPadding(dp(14), dp(8), dp(14), dp(10));
        if (heading != null) {
            p.addView(technical(heading, 13, GOLD));
            p.addView(divider(EDGE));
        }
        LinearLayout.LayoutParams lp = parent == body
                ? new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                : new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1);
        if (parent == body) lp.topMargin = dp(10);
        else if (parent.getChildCount() > 0) lp.leftMargin = dp(12);
        parent.addView(p, lp);
        return p;
    }

    // A column without a plate (the notes next to a panel)
    private LinearLayout column(LinearLayout parent, String heading) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(18), dp(10), 0, 0);
        c.addView(technical(heading, 13, GOLD));
        c.addView(divider(EDGE));
        parent.addView(c, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        return c;
    }

    // A folder in the browser: a row that lights up under the focus or the finger
    private void item(LinearLayout parent, String label, View.OnClickListener click) {
        TextView t = text(label, 15, CREAM, false);
        t.setPadding(dp(12), dp(10), dp(12), dp(10));
        t.setBackground(states(ROW, LIT, 1, 5, false));
        t.setFocusable(true);
        t.setClickable(true);
        t.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(4);
        parent.addView(t, lp);
    }

    // A folder tree: folders (the lines given) in gold, what's in them in cream
    private TextView tree(String[] lines, int... folders) {
        SpannableStringBuilder b = new SpannableStringBuilder();
        for (int i = 0; i < lines.length; i++) {
            int at = b.length();
            b.append(lines[i]).append(i + 1 < lines.length ? "\n" : "");
            boolean folder = false;
            for (int f : folders) folder |= f == i;
            b.setSpan(new ForegroundColorSpan(folder ? GOLD : CREAM), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        TextView t = new TextView(this);
        t.setText(b);
        t.setTypeface(Typeface.MONOSPACE);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        t.setPadding(0, dp(6), 0, 0);
        return t;
    }

    private TextView notes(String s) {
        TextView t = text(s, 14, CREAM, false);
        t.setPadding(0, dp(6), 0, 0);
        t.setLineSpacing(dp(2), 1);
        return t;
    }

    private TextView pathLine(String s) {
        TextView t = text(s, 13, DIM, false);
        t.setTypeface(Typeface.MONOSPACE);
        t.setPadding(0, dp(4), 0, dp(4));
        return t;
    }

    private TextView check(boolean ok, String s) {
        return line((ok ? "[OK]  " : "[!]  ") + s, ok ? GOOD : ALERT);
    }

    private TextView line(String s, int color) {
        TextView t = text(s, 14, color, false);
        t.setPadding(0, dp(4), 0, 0);
        return t;
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private TextView technical(String label, int sp, int color) {
        TextView t = text(label, sp, color, true);
        t.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        t.setLetterSpacing(0.035f);
        return t;
    }

    private View divider(int color) {
        View v = new View(this);
        v.setBackgroundColor(color);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        lp.setMargins(0, dp(4), 0, dp(4));
        v.setLayoutParams(lp);
        return v;
    }

    private StateListDrawable states(int fill, int lit, int strokeDp, int cutDp, boolean main) {
        StateListDrawable s = new StateListDrawable();
        int accent = main ? CRIMSON : GOLD;
        s.addState(new int[]{android.R.attr.state_pressed},
                Re6LauncherArt.plate(lit, CREAM, accent, dp(strokeDp + 1), dp(cutDp)));
        s.addState(new int[]{android.R.attr.state_focused},
                Re6LauncherArt.plate(lit, CREAM, accent, dp(strokeDp + 1), dp(cutDp)));
        s.addState(new int[0], Re6LauncherArt.plate(fill, main ? CRIMSON : EDGE, accent, dp(strokeDp), dp(cutDp)));
        return s;
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }
}
