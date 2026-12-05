package io.github.iamwilmar.mhriseport;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Typeface;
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
    private static final int PANEL = 0x95090B1C, ROW = 0x40101732, EDGE = 0x665E6A9A;
    private static final int GOLD = 0xFFB8CDFF, CREAM = 0xFFF0EFF7, DIM = 0xFFB5B4C8;
    private static final int GOOD = 0xFFC1D6CF, ALERT = 0xFFFFA6A6;

    private File browsing;      // the browser's folder; null: the list of storages
    private boolean forData;    // what the browser is choosing
    private boolean inBrowser;
    private boolean shown, waitingAccess, dataSetupFailed;
    private boolean scanning;
    private AlertDialog busyDialog;
    private Re6LauncherArt launcherArt;
    private boolean chinese;
    private DumpScanner.Result found;  // the game files of the game folder, once scanned

    private LinearLayout body, buttons;
    private TextView status, selectedDriverLine, selectedPresetLine;
    private boolean homePage;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        chinese = SettingsMenu.usesChinese(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if(launcherArt!=null)launcherArt.setRunning(true);
        if (!Environment.isExternalStorageManager()) {
            if (!shown) { shown=true; showHome(); }
            return;
        }
        if (shown && !waitingAccess) {
            if (selectedDriverLine != null) selectedDriverLine.setText(driverSummary());
            if (selectedPresetLine != null) selectedPresetLine.setText(presetSummary());
            return;
        }
        boolean requested=waitingAccess;
        waitingAccess=false;
        shown=true;
        File data=saved(DATA_FILE);
        DumpScanner.Result cached=data!=null ? DumpScanner.load(data) : null;
        if(cached!=null) {
            found=cached;
            new File(data,"elegir_carpeta").delete();
            new File(getFilesDir(),"ultimo_arranque.txt").delete();
        }
        showHome();
        if(requested && !readyToPlay()) chooseGameFolder();
        else if(cached==null && !scanning) {
            File game=gameFolder();
            if(game!=null && game.isDirectory())scan(game);
        }
    }

    @Override protected void onPause(){
        if(launcherArt!=null)launcherArt.setRunning(false);
        super.onPause();
    }

    @Override
    @SuppressWarnings("deprecation")  // still delivered with targetSdk 33; a controller sends BACK with B
    public void onBackPressed() {
        super.onBackPressed();
    }

    // ---- the pages ------------------------------------------------------------------------------------------------------

    private String tr(String english, String simplifiedChinese) {
        return SettingsMenu.localize(this, english, simplifiedChinese);
    }

    private void requestFileAccess() {
        new AlertDialog.Builder(this,android.app.AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("Acesso aos arquivos")
                .setMessage("Permita o acesso aos arquivos para localizar a pasta com ExeFS e RomFS. O launcher continuará nesta tela.")
                .setNegativeButton("Cancelar",null)
                .setPositiveButton("Permitir",(dialog,which)->{
                    waitingAccess=true;
                    try {
                        startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                Uri.parse("package:"+getPackageName())));
                    } catch(ActivityNotFoundException e) {
                        startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                    }
                }).show();
    }

    private boolean readyToPlay() {
        if(!Environment.isExternalStorageManager() || dataSetupFailed || found==null || !found.ready())return false;
        File data=saved(DATA_FILE);
        return data!=null && data.isDirectory() && new File(found.exefs).isDirectory()
                && new File(found.romfs).isDirectory();
    }

    private void chooseGameFolder() {
        if(scanning)return;
        if(!Environment.isExternalStorageManager()){requestFileAccess();return;}
        File game=gameFolder();
        showBrowser(game!=null && game.isDirectory()?game:Environment.getExternalStorageDirectory(),false);
    }

    // Modal directory picker. The main scene stays behind it; no setup activity or wizard.
    private void showBrowser(File dir,boolean data) {
        if(scanning || isFinishing() || isDestroyed())return;
        List<File> destinations=new ArrayList<>();
        List<String> labels=new ArrayList<>();
        if(dir==null) {
            StorageManager manager=getSystemService(StorageManager.class);
            if(manager!=null)for(StorageVolume volume:manager.getStorageVolumes()){
                File f=volume.getDirectory();
                if(f!=null){destinations.add(f);labels.add(volume.getDescription(this));}
            }
        } else {
            destinations.add(parentOf(dir));labels.add("‹  Pasta anterior");
            File[] subs=dir.listFiles(File::isDirectory);
            if(subs!=null){
                Arrays.sort(subs,(x,y)->x.getName().compareToIgnoreCase(y.getName()));
                for(File sub:subs)if(!sub.getName().startsWith(".")){
                    destinations.add(sub);labels.add("›  "+sub.getName());
                }
            }
        }
        AlertDialog.Builder picker=new AlertDialog.Builder(this,android.app.AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle(dir==null?"Armazenamento":dir.getPath())
                .setItems(labels.toArray(new String[0]),(dialog,index)->showBrowser(destinations.get(index),data))
                .setNegativeButton("Cancelar",null);
        if(dir!=null) {
            picker.setPositiveButton("Usar esta pasta",(dialog,index)->{
                if(data)useDataFolder(dir);else scan(dir);
            });
            picker.setNeutralButton("Discos",(dialog,index)->showBrowser(null,data));
        }
        picker.show();
    }

    private void showBusy(String title,String what) {
        scanning=true;
        LinearLayout content=new LinearLayout(this);
        content.setOrientation(LinearLayout.HORIZONTAL);
        content.setGravity(Gravity.CENTER_VERTICAL);
        content.setPadding(dp(22),dp(18),dp(22),dp(18));
        content.addView(new android.widget.ProgressBar(this),new LinearLayout.LayoutParams(dp(36),dp(36)));
        TextView label=text(what,13,CREAM,false);
        label.setPadding(dp(14),0,0,0);
        content.addView(label,new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1));
        busyDialog=new AlertDialog.Builder(this,android.app.AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle(title).setView(content).setCancelable(false).create();
        busyDialog.show();
    }

    private void finishBusy() {
        scanning=false;
        if(busyDialog!=null){busyDialog.dismiss();busyDialog=null;}
    }

    // ---- the game folder ------------------------------------------------------------------------------------------------

    private void scan(File dir) {
        showBusy(tr("CHECKING GAME FILES…", "正在检查游戏文件…"), dir.getPath());
        new Thread(() -> {
            DumpScanner.Result r;
            try { r=DumpScanner.scan(dir); }
            catch(RuntimeException e) {
                runOnUiThread(()->{
                    finishBusy();
                    if(!isFinishing()&&!isDestroyed())showResult(()->"Não foi possível verificar a pasta: "+e.getMessage(),ALERT);
                });
                return;
            }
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
                finishBusy();
                if(isFinishing()||isDestroyed())return;
                if(failure!=null){
                    dataSetupFailed=true;
                    showResult(()->"Não foi possível salvar a pasta: "+failure,ALERT);
                }else if(!r.ready()){
                    // An invalid replacement must not discard a previously valid installation.
                    if(found==null || !found.ready())found=r;
                    showResult(()->"Pasta inválida. Selecione a pasta que contém ExeFS e RomFS.",ALERT);
                }else{
                    found=r;dataSetupFailed=false;showResult();
                }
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
                finishBusy();
                if(isFinishing()||isDestroyed())return;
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

    private void showResult(Supplier<String> message,int color) {
        inBrowser=false;browsing=null;
        showHome();
        if(message!=null)say(message.get(),color);
    }

    private void showLauncherSettings(){
        File data=saved(DATA_FILE);
        if(!readyToPlay() || data==null){
            new AlertDialog.Builder(this,android.app.AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                    .setTitle("Configurações").setMessage("Selecione os arquivos do jogo primeiro.")
                    .setNegativeButton("Fechar",null)
                    .setPositiveButton("Selecionar pasta",(d,w)->chooseGameFolder()).show();
            return;
        }
        final Ini ini=new Ini(data);
        final int current=ini.graphicsPreset();
        final String[] options={"Baixo  ·  540p","Médio  ·  720p","Alto  ·  1080p"};
        new AlertDialog.Builder(this,android.app.AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("Qualidade gráfica")
                .setSingleChoiceItems(options,current-1,(d,which)->{
                    ini.applyGraphicsPreset(which+1);
                    if(selectedPresetLine!=null)selectedPresetLine.setText(presetSummary());
                    d.dismiss();
                }).setNegativeButton("Fechar",null)
                .setNeutralButton("Pasta de dados",(d,w)->showBrowser(data,true))
                .show();
    }

    private void showHome(){
        page("MENU PRINCIPAL", "", this::showHome);
        buttons.setVisibility(View.GONE);

        // One composition, two balanced regions. No card or frame behind the menu.
        LinearLayout stage=new LinearLayout(this);
        stage.setOrientation(LinearLayout.HORIZONTAL);
        stage.setGravity(Gravity.CENTER_VERTICAL);
        stage.setPadding(dp(8),dp(6),dp(8),dp(6));
        body.addView(stage,new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout identity=new LinearLayout(this);
        identity.setOrientation(LinearLayout.VERTICAL);
        identity.setGravity(Gravity.CENTER);
        identity.setPadding(dp(6),0,dp(12),0);
        stage.addView(identity,new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1.05f));
        View six=new Re6LauncherArt.Emblem(this);
        int logoHeight=Math.min(dp(124),Math.max(dp(66),getResources().getDisplayMetrics().heightPixels/3));
        identity.addView(six,new LinearLayout.LayoutParams(logoHeight*3/5,logoHeight));
        TextView brand=text("RESIDENT EVIL",25,CREAM,false);
        brand.setGravity(Gravity.CENTER);
        brand.setLetterSpacing(.08f);
        brand.setIncludeFontPadding(false);
        brand.setShadowLayer(dp(4),0,0,0xFF485BC1);
        identity.addView(brand,new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView edition=text("R E C O M P",10,DIM,false);
        edition.setTypeface(Typeface.DEFAULT);
        edition.setGravity(Gravity.CENTER);
        edition.setPadding(0,dp(7),0,0);
        identity.addView(edition);

        buttons=new LinearLayout(this);
        buttons.setOrientation(LinearLayout.VERTICAL);
        buttons.setGravity(Gravity.START);
        buttons.setPadding(0,dp(3),dp(6),0);
        stage.addView(buttons,new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1f));

        TextView menuLabel=text("RESIDENT EVIL 6  /  RECOMP",10,GOLD,false);
        menuLabel.setLetterSpacing(.14f);
        menuLabel.setPadding(dp(16),0,0,dp(6));
        buttons.addView(menuLabel);
        Button play=action("JOGAR",true,v->{if(readyToPlay())startGame();else chooseGameFolder();});
        action("CONFIGURAÇÕES",false,v->showLauncherSettings());
        action("DRIVER GRÁFICO",false,v->startActivity(new Intent(this,DriverActivity.class)));
        action("PASTA DO JOGO",false,v->chooseGameFolder());
        action("SAIR",false,v->finish());

        LinearLayout meta=new LinearLayout(this);
        meta.setOrientation(LinearLayout.VERTICAL);
        meta.setPadding(dp(16),dp(12),dp(6),0);
        selectedDriverLine=text(driverSummary(),10,DIM,false);
        selectedDriverLine.setTypeface(Typeface.DEFAULT);
        meta.addView(selectedDriverLine);
        selectedPresetLine=text(presetSummary(),10,readyToPlay()?DIM:ALERT,false);
        selectedPresetLine.setTypeface(Typeface.DEFAULT);
        selectedPresetLine.setPadding(0,dp(3),0,0);
        meta.addView(selectedPresetLine);
        buttons.addView(meta);
        if(readyToPlay())play.requestFocus();
        else {View folder=buttons.getChildAt(4);if(folder!=null)folder.requestFocus();}
        if(launcherArt!=null){launcherArt.bind(body,six);launcherArt.highlight(play);}
    }

    private String presetSummary() {
        // Informational only: an unavailable configuration must never prevent the launcher opening.
        if(!Environment.isExternalStorageManager())return "Permissão de arquivos necessária";
        if(!readyToPlay())return "Selecione a pasta do jogo";
        try {
            File data=saved(DATA_FILE);
            if(data!=null && data.isDirectory()) {
                String[] names={"Personalizado","Baixo","Médio","Alto"};
                int preset=new Ini(data).graphicsPreset();
                return "Preset: "+names[preset]+"  •  Arquivos verificados";
            }
        } catch(RuntimeException ignored) { }
        return "Arquivos do jogo localizados";
    }

    private android.graphics.drawable.GradientDrawable glassPanel(int fill) {
        android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(10));
        d.setStroke(dp(1),0x685B73AE);
        return d;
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
            launchIni.disableRemovedBoost();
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
        selectedPresetLine = null;
        int pad = dp(14);
        LinearLayout whole = new LinearLayout(this);
        whole.setOrientation(LinearLayout.VERTICAL);
        if(launcherArt!=null)launcherArt.setRunning(false);
        boolean home="MENU PRINCIPAL".equals(title);
        homePage=home;
        launcherArt=new Re6LauncherArt(this,home);
        whole.setBackground(launcherArt);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.VERTICAL);
        top.setPadding(pad * 2, dp(5), pad * 2, dp(2));
        LinearLayout identity = new LinearLayout(this);
        identity.setGravity(Gravity.CENTER_VERTICAL);
        identity.setOrientation(LinearLayout.HORIZONTAL);
        TextView brand = text("RESIDENT EVIL", 26, CREAM, false);
        brand.setTypeface(Typeface.SERIF);
        brand.setLetterSpacing(.105f);
        brand.setIncludeFontPadding(false);
        brand.setShadowLayer(dp(6), 0, 0, 0xFF5369E0);
        View six = new Re6LauncherArt.Emblem(this);
        identity.addView(brand);
        LinearLayout.LayoutParams sixSize=new LinearLayout.LayoutParams(dp(44),dp(51));
        sixSize.leftMargin=dp(8);identity.addView(six,sixSize);
        identity.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
        identity.addView(text("RECOMP  •  " + Game.VERSION,11,DIM,false));
        launcherArt.bind(whole,home ? null : six);
        top.addView(identity);
        top.addView(divider(home ? 0x887E96D4 : EDGE));
        TextView t = text(title.toUpperCase(java.util.Locale.ROOT), 15, GOLD, false);
        t.setLetterSpacing(.13f);
        if(!home)top.addView(t);
        TextView i = text(intro, 12, DIM, false);
        i.setPadding(0, dp(2), 0, 0);
        if(!home)top.addView(i);
        if(!home)whole.addView(top);

        ScrollView scroll = new ScrollView(this);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(pad * 2, 0, pad * 2, pad);
        if(home){scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);body.setGravity(Gravity.CENTER_VERTICAL);}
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
        buttons.setBackgroundColor(0x70040612);
        if(!home)whole.addView(divider(EDGE));
        whole.addView(buttons);

        whole.setOnApplyWindowInsetsListener((v, insets) -> {  // (the buttons stay above the system's bar)
            v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });
        setContentView(whole);
        launcherArt.setRunning(true);
        // Keep the main scene stable when a dialog closes; no full-window fade.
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
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        b.setTypeface(Typeface.SERIF);
        b.setLetterSpacing(.075f);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setStateListAnimator(null);
        b.setDefaultFocusHighlightEnabled(false);
        b.setBackgroundTintList(null);
        b.setBackground(Re6LauncherArt.selection(main && !homePage,true));
        if(homePage){
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP,16);
            b.setTextColor(0xFFBFC1D7);
            b.setDefaultFocusHighlightEnabled(false);
            b.setFocusable(true);
            b.setFocusableInTouchMode(true);
        }
        b.setOnFocusChangeListener((v,focused)->{
            if(homePage) {
                b.setTextColor(focused ? 0xFFF4F8FF : 0xFFBFC1D7);
                b.setShadowLayer(dp(focused ? 5 : 1),0,0,0xFF5369E0);
            }
            if(focused)v.playSoundEffect(android.view.SoundEffectConstants.NAVIGATION_DOWN);
        });
        b.setShadowLayer(dp(3), 0, 0, 0xFF5369E0);
        b.setPadding(dp(12), 0, dp(12), 0);
        b.setSingleLine(homePage);
        if(homePage)b.setEllipsize(android.text.TextUtils.TruncateAt.END);
        b.setOnClickListener(click);
        boolean vertical = buttons.getOrientation() == LinearLayout.VERTICAL;
        if (vertical) b.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        LinearLayout.LayoutParams lp = vertical
                ? new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(homePage ? 40 : 44))
                : new LinearLayout.LayoutParams(0, dp(46), main ? 1.4f : 1f);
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
        p.setBackground(glassPanel(PANEL));
        p.setPadding(dp(14), dp(8), dp(14), dp(10));
        if (heading != null) {
            p.addView(technical(heading, 13, GOLD));
            p.addView(divider(EDGE));
        }
        boolean vertical = parent.getOrientation() == LinearLayout.VERTICAL;
        LinearLayout.LayoutParams lp = vertical
                ? new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                : new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1);
        if (vertical) lp.topMargin = dp(6);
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
        t.setBackground(Re6LauncherArt.selection(false));
        t.setDefaultFocusHighlightEnabled(false);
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
        t.setTypeface(Typeface.create("serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        return t;
    }

    private TextView technical(String label, int sp, int color) {
        TextView t = text(label, sp, color, true);
        t.setTypeface(Typeface.SERIF);
        t.setLetterSpacing(.08f);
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

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }
}
