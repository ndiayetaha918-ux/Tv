package com.ivlo.tv;

import android.Manifest;
import android.app.Activity;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.TextPaint;
import android.util.Size;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * App « Fond d'écran » du dock : fonds fournis + photos de la TV et des clés USB (index MediaStore de tous
 * les volumes). Cible : accueil ou veille. L'image choisie est recadrée et enregistrée une fois ;
 * l'accueil recalcule son verre gelé à son retour.
 */
public final class WallpaperActivity extends Activity {
    private static final int REQ_PERM = 1, REQ_PICK = 2;

    static final class Item {
        String res, label;   // fond fourni
        Uri uri;             // photo
        boolean def;         // photo de veille par défaut
    }

    private String target = Walls.HOME;
    private final List<Item> items = new ArrayList<>();
    private GridView grid;
    private Adapter adapter;
    private TextView sub;
    private RoundButton bHome, bVeille, bBrowse;
    private Thumb selected;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.init(this);
        Walls.ensureHome(this);
        FrameLayout root = new FrameLayout(this);
        root.setBackground(new BitmapDrawable(getResources(), Walls.home));
        root.setClipChildren(false);

        TextView title = Ui.text(this, "Fond d'écran", 56, Ui.semi, 0xFFF4F6FB);
        title.setLetterSpacing(-.02f);
        root.addView(title, Ui.at(96, 64, -1, -1));
        sub = Ui.text(this, "", 24, Ui.regular, Ui.MUT);
        root.addView(sub, Ui.at(98, 142, -1, -1));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setClipChildren(false);
        bHome = new RoundButton(this, Icon.IMAGE, "Accueil", 28, "Accueil");
        bVeille = new RoundButton(this, Icon.TV, "Veille", 28, "Veille");
        bBrowse = new RoundButton(this, Icon.INPUT, "Parcourir", 28, "Parcourir les fichiers");
        bHome.onClick = () -> setTarget(Walls.HOME);
        bVeille.onClick = () -> setTarget(Walls.VEILLE);
        bBrowse.onClick = this::browse;
        float[] w = {250, 230, 380};
        RoundButton[] bs = {bHome, bVeille, bBrowse};
        for (int i = 0; i < 3; i++) {
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(Ui.px(w[i] + 28), Ui.px(72 + 28));
            if (i > 0) l.leftMargin = Ui.px(18 - 28);
            bar.addView(bs[i], l);
        }
        root.addView(bar, Ui.at(1824 - 250 - 230 - 380 - 36 - 14, 64 - 14, -1, -1));

        grid = new GridView(this);
        grid.setNumColumns(4);
        grid.setColumnWidth(Thumb.viewW());
        grid.setStretchMode(GridView.NO_STRETCH);
        grid.setHorizontalSpacing(Ui.px(40 - 2 * Thumb.M));
        grid.setVerticalSpacing(Ui.px(40 - 2 * Thumb.M));
        grid.setSelector(new ColorDrawable(0));
        grid.setClipChildren(false);
        grid.setClipToPadding(false);
        grid.setPadding(0, Ui.px(10), 0, Ui.px(60));
        grid.setVerticalScrollBarEnabled(false);
        grid.setVerticalFadingEdgeEnabled(true);
        grid.setFadingEdgeLength(Ui.px(60));
        adapter = new Adapter();
        grid.setAdapter(adapter);
        grid.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { select(grid.hasFocus() ? (Thumb) v : null); }
            @Override public void onNothingSelected(AdapterView<?> p) { select(null); }
        });
        grid.setOnFocusChangeListener((v, has) -> select(has ? (Thumb) grid.getSelectedView() : null));
        grid.setOnItemClickListener((p, v, pos, id) -> { ((Thumb) v).press(); apply(items.get(pos)); });
        float gw = 4 * (Thumb.W + 40) - 40;
        root.addView(grid, Ui.at((1920 - gw) / 2f - Thumb.M, 214 - Thumb.M, gw + 2 * Thumb.M, 1080 - 214 + Thumb.M));
        setContentView(root);

        String t = getIntent().getStringExtra("target");
        setTarget(Walls.VEILLE.equals(t) ? Walls.VEILLE : Walls.HOME);
        if (needsPermission()) {
            requestPermissions(new String[]{Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_IMAGES : Manifest.permission.READ_EXTERNAL_STORAGE}, REQ_PERM);
        }
        grid.requestFocus();
    }

    private boolean needsPermission() {
        String p = Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_IMAGES : Manifest.permission.READ_EXTERNAL_STORAGE;
        return checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED;
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        if (code == REQ_PERM) reload();
    }

    /** Après un rechargement, la case choisie reprend son état de focus. */
    private void syncSelection() {
        grid.post(() -> select(grid.hasFocus() && grid.getSelectedView() instanceof Thumb ? (Thumb) grid.getSelectedView() : null));
    }

    private void select(Thumb t) {
        if (selected == t) return;
        if (selected != null) selected.setOn(false);
        selected = t;
        if (t != null) t.setOn(true);
    }

    private void setTarget(String t) {
        target = t;
        sub.setText(Walls.HOME.equals(t) ? "Choisissez le fond de l'accueil  ·  photos de la TV et des clés USB"
                : "Choisissez la photo de la veille  ·  photos de la TV et des clés USB");
        reload();
    }

    private void reload() {
        items.clear();
        if (Walls.VEILLE.equals(target)) {
            Item d = new Item();
            d.def = true;
            d.label = "Photo par défaut";
            items.add(d);
        }
        for (int i = 0; i < Walls.RES_NAMES.length; i++) {
            Item it = new Item();
            it.res = Walls.RES_NAMES[i];
            it.label = Walls.RES_LABELS[i];
            items.add(it);
        }
        adapter.notifyDataSetChanged();
        syncSelection();
        if (needsPermission()) return;
        final Context c = getApplicationContext();
        final String tg = target;
        Img.BG.execute(() -> {
            List<Item> ph = photos(c);
            Img.UI.post(() -> {
                if (!tg.equals(target)) return;
                items.addAll(ph);
                adapter.notifyDataSetChanged();
                syncSelection();
            });
        });
    }

    /** Photos de tous les volumes (mémoire interne + clés USB montées), les plus récentes d'abord. */
    static List<Item> photos(Context c) {
        List<Item> out = new ArrayList<>();
        Set<String> vols;
        try { vols = MediaStore.getExternalVolumeNames(c); } catch (Throwable t) { vols = java.util.Collections.singleton(MediaStore.VOLUME_EXTERNAL); }
        for (String v : vols) {
            Uri base = MediaStore.Images.Media.getContentUri(v);
            try (Cursor cu = c.getContentResolver().query(base, new String[]{MediaStore.Images.Media._ID, MediaStore.Images.Media.WIDTH},
                    null, null, MediaStore.Images.Media.DATE_MODIFIED + " DESC")) {
                if (cu == null) continue;
                while (cu.moveToNext() && out.size() < 400) {
                    Item it = new Item();
                    it.uri = ContentUris.withAppendedId(base, cu.getLong(0));
                    out.add(it);
                }
            } catch (Throwable ignored) {}
        }
        return out;
    }

    private void browse() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
        try { startActivityForResult(i, REQ_PICK); }
        catch (Exception e) {
            try { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), REQ_PICK); }
            catch (Exception e2) { Apps.toast(this, "Pas d'explorateur de fichiers sur la TV : les photos de la clé USB sont déjà listées ici"); }
        }
    }

    @Override protected void onActivityResult(int code, int res, Intent data) {
        if (code == REQ_PICK && res == RESULT_OK && data != null && data.getData() != null) {
            Item it = new Item();
            it.uri = data.getData();
            apply(it);
        }
    }

    private void apply(Item it) {
        final String tg = target;
        if (it.def) { Walls.choose(this, tg, "default"); done(tg); return; }
        if (it.res != null) { Walls.choose(this, tg, "res:" + it.res); done(tg); return; }
        Apps.toast(this, "Préparation de l'image…");
        final Context c = getApplicationContext();
        Img.BG.execute(() -> {
            boolean ok = Walls.save(c, it.uri, tg);
            Img.UI.post(() -> { if (ok) done(tg); else Apps.toast(this, "Image illisible"); });
        });
    }

    private void done(String tg) {
        Apps.toast(this, Walls.HOME.equals(tg) ? "Fond de l'accueil changé" : "Photo de la veille changée");
        if (Walls.HOME.equals(tg)) finish();
        else adapter.notifyDataSetChanged();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        // haut depuis la première rangée de la grille : vers les boutons
        if (e.getAction() == KeyEvent.ACTION_DOWN && k == KeyEvent.KEYCODE_DPAD_UP && grid.hasFocus() && grid.getSelectedItemPosition() < 4) {
            (Walls.HOME.equals(target) ? bHome : bVeille).requestFocus();
            return true;
        }
        if (e.getAction() == KeyEvent.ACTION_DOWN && k == KeyEvent.KEYCODE_DPAD_DOWN && !grid.hasFocus()) {
            grid.requestFocus();
            return true;
        }
        if (e.getAction() == KeyEvent.ACTION_DOWN && (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) && !grid.hasFocus()) {
            RoundButton[] bs = {bHome, bVeille, bBrowse};
            View f = focused();
            for (int i = 0; i < 3; i++) if (bs[i] == f) {
                int j = i + (k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1);
                if (j >= 0 && j < 3) bs[j].requestFocus();
                return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }

    private View focused() { return getWindow().getDecorView().findFocus(); }

    // ---------------------------------------------------------------- grille

    private final class Adapter extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override public View getView(int i, View v, ViewGroup p) {
            Thumb t = v instanceof Thumb ? (Thumb) v : new Thumb(WallpaperActivity.this);
            if (t.getLayoutParams() == null) t.setLayoutParams(new GridView.LayoutParams(Thumb.viewW(), Thumb.viewH()));
            t.bind(items.get(i), isCurrent(items.get(i)));
            if (t == selected && !(grid.hasFocus() && grid.getSelectedItemPosition() == i)) select(null);
            return t;
        }
    }

    private boolean isCurrent(Item it) {
        String ch = Walls.choice(this, target);
        if (it.def) return "default".equals(ch);
        if (it.res != null) return ("res:" + it.res).equals(ch);
        return false;
    }

    /** Vignette 16:9 de la grille. */
    static final class Thumb extends FocusView {
        static final float W = 380, H = 214, M = 16;
        private Item item;
        private boolean current;
        private Bitmap bmp;
        private int token;
        private final Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint ph = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint chk = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private static int seq;

        Thumb(Context c) {
            super(c, M, 22);
            setFocusable(false);
            setFocusableInTouchMode(false);
            setClickable(false);
            scaleOn = 1.06f;
            ph.setColor(0x24FFFFFF);
            chk.setColor(0xFFFFFFFF);
            tp.setTypeface(Ui.semi);
            tp.setTextSize(Ui.px(24));
            tp.setColor(0xFFFFFFFF);
            tp.setShadowLayer(Ui.px(10), 0, Ui.px(2), 0x99000000);
        }

        static int viewW() { return Ui.px(W + 2 * M); }
        static int viewH() { return Ui.px(H + 2 * M); }

        void bind(Item it, boolean cur) {
            current = cur;
            if (item == it && bmp != null) { invalidate(); return; }
            item = it;
            bmp = null;
            bp.setShader(null);
            final int my = ++token;
            final Context c = getContext().getApplicationContext();
            final int w = Ui.px(W), h = Ui.px(H);
            final String key = "th:" + (it.res != null ? it.res : it.def ? "def" : it.uri.toString()) + w;
            Bitmap cached = Img.cached(key);
            if (cached != null) { set(cached); return; }
            Img.BG.execute(() -> {
                Bitmap b = null;
                try {
                    if (it.res != null) {
                        for (int i = 0; i < Walls.RES_NAMES.length; i++)
                            if (Walls.RES_NAMES[i].equals(it.res)) b = Walls.decodeRes(c, Walls.RES_IDS[i], w, h);
                    } else if (it.def) {
                        try (java.io.InputStream in = c.getAssets().open("veille.jpg")) {
                            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                            o.inSampleSize = 4;
                            b = android.graphics.BitmapFactory.decodeStream(in, null, o);
                        } catch (Exception e) {
                            b = Walls.decodeRes(c, Walls.RES_IDS[0], w, h);
                        }
                    } else if (Build.VERSION.SDK_INT >= 29) {
                        b = c.getContentResolver().loadThumbnail(it.uri, new Size(w, h), null);
                    } else {
                        b = Walls.decodeUri(c, it.uri, w, h);
                    }
                    if (b != null) {
                        Bitmap cv = Walls.cover(b, w, h, .4f);
                        if (cv != b) b.recycle();
                        b = cv;
                    }
                } catch (Throwable ignored) {}
                final Bitmap fb = b;
                Img.put(key, fb);
                Img.UI.post(() -> { if (my == token && fb != null) set(fb); });
            });
            invalidate();
        }

        private void set(Bitmap b) {
            bmp = b;
            BitmapShader s = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            m.setScale(box.width() / b.getWidth(), box.height() / b.getHeight());
            m.postTranslate(box.left, box.top);
            s.setLocalMatrix(m);
            bp.setShader(s);
            invalidate();
        }

        @Override void contentChanged() { if (bmp != null) set(bmp); }

        @Override void drawContent(Canvas c) {
            float r = Ui.px(22);
            c.drawRoundRect(box, r, r, bmp != null ? bp : ph);
            if (item != null && item.label != null) c.drawText(item.label, box.left + Ui.px(22), box.bottom - Ui.px(22), tp);
            if (current) {
                float cx = box.right - Ui.px(30), cy = box.top + Ui.px(30);
                chk.setColor(0xFFFFFFFF);
                c.drawCircle(cx, cy, Ui.px(16), chk);
                chk.setColor(0xFF0B0E14);
                chk.setStrokeWidth(Ui.px(3.2f));
                chk.setStyle(Paint.Style.STROKE);
                chk.setStrokeCap(Paint.Cap.ROUND);
                c.drawLine(cx - Ui.px(7), cy, cx - Ui.px(2), cy + Ui.px(5), chk);
                c.drawLine(cx - Ui.px(2), cy + Ui.px(5), cx + Ui.px(7), cy - Ui.px(5), chk);
                chk.setStyle(Paint.Style.FILL);
            }
        }
    }
}
