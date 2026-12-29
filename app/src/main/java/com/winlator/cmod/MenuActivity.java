package com.winlator.cmod;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.winlator.cmod.container.Container;
import com.winlator.cmod.container.ContainerManager;
import com.winlator.cmod.contents.ContentProfile;
import com.winlator.cmod.contents.ContentsManager;
import com.winlator.cmod.contents.Downloader;
import com.winlator.cmod.core.StringUtils;
import com.winlator.cmod.xenvironment.ImageFs;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;

public class MenuActivity extends Activity {
    private static final int PICK = 1;
    private static final String CREDITS = "https://www.tiktok.com/@abbiewxresenha";
    private static final String URL_DEMO =
        "https://archive.org/download/beam-ng-techdemo-0.3-setup/BeamNG-Techdemo-0.3-setup.exe";
    private static final String MD5_DEMO = "1dca132ddefba994c7d5348668bc14c1"; // ModDB
    private static final String GAME_DIR = "users\\xuser\\AppData\\Local\\BeamNG\\BeamNG-Techdemo-0.3";
    private static final String GAME_EXE = "BeamNGSandbox.x86.exe";

    private ToneGenerator tone;
    private volatile boolean busy;
    private boolean offered, creating;
    private Runnable pending; // ação retomada quando o usuário volta ao menu

    private File installer() {
        return new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "BeamNG-Techdemo-0.3-setup.exe");
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        tone = new ToneGenerator(AudioManager.STREAM_MUSIC, 60);
        if (installer().length() > 0) showMenu(); else showFirstRun();
        if (!hasFiles()) askFiles();
        if (state == null) new AlertDialog.Builder(this).setTitle("Aviso")
            .setMessage("Esse app foi feito com IA, espere bugs!\nNão me julguem tho, fiz esse projeto no tédio")
            .setPositiveButton("OK", null).show();
    }

    @Override protected void onResume() {
        super.onResume();
        // Só oferece o download depois que o acesso aos arquivos foi concedido.
        if (hasFiles() && !offered && !busy && installer().length() == 0) {
            offered = true;
            new AlertDialog.Builder(this).setTitle("Tech Demo")
                .setMessage("Baixar agora (94 MB)?")
                .setPositiveButton("Baixar", (d, w) -> fetch(null))
                .setNegativeButton("Depois", null).show();
        }
        Runnable next = pending;
        if (next != null && ImageFs.find(this).isValid()) {
            pending = null;
            withContainer(next);
        }
    }

    @Override protected void onDestroy() { tone.release(); super.onDestroy(); }

    private boolean hasFiles() {
        if (Build.VERSION.SDK_INT >= 30) return Environment.isExternalStorageManager();
        return checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
            == PackageManager.PERMISSION_GRANTED;
    }

    private void askFiles() {
        if (Build.VERSION.SDK_INT >= 30) startActivity(new Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:" + getPackageName())));
        else requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 2);
    }

    private LinearLayout box(int orientation) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(orientation);
        l.setGravity(Gravity.CENTER);
        return l;
    }

    private void tile(LinearLayout parent, String label, float weight, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(20);
        b.setBackgroundColor(0xCC333A40);
        b.setOnClickListener(v -> { tone.startTone(ToneGenerator.TONE_PROP_BEEP, 60); action.run(); });
        boolean row = parent.getOrientation() == LinearLayout.HORIZONTAL;
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(row ? 0 : -1, row ? -1 : 0, weight);
        p.setMargins(8, 8, 8, 8);
        parent.addView(b, p);
    }

    private void label(LinearLayout root, String text, int color, int size, int gravity) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(color);
        t.setTextSize(size);
        t.setGravity(gravity);
        root.addView(t, -1, -2);
    }

    private void screen(LinearLayout content) {
        LinearLayout root = box(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF14181C);
        root.setPadding(48, 32, 48, 32);
        label(root, "BeamNG.Droid", 0xFFFF7A1A, 34, Gravity.CENTER);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        label(root, "build BETA v1", 0xFF9AA4AE, 14, Gravity.END);
        setContentView(root);
    }

    private void showFirstRun() {
        LinearLayout row = box(LinearLayout.HORIZONTAL);
        tile(row, "Baixar Tech Demo\n(94 MB)", 1, () -> fetch(null));
        tile(row, "Importar dos arquivos", 1, () -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, PICK);
        });
        screen(row);
    }

    private void showMenu() {
        LinearLayout row = box(LinearLayout.HORIZONTAL);
        tile(row, "▶ PLAY", 2, () -> withContainer(this::play));
        LinearLayout side = box(LinearLayout.VERTICAL);
        tile(side, "CONFIGURAÇÕES", 1, () -> withContainer(this::openWinlator));
        tile(side, "CRÉDITOS", 1, this::showCredits);
        tile(side, "IMPORTAR", 1, this::showFirstRun);
        row.addView(side, new LinearLayout.LayoutParams(0, -1, 1));
        screen(row);
    }

    private void openWinlator() { startActivity(new Intent(this, MainActivity.class)); }

    private void showCredits() {
        new AlertDialog.Builder(this).setTitle("Créditos")
            .setMessage("BeamNG.Droid: @abbiewxresenha\nFeito com ajuda de IA (Claude)\n\n"
                + "Winlator (BrunoSX) e Winlator Mali (GunaCharanTeja), licença MIT\n"
                + "Wine / Proton, FEX-Emu, Box64, DXVK-Sarek\n"
                + "BeamNG Tech Demo 0.3 © BeamNG\n\n"
                + "The Android robot is reproduced or modified from work created and shared by Google "
                + "and used according to terms described in the Creative Commons 3.0 Attribution License.")
            .setPositiveButton("TikTok", (d, w) ->
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(CREDITS))))
            .setNegativeButton("Fechar", null).show();
    }

    private Container droid() {
        for (Container c : new ContainerManager(this).getContainers())
            if (c.getName().equals("BeamNG.Droid")) return c;
        return null;
    }

    private static String installed(ContentsManager contents, ContentProfile.ContentType type, String part) {
        List<ContentProfile> list = contents.getProfiles(type);
        if (list != null) for (ContentProfile p : list)
            if (p.verName != null && p.verName.contains(part)) return p.verName;
        return null;
    }

    private void withContainer(Runnable next) {
        if (!ImageFs.find(this).isValid()) {
            toast("Espere o sistema instalar e volte ao menu");
            pending = next;
            openWinlator();
            return;
        }
        Container existing = droid();
        if (existing != null) {
            // Containers criados pela versão anterior ficaram sem driver gráfico e fechavam ao abrir.
            String config = existing.getGraphicsDriverConfig();
            String fixed = withSystemDriver(config);
            if (!fixed.equals(config)) {
                existing.setGraphicsDriverConfig(fixed);
                existing.saveData();
            }
            next.run();
            return;
        }
        ContentsManager contents = new ContentsManager(this);
        contents.syncContents();
        String wine = null;
        for (ContentProfile.ContentType type : new ContentProfile.ContentType[]{
                ContentProfile.ContentType.CONTENT_TYPE_PROTON, ContentProfile.ContentType.CONTENT_TYPE_WINE}) {
            List<ContentProfile> list = contents.getProfiles(type);
            if (list != null) for (ContentProfile p : list) {
                String name = ContentsManager.getEntryName(p);
                if (name.contains("10.0-4") && name.contains("arm64ec")) wine = name;
            }
        }
        String fex = installed(contents, ContentProfile.ContentType.CONTENT_TYPE_FEXCORE, "2607+323");
        String dxvk = installed(contents, ContentProfile.ContentType.CONTENT_TYPE_DXVK, "1.14.0-d3d10fix");
        String vkd3d = installed(contents, ContentProfile.ContentType.CONTENT_TYPE_VKD3D, "3.0b-arm64ec-Tfix");
        String hybrid = installed(contents, ContentProfile.ContentType.CONTENT_TYPE_WOWBOX64, "0f94ebf");
        if (wine == null || fex == null || dxvk == null || vkd3d == null) {
            showTutorial(wine, fex, dxvk, vkd3d, next);
            return;
        }
        if (creating) return;
        creating = true;
        toast("Criando o container…");
        try {
            org.json.JSONObject d = new org.json.JSONObject();
            d.put("name", "BeamNG.Droid");
            d.put("wineVersion", wine);
            d.put("screenSize", "800x600");
            d.put("showFPS", false);
            d.put("envVars", Container.DEFAULT_ENV_VARS.replace(
                "DXVK_HUD=devinfo,fps,memory,gpuload,version,api", "DXVK_HUD=opacity=0.7,fps,memory"));
            d.put("graphicsDriver", "wrapper");
            d.put("graphicsDriverConfig", withSystemDriver(Container.DEFAULT_GRAPHICSDRIVERCONFIG));
            d.put("dxwrapper", "dxvk+vkd3d");
            d.put("dxwrapperConfig", Container.DEFAULT_DXWRAPPERCONFIG
                .replaceFirst("version=[^,]*", "version=sarek-v1.14.0-d3d10fix")
                .replaceFirst("vkd3dVersion=[^,]*", "vkd3dVersion=3.0b-arm64ec-Tfix-0")
                .replaceFirst("vkd3dLevel=[^,]*", "vkd3dLevel=12_0")
                + ",maxDeviceMemory=2");
            d.put("audioDriver", "pulseaudio-gn");
            d.put("emulator", "Box64");
            d.put("box64Version", hybrid != null ? hybrid : "0.4.3");
            d.put("box64Preset", "PERFORMANCE");
            d.put("fexcoreVersion", fex);
            d.put("fexcorePreset", "PERFORMANCE");
            d.put("startupSelection", 1);
            d.put("ramBoosterEnabled", false);
            d.put("cpuList", "0,1,2,3,4,5,6,7");
            d.put("cpuListWoW64", "0,1,2,3,4,5,6,7");
            d.put("lc_all", "pt_BR.UTF-8");
            new ContainerManager(this).createContainerAsync(d, contents, c -> {
                creating = false;
                if (isDestroyed()) return;
                if (c != null) next.run(); else toast("Não consegui criar o container");
            });
        } catch (org.json.JSONException e) {
            creating = false;
            toast("Erro na configuração do container");
        }
    }

    /** O padrão do código traz "version=" vazio, o que derruba o app ao iniciar o container. */
    private static String withSystemDriver(String config) {
        return config.replace(";version=;", ";version=System;");
    }

    private static String mark(String found) { return found != null ? "✔ " : "✘ "; }

    private void showTutorial(String wine, String fex, String dxvk, String vkd3d, Runnable next) {
        new AlertDialog.Builder(this).setTitle("Baixe em Contents")
            .setMessage(mark(wine) + "Proton: 10.0-4 arm64ec\n"
                + mark(fex) + "FEXCore: 2607+323 Nightly\n"
                + mark(dxvk) + "DXVK: sarek-v1.14.0-d3d10fix\n"
                + mark(vkd3d) + "VKD3D: 3.0b-arm64ec-Tfix\n\n"
                + "Baixar os que faltam usa até uns 98 MB.")
            .setPositiveButton("Baixar tudo", (d, w) -> downloadComponents(next))
            .setNeutralButton("Abrir Contents", (d, w) -> {
                pending = next;
                startActivity(new Intent(this, MainActivity.class)
                    .putExtra("selected_menu_item_id", R.id.main_menu_contents));
            })
            .setNegativeButton("Fechar", null).show();
    }

    /** Baixa e instala, pelo catálogo do próprio Winlator, o que ainda falta para o container. */
    private void downloadComponents(Runnable next) {
        if (busy) return;
        busy = true;
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setPadding(48, 24, 48, 24);
        AlertDialog progress = new AlertDialog.Builder(this).setTitle("Lendo o catálogo…")
            .setView(bar).setCancelable(false).show();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        new Thread(() -> {
            String failed = null;
            try {
                ContentsManager catalog = new ContentsManager(this);
                catalog.setRemoteProfiles(Downloader.downloadString(ContentsManager.REMOTE_PROFILES));
                Object[][] wanted = {
                    {"Proton", ContentProfile.ContentType.CONTENT_TYPE_PROTON, "10.0-4", "arm64ec", 21},
                    {"FEXCore", ContentProfile.ContentType.CONTENT_TYPE_FEXCORE, "2607+323", "", 1605},
                    {"DXVK", ContentProfile.ContentType.CONTENT_TYPE_DXVK, "1.14.0-d3d10fix", "", 1},
                    {"VKD3D", ContentProfile.ContentType.CONTENT_TYPE_VKD3D, "3.0b-arm64ec-Tfix", "", 0}};
                for (Object[] want : wanted) {
                    String label = (String) want[0];
                    ContentProfile.ContentType type = (ContentProfile.ContentType) want[1];
                    ContentsManager local = new ContentsManager(this);
                    local.syncContents();
                    if (find(local, type, (String) want[2], (String) want[3], -1, false) != null) continue;
                    ContentProfile remote =
                        find(catalog, type, (String) want[2], (String) want[3], (Integer) want[4], true);
                    File file = new File(getCacheDir(), "droid-content.wcp");
                    boolean ok = remote != null && Downloader.downloadFile(remote.remoteUrl, file,
                        (current, total, percent, speed) -> runOnUiThread(() -> {
                            bar.setProgress(percent);
                            progress.setTitle(label + "… " + percent + "%");
                        })) && install(local, file);
                    file.delete();
                    if (!ok) { failed = label; break; }
                }
            } catch (Exception e) {
                android.util.Log.e("BeamNGDroid", "components", e);
                failed = "catálogo";
            }
            final String error = failed;
            busy = false;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                progress.dismiss();
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                if (error != null) toast("Falhou em: " + error);
                withContainer(next); // cria o container ou mostra o que ainda falta
            });
        }).start();
    }

    /** remote escolhe entre os itens do catálogo; verCode >= 0 dá preferência à versão exata. */
    private static ContentProfile find(ContentsManager manager, ContentProfile.ContentType type,
                                       String part, String other, int verCode, boolean remote) {
        ContentProfile match = null;
        List<ContentProfile> list = manager.getProfiles(type);
        if (list != null) for (ContentProfile p : list) {
            if (p.verName == null || !p.verName.contains(part) || !p.verName.contains(other)) continue;
            if (remote && p.remoteUrl == null) continue;
            if (match == null || p.verCode == verCode) match = p;
        }
        return match;
    }

    private static boolean install(ContentsManager manager, File file) {
        final boolean[] done = {false};
        manager.extraContentFile(Uri.fromFile(file), new ContentsManager.OnInstallFinishedCallback() {
            private boolean extracted;

            @Override public void onFailed(ContentsManager.InstallFailedReason reason, Exception e) {
                if (reason == ContentsManager.InstallFailedReason.ERROR_EXIST) done[0] = true;
                else android.util.Log.e("BeamNGDroid", "install " + reason, e);
            }

            @Override public void onSucceed(ContentProfile profile) {
                if (extracted) { done[0] = true; return; }
                extracted = true;
                // Pacote com arquivos fora da lista confiável exige confirmação manual em Contents.
                if (manager.getUnTrustedContentFiles(profile).isEmpty())
                    manager.finishInstallContent(profile, this);
            }
        });
        return done[0];
    }

    /** Abre o jogo se já estiver instalado no container; senão, roda o instalador. */
    private void play() {
        Container c = droid();
        if (c == null) return;
        File game = new File(c.getRootDir(), ".wine/drive_c/" + GAME_DIR.replace('\\', '/') + "/" + GAME_EXE);
        if (game.isFile()) launch(c, "BeamNG.Droid", "C:\\" + GAME_DIR + "\\" + GAME_EXE, true);
        else runInstaller(c);
    }

    private void runInstaller(Container c) {
        if (installer().length() == 0) { showFirstRun(); return; }
        if (busy) return;
        busy = true;
        toast("Preparando o instalador…");
        new Thread(() -> {
            File setup = new File(c.getRootDir(), ".wine/drive_c/BeamNGDroid/setup.exe");
            boolean ok = setup.length() == installer().length();
            if (!ok) {
                setup.getParentFile().mkdirs();
                try {
                    java.nio.file.Files.copy(installer().toPath(), setup.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    ok = true;
                } catch (java.io.IOException e) {
                    android.util.Log.e("BeamNGDroid", "copy", e);
                }
            }
            final boolean done = ok;
            busy = false;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (!done) { toast("Não consegui copiar o instalador"); return; }
                toast("Instale na pasta padrão. Depois toque em Play.");
                launch(c, "Instalar BeamNG", "C:\\BeamNGDroid\\setup.exe", false);
            });
        }).start();
    }

    private void launch(Container c, String name, String exe, boolean controls) {
        File dir = c.getDesktopDir();
        dir.mkdirs();
        File desktop = new File(dir, name + ".desktop");
        if (!desktop.isFile()) { // mantém ajustes que o usuário tenha feito no atalho
            try (java.io.PrintWriter w = new java.io.PrintWriter(desktop, "UTF-8")) {
                w.println("[Desktop Entry]");
                w.println("Name=" + name);
                w.println("Exec=env WINEPREFIX=\"" + ImageFs.find(this).wineprefix + "\" wine "
                    + StringUtils.escapeFileDOSPath(exe));
                w.println("Type=Application");
                if (controls) w.println("\n[Extra Data]\ncontrolsProfile=32");
            } catch (java.io.IOException e) {
                toast("Não consegui criar o atalho");
                return;
            }
        }
        startActivity(new Intent(this, XServerDisplayActivity.class)
            .putExtra("container_id", c.id)
            .putExtra("shortcut_path", desktop.getPath())
            .putExtra("shortcut_name", name));
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == PICK && result == RESULT_OK && data != null) fetch(data.getData());
    }

    /** uri == null baixa da internet; senão importa o arquivo escolhido. */
    private void fetch(Uri uri) {
        if (busy) return;
        busy = true;
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setPadding(48, 24, 48, 24);
        bar.setIndeterminate(uri != null);
        AlertDialog progress = new AlertDialog.Builder(this)
            .setTitle(uri == null ? "Baixando… 0%" : "Copiando…")
            .setView(bar).setCancelable(false).show();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        new Thread(() -> {
            File part = new File(installer().getPath() + ".part");
            boolean done = false;
            try {
                java.security.MessageDigest md5 = java.security.MessageDigest.getInstance("MD5");
                java.net.URLConnection c = null;
                if (uri == null) {
                    c = new java.net.URL(URL_DEMO).openConnection();
                    c.setConnectTimeout(30000);
                    c.setReadTimeout(60000);
                }
                try (InputStream in = c != null ? c.getInputStream() : getContentResolver().openInputStream(uri);
                     OutputStream out = new FileOutputStream(part)) {
                    byte[] buf = new byte[1 << 16];
                    long total = c != null && c.getContentLength() > 0 ? c.getContentLength() : 98903976L;
                    long read = 0;
                    int last = 0;
                    for (int n; (n = in.read(buf)) > 0; ) {
                        out.write(buf, 0, n);
                        md5.update(buf, 0, n);
                        read += n;
                        int percent = (int) Math.min(100, read * 100 / total);
                        if (uri == null && percent != last) {
                            last = percent;
                            String title = String.format(new java.util.Locale("pt", "BR"),
                                "Baixando… %d%% (%.1f de %.1f MB)", percent, read / 1048576.0, total / 1048576.0);
                            runOnUiThread(() -> { bar.setProgress(percent); progress.setTitle(title); });
                        }
                    }
                }
                String hash = String.format("%032x", new java.math.BigInteger(1, md5.digest()));
                done = (uri != null || MD5_DEMO.equals(hash)) && part.length() > 0 && part.renameTo(installer());
            } catch (Exception e) {
                android.util.Log.e("BeamNGDroid", "fetch", e);
            }
            if (!done) part.delete();
            final boolean ok = done;
            busy = false;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                progress.dismiss();
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                if (ok) { showMenu(); withContainer(this::play); }
                else toast("Falhou. Confira a internet e a permissão de arquivos.");
            });
        }).start();
    }
}
