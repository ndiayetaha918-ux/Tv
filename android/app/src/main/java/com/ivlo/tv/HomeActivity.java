package com.ivlo.tv;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ComponentCallbacks2;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.drawable.BitmapDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Accueil IVLO TV. Mise en page absolue sur une maquette 1920×1080 mise à l'échelle de l'écran.
 * Navigation à la télécommande déterministe (pas de saut imprévisible du focus).
 */
public final class HomeActivity extends Activity {
    private FrameLayout root, home;
    private HeroView hero;
    private FrameLayout list;
    private LinearLayout rowsBox, track;
    private TextView emptyList, clock, wx;
    private DockScroll dock;
    private VeilleView veille;
    private Panel panel;
    private final List<FocusView> top = new ArrayList<>();
    private final List<RowView> rows = new ArrayList<>();
    private final List<DockTile> tiles = new ArrayList<>();
    private int lastTile = 0, lastRow = 0;
    private List<Apps.App> apps = new ArrayList<>();
    private String appsSig, rowsSig;
    private long lastLoad;
    private int maxRecents;
    private final Runnable idle = this::showVeille;
    private boolean resumed;

    private final BroadcastReceiver tick = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { updateClock(); }
    };
    private final BroadcastReceiver pkgs = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { load(true); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.init(this);
        maxRecents = getResources().getInteger(R.integer.recent_count);
        Walls.ensureHome(this);
        build();
        setContentView(root);
        hero.requestFocus();
        IntentFilter pf = new IntentFilter();
        pf.addAction(Intent.ACTION_PACKAGE_ADDED);
        pf.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pf.addAction(Intent.ACTION_PACKAGE_CHANGED);
        pf.addAction(Intent.ACTION_PACKAGE_REPLACED);
        pf.addDataScheme("package");
        registerReceiver(pkgs, pf);
        load(true);
    }

    @Override protected void onDestroy() {
        try { unregisterReceiver(pkgs); } catch (Exception ignored) {}
        super.onDestroy();
    }

    // ---------------------------------------------------------------- construction

    private void build() {
        root = new FrameLayout(this);
        root.setBackground(new BitmapDrawable(getResources(), Walls.home));
        home = new FrameLayout(this);
        home.setClipChildren(false);
        root.addView(home, Ui.fill());

        // barre du haut
        LinearLayout brand = VeilleView.brand(this, 40, 1f);
        FrameLayout.LayoutParams bl = Ui.at(96, 48, -1, 84);
        brand.setLayoutParams(bl);
        home.addView(brand);

        LinearLayout st = new LinearLayout(this);
        st.setOrientation(LinearLayout.HORIZONTAL);
        st.setGravity(Gravity.CENTER_VERTICAL);
        st.setClipChildren(false);
        st.setClipToPadding(false);
        RoundButton src = new RoundButton(this, Icon.INPUT, "Sources", 30);
        src.onClick = this::openSources;
        RoundButton wifi = new RoundButton(this, Icon.WIFI, "Wi-Fi", 30);
        wifi.onClick = () -> Apps.openWifi(this);
        RoundButton gear = new RoundButton(this, Icon.GEAR, "Paramètres", 30);
        gear.onClick = () -> Apps.openSettings(this);
        int bs = Ui.px(64 + 28);
        for (RoundButton r : new RoundButton[]{src, wifi, gear}) {
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(bs, bs);
            if (!top.isEmpty()) l.leftMargin = Ui.px(20 - 28);
            st.addView(r, l);
            top.add(r);
        }
        wx = Ui.text(this, "", 30, Ui.semi, 0xFFF4F6FB);
        wx.setCompoundDrawablePadding(Ui.px(10));
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(-2, -2);
        wl.leftMargin = Ui.px(20 - 14 + 16);
        st.addView(wx, wl);
        clock = Ui.text(this, "", 64, Ui.clock, 0xFFF4F6FB);
        clock.setLetterSpacing(-.03f);
        clock.setFontFeatureSettings("tnum");
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-2, -2);
        cl.leftMargin = Ui.px(30);
        st.addView(clock, cl);
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(-2, Ui.px(84 + 28), Gravity.TOP | Gravity.END);
        sl.rightMargin = Ui.px(96);
        sl.topMargin = Ui.px(48 - 14);
        home.addView(st, sl);

        // grand cadre « On reprend ? »
        hero = new HeroView(this);
        hero.onClick = this::openHero;
        hero.setNextFocusUpId(View.NO_ID);
        home.addView(hero, Ui.at(96 - HeroView.M, 156 - HeroView.M, HeroView.W + 2 * HeroView.M, HeroView.H + 2 * HeroView.M));

        // liste « En cours sur vos apps »
        list = new FrameLayout(this);
        list.setClipChildren(false);
        list.setBackground(new Frost(list, Ui.px(40)));
        TextView h3 = Ui.text(this, "En cours sur vos apps", 22, Ui.semi, Ui.MUT);
        list.addView(h3, Ui.at(32, 24, -1, -1));
        rowsBox = new LinearLayout(this);
        rowsBox.setOrientation(LinearLayout.VERTICAL);
        rowsBox.setClipChildren(false);
        list.addView(rowsBox, Ui.at(20 - RowView.MARGIN, 60 - RowView.MARGIN, RowView.W + 2 * RowView.MARGIN, -1));
        emptyList = Ui.text(this, "Les apps que vous ouvrez apparaîtront ici", 22, Ui.regular, Ui.MUT);
        emptyList.setSingleLine(false);
        emptyList.setMaxLines(3);
        list.addView(emptyList, Ui.at(32, 76, 496, -1));
        home.addView(list, Ui.at(1264, 156, 560, 584));

        // « Mes applications »
        TextView dl = Ui.text(this, "Mes applications", 38, Ui.semi, 0xFFF4F6FB);
        dl.setLetterSpacing(-.015f);
        dl.setShadowLayer(Ui.px(18), 0, Ui.px(2), 0x73000000);
        home.addView(dl, Ui.at(100, 1080 - 250 - 40, -1, -1));

        // dock
        View dockGlass = new View(this);
        dockGlass.setBackground(new Frost(dockGlass, Ui.px(48)));
        home.addView(dockGlass, Ui.at(96, 872, 1728, 164));
        dock = new DockScroll(this);
        track = new LinearLayout(this);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setClipChildren(false);
        track.setPadding(Ui.px(32 - DockTile.MARGIN), 0, Ui.px(52 - DockTile.MARGIN), 0);
        dock.addView(track, new FrameLayout.LayoutParams(-2, DockTile.viewSize()));
        // tuiles à 20 px du haut du verre ; la marge au-dessus laisse la place au saut de la tuile choisie
        dock.setPadding(0, Ui.px(40), 0, Ui.px(40));
        // conteneur qui découpe le dock à la largeur du verre (le parent ne découpe pas, pour les anneaux)
        FrameLayout dockClip = new FrameLayout(this);
        dockClip.addView(dock, Ui.fill());
        home.addView(dockClip, Ui.at(96, 872 + 20 - DockTile.MARGIN - 40, 1728, DockTile.SIZE + 2 * DockTile.MARGIN + 80));

        // veille (cachée)
        veille = new VeilleView(this);
        veille.setVisibility(View.GONE);
        root.addView(veille, Ui.fill());
    }

    // ---------------------------------------------------------------- données

    private void load(boolean force) {
        long now = SystemClock.uptimeMillis();
        if (!force && now - lastLoad < 1500) return;
        lastLoad = now;
        final Context c = getApplicationContext();
        Img.BG.execute(() -> {
            List<Apps.App> a = Apps.load(c);
            List<Recents.Item> r = Recents.load(c, a, maxRecents);
            List<String> rp = new ArrayList<>();
            for (Recents.Item it : r) rp.add(it.pkg);
            List<Apps.App> order = Apps.dockOrder(c, a, rp);
            Img.UI.post(() -> apply(a, order, r));
        });
    }

    private void apply(List<Apps.App> all, List<Apps.App> order, List<Recents.Item> recents) {
        if (isFinishing() || isDestroyed()) return;
        apps = all;
        StringBuilder sig = new StringBuilder();
        for (Apps.App a : order) sig.append(a.pkg).append(',');
        if (!sig.toString().equals(appsSig)) {
            appsSig = sig.toString();
            buildDock(order);
        }
        StringBuilder rs = new StringBuilder();
        for (Recents.Item it : recents) rs.append(it.key()).append(';');
        if (!rs.toString().equals(rowsSig)) {
            rowsSig = rs.toString();
            buildRows(recents);
        }
        if (focused() == null) hero.requestFocus();
    }

    private void buildDock(List<Apps.App> order) {
        View f = focused();
        String keep = f instanceof DockTile ? key((DockTile) f) : null;
        track.removeAllViews();
        tiles.clear();
        addTile(new DockTile(this, Icon.INPUT), this::openSources, "Sources");
        addTile(new DockTile(this, Icon.TV), () -> Apps.openLiveTv(this), "Chaînes TV");
        for (Apps.App a : order) addTile(new DockTile(this, a), () -> Apps.launch(this, a), a.label);
        addTile(new DockTile(this, Icon.IMAGE), () -> startActivity(new Intent(this, WallpaperActivity.class)), "Fond d'écran");
        addTile(new DockTile(this, Icon.CLEAN), () -> startActivity(new Intent(this, CleanActivity.class)), "Nettoyage");
        addTile(new DockTile(this, Icon.PLUS), () -> Apps.openStore(this), "Ajouter des apps");
        lastTile = Math.min(lastTile, tiles.size() - 1);
        if (keep != null) for (DockTile t : tiles) if (keep.equals(key(t))) { t.requestFocus(); break; }
    }

    private static String key(DockTile t) { return t.app != null ? t.app.pkg : "sys" + t.iconType; }

    private void addTile(DockTile t, Runnable click, String label) {
        t.onClick = click;
        t.setContentDescription(label);
        final int idx = tiles.size();
        t.onFocus = v -> { lastTile = idx; dock.reveal(v); };
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(DockTile.viewSize(), DockTile.viewSize());
        if (idx > 0) l.leftMargin = Ui.px(30 - 2 * DockTile.MARGIN);
        track.addView(t, l);
        tiles.add(t);
    }

    private void buildRows(List<Recents.Item> recents) {
        View f = focused();
        boolean hadRow = f instanceof RowView;
        rowsBox.removeAllViews();
        rows.clear();
        int n = Math.min(5, recents.size());
        for (int i = 0; i < n; i++) {
            RowView r = new RowView(this, recents.get(i));
            final int idx = i;
            r.onClick = () -> Recents.open(this, r.item);
            r.onFocus = v -> { lastRow = idx; setCurrent(idx); };
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(RowView.viewW(), RowView.viewH());
            if (i > 0) l.topMargin = Ui.px(8 - 2 * RowView.MARGIN);
            rowsBox.addView(r, l);
            rows.add(r);
        }
        emptyList.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
        lastRow = 0;
        setCurrent(0);
        if (hadRow) { if (!rows.isEmpty()) rows.get(0).requestFocus(); else hero.requestFocus(); }
    }

    private void setCurrent(int i) {
        for (int k = 0; k < rows.size(); k++) rows.get(k).setCurrent(k == i);
        hero.show(i < rows.size() ? rows.get(i).item : null);
    }

    private void openHero() {
        Recents.Item it = hero.item();
        if (it == null) Apps.openStore(this);
        else Recents.open(this, it);
    }

    private void openSources() {
        List<Inputs.Input> in = Inputs.load(this);
        List<Panel.Choice> ch = new ArrayList<>();
        for (Inputs.Input i : in) ch.add(new Panel.Choice(i.tuner ? Icon.TV : Icon.INPUT, i.label, () -> { closePanel(); Inputs.open(this, i); }));
        if (ch.isEmpty()) ch.add(new Panel.Choice(Icon.TV, "Chaînes TV", () -> { closePanel(); Apps.openLiveTv(this); }));
        showPanel("Sources", ch);
    }

    // ---------------------------------------------------------------- panneau de choix

    private void showPanel(String title, List<Panel.Choice> choices) {
        closePanel();
        panel = new Panel(this, title, choices);
        root.addView(panel, Ui.fill());
        panel.open();
    }

    private void closePanel() {
        if (panel == null) return;
        final Panel p = panel;
        panel = null;
        p.close(() -> root.removeView(p));
        View back = tiles.isEmpty() ? hero : tiles.get(Math.max(0, lastTile));
        if (!(focused() instanceof FocusView) || !isHomeView(focused())) back.requestFocus();
    }

    private boolean isHomeView(View v) {
        for (ViewGroup p = (ViewGroup) v.getParent(); p != null; p = p.getParent() instanceof ViewGroup ? (ViewGroup) p.getParent() : null)
            if (p == home) return true;
        return false;
    }

    // ---------------------------------------------------------------- veille

    private boolean veilleOn() { return veille.getVisibility() == View.VISIBLE; }

    private void showVeille() {
        if (!resumed || veilleOn() || panel != null) return;
        veille.setAlpha(0f);
        veille.setVisibility(View.VISIBLE);
        veille.start();
        veille.animate().alpha(1f).setDuration(600).withEndAction(() -> home.setVisibility(View.INVISIBLE)).start();
    }

    private void hideVeille(boolean instant) {
        if (!veilleOn()) return;
        home.setVisibility(View.VISIBLE);
        if (instant) {
            veille.setVisibility(View.GONE);
            veille.stop();
            return;
        }
        // l'accueil remonte doucement pendant que la veille s'efface
        home.setTranslationY(Ui.px(30));
        home.animate().translationY(0).setDuration(650).setInterpolator(new DecelerateInterpolator(2f)).start();
        veille.animate().alpha(0f).setDuration(450).withEndAction(() -> { veille.setVisibility(View.GONE); veille.stop(); }).start();
    }

    private void armIdle() {
        root.removeCallbacks(idle);
        int m = getResources().getInteger(R.integer.idle_minutes);
        if (m > 0 && resumed) root.postDelayed(idle, m * 60000L);
    }

    // ---------------------------------------------------------------- cycle de vie

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        registerReceiver(tick, new IntentFilter(Intent.ACTION_TIME_TICK));
        updateClock();
        Weather.get(this, (t, l) -> {
            wx.setText(t + "°");
            Icon ic = new Icon(Icon.WEATHER, 0xFFF4F6FB);
            ic.setBounds(0, 0, Ui.px(42), Ui.px(42));
            wx.setCompoundDrawables(ic, null, null, null);
        });
        if (Walls.version(this) != wallVer) refreshWall();
        load(false);
        armIdle();
    }

    private int wallVer = -1;

    private void refreshWall() {
        wallVer = Walls.version(this);
        final Context c = getApplicationContext();
        Img.BG.execute(() -> {
            if (Walls.ensureHome(c)) Img.UI.post(() -> {
                root.setBackground(new BitmapDrawable(getResources(), Walls.home));
                resyncGlass(root);
                hero.reset();
                setCurrent(lastRow);
            });
        });
    }

    private void resyncGlass(View v) {
        if (v.getBackground() instanceof Frost) ((Frost) v.getBackground()).sync();
        if (v instanceof RoundButton) ((RoundButton) v).resync();
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) resyncGlass(((ViewGroup) v).getChildAt(i));
        v.invalidate();
    }

    @Override protected void onPause() {
        resumed = false;
        root.removeCallbacks(idle);
        try { unregisterReceiver(tick); } catch (Exception ignored) {}
        super.onPause();
    }

    @Override protected void onStop() {
        super.onStop();
        hideVeille(true);
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        // touche HOME alors qu'on est déjà sur l'accueil : retour à l'état de départ
        if (panel != null) closePanel();
        hideVeille(true);
        dock.smoothScrollTo(0, 0);
        lastTile = 0;
        hero.requestFocus();
    }

    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) hero.reset();
    }

    private void updateClock() {
        clock.setText(new SimpleDateFormat("HH:mm", Locale.FRENCH).format(new Date()));
    }

    // ---------------------------------------------------------------- télécommande

    private View focused() { return getWindow().getDecorView().findFocus(); }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        armIdle();
        int k = e.getKeyCode();
        if (veilleOn()) {
            if (e.getAction() == KeyEvent.ACTION_UP) {
                if (k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_NUMPAD_ENTER) hideVeille(false);
                else if (k != KeyEvent.KEYCODE_HOME && !isVolume(k)) veille.nudge();
            }
            return !isVolume(k) && k != KeyEvent.KEYCODE_HOME && k != KeyEvent.KEYCODE_POWER || super.dispatchKeyEvent(e);
        }
        if (k == KeyEvent.KEYCODE_BACK) {
            if (e.getAction() == KeyEvent.ACTION_UP && panel != null) closePanel();
            return true; // l'accueil ne se ferme jamais
        }
        if (k == KeyEvent.KEYCODE_MENU && e.getAction() == KeyEvent.ACTION_UP) {
            View f = focused();
            if (f instanceof DockTile && ((DockTile) f).app != null) {
                Apps.start(this, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ((DockTile) f).app.pkg)));
                return true;
            }
        }
        if (e.getAction() == KeyEvent.ACTION_DOWN && isDpad(k)) {
            if (panel != null) return panel.move(k) || true;
            View target = next(focused(), k);
            if (target != null) target.requestFocus();
            return true;
        }
        if (e.getAction() == KeyEvent.ACTION_UP && isDpad(k)) return true;
        return super.dispatchKeyEvent(e);
    }

    private static boolean isVolume(int k) {
        return k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_DOWN || k == KeyEvent.KEYCODE_VOLUME_MUTE;
    }

    private static boolean isDpad(int k) {
        return k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT || k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN;
    }

    private View next(View f, int k) {
        boolean L = k == KeyEvent.KEYCODE_DPAD_LEFT, R = k == KeyEvent.KEYCODE_DPAD_RIGHT,
                U = k == KeyEvent.KEYCODE_DPAD_UP, D = k == KeyEvent.KEYCODE_DPAD_DOWN;
        if (f == null) return hero;
        int ti = tiles.indexOf(f), ri = rows.indexOf(f), bi = top.indexOf(f);
        if (ti >= 0) {
            if (L) return ti > 0 ? tiles.get(ti - 1) : null;
            if (R) return ti < tiles.size() - 1 ? tiles.get(ti + 1) : null;
            if (U) {
                int[] p = new int[2];
                f.getLocationOnScreen(p);
                boolean underList = p[0] + f.getWidth() / 2 > Ui.px(1264);
                return underList && !rows.isEmpty() ? rows.get(Math.min(lastRow, rows.size() - 1)) : hero;
            }
            return null;
        }
        if (f == hero) {
            if (U) return top.get(0);
            if (R) return rows.isEmpty() ? null : rows.get(Math.min(lastRow, rows.size() - 1));
            if (D) return tiles.isEmpty() ? null : tiles.get(Math.min(lastTile, tiles.size() - 1));
            return null;
        }
        if (ri >= 0) {
            if (U) return ri > 0 ? rows.get(ri - 1) : top.get(top.size() - 1);
            if (D) return ri < rows.size() - 1 ? rows.get(ri + 1) : (tiles.isEmpty() ? null : tiles.get(Math.min(lastTile, tiles.size() - 1)));
            if (L) return hero;
            return null;
        }
        if (bi >= 0) {
            if (L) return bi > 0 ? top.get(bi - 1) : null;
            if (R) return bi < top.size() - 1 ? top.get(bi + 1) : null;
            if (D) return rows.isEmpty() ? hero : rows.get(0);
            return null;
        }
        return hero;
    }

    // ---------------------------------------------------------------- dock défilant

    /**
     * Le dock ne défile que lorsque la tuile choisie approche d'un bord (pas de recentrage, donc pas
     * d'aller-retour), avec fondu latéral seulement du côté où il reste des apps.
     */
    static final class DockScroll extends HorizontalScrollView {
        DockScroll(Context c) {
            super(c);
            setHorizontalScrollBarEnabled(false);
            setHorizontalFadingEdgeEnabled(true);
            setFadingEdgeLength(Ui.px(110));
            setClipToPadding(false);
            setFocusable(false);
            setClipChildren(false); // la tuile qui saute dépasse de la rangée ; le conteneur découpe aux bords du dock
            setDescendantFocusability(FOCUS_AFTER_DESCENDANTS);
            setOverScrollMode(OVER_SCROLL_NEVER);
            setSmoothScrollingEnabled(true);
        }

        @Override public boolean executeKeyEvent(KeyEvent e) { return false; }

        @Override protected int computeScrollDeltaToGetChildRectOnScreen(android.graphics.Rect r) { return 0; }

        @Override protected float getTopFadingEdgeStrength() { return 0; }

        @Override protected float getBottomFadingEdgeStrength() { return 0; }

        void reveal(View t) {
            int x = getScrollX(), w = getWidth();
            if (w == 0) return;
            int pad = Math.min(Ui.px(220), Math.round(w * .16f));
            int m = Ui.px(DockTile.MARGIN);
            int a = t.getLeft() + m - x, b = t.getRight() - m - x;
            if (a < pad) smoothScrollBy(a - pad, 0);
            else if (b > w - pad) smoothScrollBy(b - (w - pad), 0);
        }
    }
}
