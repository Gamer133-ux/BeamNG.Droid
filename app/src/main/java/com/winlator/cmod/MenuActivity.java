package com.winlator.cmod;

import com.winlator.cmod.container.ContainerManager;
import com.winlator.cmod.container.Shortcut;
import com.winlator.cmod.contents.ContentProfile;
import com.winlator.cmod.contents.ContentsManager;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

public class MenuActivity extends Activity {
    private static final int PICK = 1;
    private static final String CREDITS = "https://www.tiktok.com/@abbiewxresenha";
    private ToneGenerator tone;

    private static final String URL_DEMO =
        "https://archive.org/download/beam-ng-techdemo-0.3-setup/BeamNG-Techdemo-0.3-setup.exe";
    private static final String MD5_DEMO = "1dca132ddefba994c7d5348668bc14c1"; // ModDB
    private volatile boolean busy;

    private File installer() {
        return new File(android.os.Environment.getExternalStoragePublicDirectory(
            android.os.Environment.DIRECTORY_DOWNLOADS), "BeamNG-Techdemo-0.3-setup.exe");
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        tone = new ToneGenerator(AudioManager.STREAM_MUSIC, 60);
        if (android.os.Build.VERSION.SDK_INT >= 30 && !android.os.Environment.isExternalStorageManager()) {
            startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:" + getPackageName())));
        }
        if (installer().length() > 0) showMenu(); else showFirstRun();
        if (state == null) new android.app.AlertDialog.Builder(this).setTitle("Aviso")
            .setMessage("Esse app foi feito com IA, espere bugs!\nNão me julguem tho, fiz esse projeto no tédio")
            .setPositiveButton("OK", null).show();
    }

    @Override protected void onDestroy() { tone.release(); super.onDestroy(); }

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

    private void screen(LinearLayout content) {
        LinearLayout root = box(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF14181C);
        root.setPadding(48, 32, 48, 32);
        TextView title = new TextView(this);
        title.setText("BeamNG.Droid");
        title.setTextColor(0xFFFF7A1A);
        title.setTextSize(34);
        title.setGravity(Gravity.CENTER);
        root.addView(title, -1, -2);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        TextView build = new TextView(this);
        build.setText("build BETA v1");
        build.setTextColor(0xFF9AA4AE);
        build.setGravity(Gravity.END);
        root.addView(build, -1, -2);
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
        tile(side, "IMPORTAR / SAIR", 1, this::showFirstRun);
        row.addView(side, new LinearLayout.LayoutParams(0, -1, 1));
        screen(row);
    }

    private void openWinlator() { startActivity(new Intent(this, MainActivity.class)); }

    private void play() {
        for (Shortcut s : new ContainerManager(this).loadShortcuts()) {
            if (!s.name.toLowerCase(java.util.Locale.ROOT).contains("beamng")) continue;
            Intent i = new Intent(this, XServerDisplayActivity.class);
            i.putExtra("container_id", s.container.id);
            i.putExtra("shortcut_path", s.file.getPath());
            i.putExtra("shortcut_name", s.name);
            startActivity(i);
            return;
        }
        toast("Crie o container e o atalho do BeamNG primeiro");
        openWinlator();
    }

    private void showCredits() {
        new android.app.AlertDialog.Builder(this).setTitle("Créditos")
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

    private boolean creating;

    /** Cria o container "BeamNG.Droid" na primeira vez em que os requisitos existem. */
    private void withContainer(Runnable next) {
        if (!com.winlator.cmod.xenvironment.ImageFs.find(this).isValid()) {
            toast("Aguarde o Winlator instalar o sistema e volte aqui");
            openWinlator();
            return;
        }
        ContainerManager manager = new ContainerManager(this);
        for (com.winlator.cmod.container.Container c : manager.getContainers())
            if (c.getName().equals("BeamNG.Droid")) { next.run(); return; }
        ContentsManager contents = new ContentsManager(this);
        contents.syncContents();
        String wine = null;
        for (ContentProfile.ContentType type : new ContentProfile.ContentType[]{
                ContentProfile.ContentType.CONTENT_TYPE_PROTON, ContentProfile.ContentType.CONTENT_TYPE_WINE}) {
            java.util.List<ContentProfile> list = contents.getProfiles(type);
            if (list != null) for (ContentProfile p : list) {
                String name = ContentsManager.getEntryName(p);
                if (name.contains("10.0-4") && name.contains("arm64ec")) wine = name;
            }
        }
        String fex = installed(contents, ContentProfile.ContentType.CONTENT_TYPE_FEXCORE, "2607+323");
        String wowbox = installed(contents, ContentProfile.ContentType.CONTENT_TYPE_WOWBOX64, "0f94ebf");
        if (wine == null || fex == null || wowbox == null) {
            toast("Falta em Contents:" + (wine == null ? " Proton 10.0-4 arm64ec;" : "")
                + (fex == null ? " FEXCore 2607+323;" : "") + (wowbox == null ? " WOWBox64 Hybrid;" : ""));
            openWinlator();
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
            d.put("envVars", com.winlator.cmod.container.Container.DEFAULT_ENV_VARS
                .replace("DXVK_HUD=devinfo,fps,memory,gpuload,version,api", "DXVK_HUD=opacity=0.7,fps,memory"));
            d.put("graphicsDriver", "wrapper");
            d.put("dxwrapper", "dxvk+vkd3d");
            d.put("dxwrapperConfig", com.winlator.cmod.container.Container.DEFAULT_DXWRAPPERCONFIG
                .replaceFirst("version=[^,]*", "version=sarek-v1.14.0-d3d10fix")
                .replaceFirst("vkd3dVersion=[^,]*", "vkd3dVersion=3.0b-arm64ec-Tfix-0")
                .replaceFirst("vkd3dLevel=[^,]*", "vkd3dLevel=12_0")
                + ",maxDeviceMemory=2"); // índice 2 = 1024 MB
            d.put("audioDriver", "pulseaudio-gn");
            d.put("emulator", "Box64"); // emulador de 32 bits
            d.put("box64Version", wowbox);
            d.put("box64Preset", "PERFORMANCE");
            d.put("fexcoreVersion", fex);
            d.put("fexcorePreset", "PERFORMANCE");
            d.put("startupSelection", 1); // Essential
            d.put("ramBoosterEnabled", false);
            d.put("cpuList", "0,1,2,3,4,5,6,7");
            d.put("cpuListWoW64", "0,1,2,3,4,5,6,7");
            d.put("lc_all", "pt_BR.UTF-8");
            manager.createContainerAsync(d, contents, c -> {
                creating = false;
                if (isDestroyed()) return;
                if (c != null) next.run(); else toast("Não consegui criar o container");
            });
        } catch (org.json.JSONException e) {
            creating = false;
            toast("Erro na configuração do container");
        }
    }

    private String installed(ContentsManager contents, ContentProfile.ContentType type, String part) {
        java.util.List<ContentProfile> list = contents.getProfiles(type);
        if (list != null) for (ContentProfile p : list)
            if (p.verName != null && p.verName.contains(part)) return p.verName;
        return null;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK || result != RESULT_OK || data == null) return;
        fetch(data.getData());
    }

    /** uri == null baixa da internet; senão importa o arquivo escolhido. */
    private void fetch(Uri uri) {
        if (busy) return;
        busy = true;
        toast(uri == null ? "Baixando…" : "Copiando…");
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
                    for (int n; (n = in.read(buf)) > 0; ) { out.write(buf, 0, n); md5.update(buf, 0, n); }
                }
                String hash = String.format("%032x", new java.math.BigInteger(1, md5.digest()));
                // O download precisa bater o hash; um arquivo importado pode ser outra cópia.
                done = (uri != null || MD5_DEMO.equals(hash)) && part.length() > 0 && part.renameTo(installer());
            } catch (Exception e) {
                android.util.Log.e("BeamNGDroid", "fetch", e);
            }
            if (!done) part.delete();
            final boolean ok = done;
            busy = false;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (ok) { showMenu(); toast("Salvo em Download. Rode o instalador no Winlator."); }
                else toast("Falhou. Confira a internet e a permissão de arquivos.");
            });
        }).start();
    }
}
