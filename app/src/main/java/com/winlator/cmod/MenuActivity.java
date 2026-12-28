package com.winlator.cmod;

import com.winlator.cmod.container.ContainerManager;
import com.winlator.cmod.container.Shortcut;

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
        tile(row, "▶ PLAY", 2, this::play);
        LinearLayout side = box(LinearLayout.VERTICAL);
        tile(side, "CONFIGURAÇÕES", 1, this::openWinlator);
        tile(side, "CRÉDITOS\n@abbiewxresenha", 1,
             () -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(CREDITS))));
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
