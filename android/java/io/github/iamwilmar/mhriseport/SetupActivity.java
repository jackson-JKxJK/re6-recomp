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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

// One static setup screen: choose extracted game files and a writable data root.
// Existing installations keep their saved paths. Saves live in <data>/save.
public final class SetupActivity extends Activity {

    private static final String GAME_FILE = "game_folder.txt", DATA_FILE = "carpeta.txt";

    private static final int CREAM=0xFFF0EFF7, DIM=0xFFB5B4C8;
    private static final int GOLD=0xFFB8CDFF, ALERT=0xFFFFA6A6;
    private boolean shown, waitingAccess, pendingData, dataSetupFailed, scanning;
    private AlertDialog busyDialog;
    private DumpScanner.Result found;
    private File selectedGame;
    private TextView status;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override protected void onResume() {
        super.onResume();
        if(!Environment.isExternalStorageManager()){
            if(!shown){shown=true;showHome();}
            return;
        }
        if(shown&&!waitingAccess)return;
        boolean requested=waitingAccess;
        waitingAccess=false;
        shown=true;
        File data=saved(DATA_FILE);
        selectedGame=gameFolder();
        found=data!=null?DumpScanner.load(data):null;
        if(found!=null){
            new File(data,"elegir_carpeta").delete();
            new File(getFilesDir(),"ultimo_arranque.txt").delete();
        }
        showHome();
        if(requested){
            if(pendingData&&found!=null&&found.ready())chooseSaveFolder();
            else chooseGameFolder();
        }else if(found==null&&!scanning&&selectedGame!=null&&selectedGame.isDirectory()){
            scan(selectedGame);
        }
    }

    @Override protected void onDestroy(){
        if(busyDialog!=null){busyDialog.dismiss();busyDialog=null;}
        super.onDestroy();
    }

    private String tr(String english,String simplifiedChinese){
        return SettingsMenu.localize(this,english,simplifiedChinese);
    }

    private void requestFileAccess(boolean data) {
        pendingData=data;
        new AlertDialog.Builder(this,android.app.AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("Acesso aos arquivos")
                .setMessage("Permita o acesso aos arquivos para selecionar as pastas do jogo e dos saves.")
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
        if(scanning || !Environment.isExternalStorageManager() || dataSetupFailed || found==null || !found.ready())return false;
        File data=saved(DATA_FILE);
        return data!=null && data.isDirectory() && new File(found.exefs).isDirectory()
                && new File(found.romfs).isDirectory();
    }

    private void chooseGameFolder() {
        if(scanning)return;
        if(!Environment.isExternalStorageManager()){requestFileAccess(false);return;}
        File game=selectedGame!=null?selectedGame:gameFolder();
        showBrowser(game!=null && game.isDirectory()?game:Environment.getExternalStorageDirectory(),false);
    }

    private void chooseSaveFolder(){
        if(scanning)return;
        if(!Environment.isExternalStorageManager()){requestFileAccess(true);return;}
        if(found==null||!found.ready()){say("Selecione primeiro a pasta do jogo.",ALERT);return;}
        File data=saved(DATA_FILE);
        showBrowser(data!=null&&data.isDirectory()?data:Environment.getExternalStorageDirectory(),true);
    }

    // Modal directory picker; the setup screen remains behind it.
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
                if(data)confirmDataFolder(dir);else scan(dir);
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
                    File data=saved(DATA_FILE);
                    if(data!=null){verifyWritable(data);DumpScanner.writePaths(data,r);}
                    write(GAME_FILE,dir);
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
                    found=r;selectedGame=dir;dataSetupFailed=false;showResult();
                }
            });
        }, "FindGame").start();
    }

    private static void verifyWritable(File dir) throws IOException {
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot create " + dir);
        File probe = File.createTempFile(".re6-write-", ".tmp", dir);
        if (!probe.delete()) throw new IOException("Cannot remove write test in " + dir);
    }

    // ---- Explicit save/data directory selection ----

    private void confirmDataFolder(File dir){
        File previous=saved(DATA_FILE);
        if(previous!=null&&!sameFolder(previous,dir)){
            new AlertDialog.Builder(this,AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                    .setTitle("Alterar pasta dos saves?")
                    .setMessage("Os saves anteriores continuarão em "+new File(previous,"save").getPath()
                            +". Não serão movidos nem apagados. O jogo utilizará "+new File(dir,"save").getPath()+".")
                    .setNegativeButton("Cancelar",null)
                    .setPositiveButton("Usar pasta",(d,w)->useDataFolder(dir)).show();
        }else useDataFolder(dir);
    }

    private void useDataFolder(File dir){
        final DumpScanner.Result r=found;
        if(r==null||!r.ready()){say("Selecione primeiro a pasta do jogo.",ALERT);return;}
        // The data root may be alongside the game, but must not be inside ExeFS/RomFS/DLC.
        List<String> gameParts=new ArrayList<>();
        gameParts.add(r.exefs);gameParts.add(r.romfs);gameParts.addAll(r.dlc.values());
        String target=canonical(dir);
        for(String part:gameParts){
            String path=canonical(new File(part));
            if(target.equals(path)||target.startsWith(path+File.separator)){
                say("Escolha uma pasta fora dos arquivos ExeFS, RomFS e DLC.",ALERT);return;
            }
        }
        showBusy("Preparando pasta dos saves",dir.getPath());
        new Thread(()->{
            String failure=null;
            try{
                verifyWritable(dir);
                DumpScanner.writePaths(dir,r);
                write(DATA_FILE,dir);
            }catch(IOException|SecurityException e){failure=e.getMessage();}
            final String error=failure;
            runOnUiThread(()->{
                finishBusy();
                if(isFinishing()||isDestroyed())return;
                if(error!=null)showResult(()->"Não foi possível usar a pasta: "+error,ALERT);
                else{dataSetupFailed=false;showResult();}
            });
        },"DataFolder").start();
    }

    private void showResult(){showResult(null,GOLD);}
    private void showResult(Supplier<String> message,int color){
        showHome();
        if(message!=null)say(message.get(),color);
    }

    private void showHome(){
        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xFF090B13);
        LinearLayout outer=new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setGravity(Gravity.CENTER);
        outer.setPadding(dp(24),dp(16),dp(24),dp(16));
        scroll.addView(outer);
        LinearLayout form=new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int width=Math.min(dp(560),Math.max(dp(160),getResources().getDisplayMetrics().widthPixels-dp(48)));
        outer.addView(form,new LinearLayout.LayoutParams(width,LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView heading=text("Resident Evil 6",24,CREAM,true);
        heading.setTypeface(Typeface.SERIF);
        form.addView(heading);
        TextView intro=text("Selecione as duas pastas para iniciar.",13,DIM,false);
        intro.setPadding(0,dp(4),0,dp(12));
        form.addView(intro);
        File game=selectedGame!=null?selectedGame:gameFolder();
        File data=saved(DATA_FILE);
        folderRow(form,"Pasta do jogo",game==null?"Não selecionada":game.getPath(),
                "Selecionar",v->chooseGameFolder());
        folderRow(form,"Pasta dos saves",data==null?"Não selecionada":new File(data,"save").getPath(),
                "Selecionar",v->chooseSaveFolder());
        status=text("",13,GOLD,false);
        status.setPadding(0,dp(7),0,dp(5));
        status.setVisibility(View.GONE);
        form.addView(status);
        Button play=new Button(this);
        play.setAllCaps(false);
        play.setText("Iniciar jogo");
        play.setTextSize(16);
        play.setEnabled(readyToPlay());
        play.setOnClickListener(v->{if(readyToPlay())startGame();});
        LinearLayout.LayoutParams action=new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,dp(48));
        action.topMargin=dp(8);
        form.addView(play,action);
        scroll.setOnApplyWindowInsetsListener((v,insets)->{
            v.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            return insets;
        });
        setContentView(scroll);
    }

    private void folderRow(LinearLayout parent,String label,String path,String action,View.OnClickListener click){
        LinearLayout row=new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0,dp(5),0,dp(5));
        LinearLayout details=new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        details.addView(text(label,15,CREAM,true));
        TextView location=text(path,12,DIM,false);
        location.setMaxLines(2);
        location.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        location.setPadding(0,dp(3),dp(8),0);
        details.addView(location);
        row.addView(details,new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1));
        Button choose=new Button(this);
        choose.setAllCaps(false);
        choose.setText(action);
        choose.setOnClickListener(click);
        row.addView(choose,new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,dp(48)));
        parent.addView(row,new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,LinearLayout.LayoutParams.WRAP_CONTENT));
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
            launchIni.disableOptionalDiagnostics();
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
        StorageManager manager=getSystemService(StorageManager.class);
        if(manager!=null)for(StorageVolume volume:manager.getStorageVolumes())
            if(dir.equals(volume.getDirectory()))return null;
        return dir.getParentFile();
    }

    private void say(String message,int color){
        if(status==null)return;
        status.setText(message);
        status.setTextColor(color);
        status.setVisibility(View.VISIBLE);
    }

    private TextView text(String content,int sp,int color,boolean bold){
        TextView t=new TextView(this);
        t.setText(content);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP,sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.DEFAULT,bold?Typeface.BOLD:Typeface.NORMAL);
        return t;
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }
}
