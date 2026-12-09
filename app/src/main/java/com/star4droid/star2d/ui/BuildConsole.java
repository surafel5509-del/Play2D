package com.star4droid.star2d.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.star4droid.star2d.CodeEditor.smart.BuildError;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Bottom console with the errors of the last build: one card per error with an "Open file" button
 * (blocks open the block editor at the block, Java opens the code editor at the line). Scrolls, has Clear / Close.
 */
public class BuildConsole extends LinearLayout {

    public interface Opener {
        void open(BuildError e);
    }

    private final ArrayList<BuildError> errors = new ArrayList<>();
    private final LinearLayout list;
    private final TextView title;
    private final ScrollView scroll;
    private Opener opener;
    private Runnable onVisibilityChange;
    private String extraText;
    private boolean docked;

    public BuildConsole(Context c) {
        super(c);
        setOrientation(VERTICAL);
        setBackground(Ui.rounded(Ui.SURFACE, Ui.dp(c, 14), Ui.BORDER, Ui.dp(c, 1)));
        setElevation(Ui.dp(c, 12));
        setClipToPadding(false);
        setVisibility(GONE);
        setClickable(true); // swallow touches so they don't reach the canvas below

        LinearLayout head = new LinearLayout(c);
        head.setOrientation(HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(Ui.dp(c, 14), Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 6));
        title = Ui.text(c, "", 15, Ui.TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        head.addView(title, Ui.weight(1));
        head.addView(Ui.button(c, 0, Tr.t("console_copy_all", "Copy all errors"), false, v -> {
            String t = allText();
            if (!t.isEmpty()) Dialogs.copy(getContext(), t);
        }));
        // a real grip: each tap gives the list more room (phones have no drag handles for panels)
        ImageView grow = Ui.iconButton(c, R.drawable.ic_s2_expand_less, Tr.t("console_grow", "Grow / shrink"), null);
        grow.setOnClickListener(v -> setHeightPx(getHeight() >= Ui.usableHeight(c) - Ui.dp(c, 200)
                ? Ui.dp(c, 160) : getHeight() + Ui.dp(c, 120)));
        head.addView(grow);
        head.addView(new View(c), new LinearLayout.LayoutParams(Ui.dp(c, 6), 1));
        head.addView(Ui.button(c, 0, Tr.t("console_clear", "Clear"), false, v -> clear()));
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(Ui.dp(c, 6), 1);
        head.addView(new View(c), gap);
        head.addView(Ui.button(c, 0, "✕", false, v -> requestClose()));
        addView(head, Ui.matchWrap());

        View line = new View(c);
        line.setBackgroundColor(Ui.BORDER);
        addView(line, new LayoutParams(LayoutParams.MATCH_PARENT, 1));

        scroll = new ScrollView(c);
        scroll.setFillViewport(true);
        list = Ui.column(c);
        list.setPadding(Ui.dp(c, 10), Ui.dp(c, 8), Ui.dp(c, 10), Ui.dp(c, 10));
        scroll.addView(list, new ScrollView.LayoutParams(ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
    }

    public void setOpener(Opener o) {
        opener = o;
    }

    public void setOnVisibilityChange(Runnable r) {
        onVisibilityChange = r;
    }

    public int count() {
        return errors.size() + (extraText != null ? 1 : 0);
    }

    /** Replace the list with these errors and show the console. */
    public void show(List<BuildError> es, String plainText) {
        errors.clear();
        if (es != null) errors.addAll(es);
        extraText = errors.isEmpty() && plainText != null && !plainText.trim().isEmpty() ? plainText : null;
        rebuild();
        if (count() > 0) reveal();
    }

    /** Every error as plain text, ready for the clipboard. */
    public String allText() {
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (BuildError e : errors) {
            sb.append(++n).append(") ");
            if (e.target == BuildError.TARGET_BLOCK) sb.append("Block: ").append(e.blockTitle == null || e.blockTitle.isEmpty() ? "#" + e.blockIndex : e.blockTitle);
            else {
                String f = e.target == BuildError.TARGET_JAVA && e.targetFile != null ? e.targetFile : e.file;
                sb.append(f == null ? "" : new File(f).getName()).append(':').append(e.target == BuildError.TARGET_JAVA ? e.targetLine : e.line);
            }
            if (e.origin != null && !e.origin.isEmpty()) sb.append("  [").append(e.origin).append(']');
            sb.append('\n').append(e.message).append("\n\n");
        }
        if (extraText != null) sb.append(extraText).append('\n');
        return sb.toString().trim();
    }

    /**
     * The console's own close button: a floating console hides; a docked one closes its tab (the dock would
     * otherwise keep showing a console the user just dismissed).
     */
    public void requestClose() {
        if (docked && onCloseDock != null) {
            onCloseDock.run();
            return;
        }
        hide();
    }

    /** Set by the shell: closes the console's dock tab. */
    public void setOnCloseDock(Runnable r) {
        onCloseDock = r;
    }

    private Runnable onCloseDock;

    public void reveal() {
        if (docked) return; // the dock shows the console itself (its tab is open or not)
        setVisibility(VISIBLE);
        scroll.post(() -> scroll.scrollTo(0, 0));
        if (onVisibilityChange != null) onVisibilityChange.run();
    }

    /**
     * Docked in the dock (fills its panel) or floating over the bottom of the work area.
     * "Docked" is only true while the dock actually holds this view (it then takes it over): a flag alone would
     * make the dock's tab look empty and drop the console, so the caller passes what its tab shows.
     */
    public void setDocked(boolean docked) {
        boolean real = docked && getParent() != null && !(getParent() instanceof android.widget.FrameLayout);
        if (this.docked == real) return;
        this.docked = real;
        android.view.ViewGroup.LayoutParams lp = getLayoutParams();
        if (lp != null) {
            lp.width = android.view.ViewGroup.LayoutParams.MATCH_PARENT;
            lp.height = real ? android.view.ViewGroup.LayoutParams.MATCH_PARENT : Ui.dp(getContext(), 200);
            setLayoutParams(lp);
        }
        if (real) setVisibility(VISIBLE);
    }

    public boolean isDocked() {
        return docked;
    }

    /** Grows (or shrinks) the console: dragged by its top edge / the grip button on touch screens. */
    public void setHeightPx(int h) {
        if (!(getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams)) return;
        android.view.ViewGroup.LayoutParams lp = getLayoutParams();
        int max = Math.max(Ui.dp(getContext(), 160), Ui.usableHeight(getContext()) - Ui.dp(getContext(), 140));
        lp.height = Math.max(Ui.dp(getContext(), 140), Math.min(max, h));
        setLayoutParams(lp);
    }

    public boolean isOpen() {
        return getVisibility() == VISIBLE;
    }

    public void hide() {
        setVisibility(GONE);
        if (onVisibilityChange != null) onVisibilityChange.run();
    }

    public void clear() {
        errors.clear();
        extraText = null;
        rebuild();
        hide();
    }

    /** Rows are laid out differently in portrait and landscape; call again after rotation. */
    public void rebuild() {
        Context c = getContext();
        boolean land = Ui.isLandscape(c);
        title.setText(Tr.t("console_title", "Errors") + "  (" + count() + ")");
        list.removeAllViews();
        if (errors.isEmpty() && extraText == null) {
            // docked with nothing to report (Unity's "No errors" console)
            TextView none = Ui.text(c, Tr.t("console_empty", "No errors. Press Play to build and run the scene."), 13, Ui.TEXT_3);
            none.setPadding(Ui.dp(c, 4), Ui.dp(c, 12), Ui.dp(c, 4), Ui.dp(c, 12));
            list.addView(none, Ui.matchWrap());
        }
        for (BuildError e : errors) list.addView(row(c, e, land), rowParams(c));
        if (extraText != null) {
            TextView t = Ui.text(c, extraText, 12.5f, Ui.TEXT);
            t.setTypeface(Typeface.MONOSPACE);
            t.setTextIsSelectable(true);
            t.setPadding(Ui.dp(c, 12), Ui.dp(c, 10), Ui.dp(c, 12), Ui.dp(c, 10));
            t.setBackground(Ui.rounded(Ui.SURFACE_2, Ui.dp(c, 10), 0x55EF5350, Ui.dp(c, 1)));
            list.addView(t, rowParams(c));
        }
    }

    private LayoutParams rowParams(Context c) {
        LayoutParams lp = Ui.matchWrap();
        lp.bottomMargin = Ui.dp(c, 8);
        return lp;
    }

    private View row(Context c, final BuildError e, boolean land) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(land ? HORIZONTAL : VERTICAL);
        card.setGravity(land ? Gravity.CENTER_VERTICAL : Gravity.START);
        card.setPadding(Ui.dp(c, 12), Ui.dp(c, 10), Ui.dp(c, 12), Ui.dp(c, 10));
        card.setBackground(Ui.rounded(Ui.SURFACE_2, Ui.dp(c, 10), 0x55EF5350, Ui.dp(c, 1)));

        LinearLayout text = Ui.column(c);
        String where;
        if (e.target == BuildError.TARGET_BLOCK) {
            where = Tr.t("console_block", "Block") + ": " + (e.blockTitle == null || e.blockTitle.isEmpty() ? "#" + e.blockIndex : e.blockTitle);
        } else {
            String f = e.target == BuildError.TARGET_JAVA && e.targetFile != null ? e.targetFile : e.file;
            int line = e.target == BuildError.TARGET_JAVA ? e.targetLine : e.line;
            where = (f == null ? "" : new File(f).getName()) + ":" + line;
        }
        TextView w = Ui.text(c, where, 13, Ui.DANGER);
        w.setTypeface(Typeface.DEFAULT_BOLD);
        w.setSingleLine(true);
        w.setEllipsize(TextUtils.TruncateAt.END);
        text.addView(w, Ui.matchWrap());
        if (e.origin != null && !e.origin.isEmpty()) {
            TextView o = Ui.text(c, e.origin, 11.5f, Ui.TEXT_3);
            o.setSingleLine(true);
            o.setEllipsize(TextUtils.TruncateAt.END);
            text.addView(o, Ui.matchWrap());
        }
        TextView m = Ui.text(c, e.message, 13, Ui.TEXT);
        m.setTextIsSelectable(true);
        LayoutParams mp = Ui.matchWrap();
        mp.topMargin = Ui.dp(c, 4);
        text.addView(m, mp);

        if (land) {
            card.addView(text, Ui.weight(1));
        } else {
            card.addView(text, Ui.matchWrap());
        }
        if (e.target != BuildError.TARGET_NONE) {
            View b = Ui.button(c, 0, Tr.t("console_open", "Open file"), true, v -> {
                if (opener != null) opener.open(e);
            });
            LayoutParams bp = land ? new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
                    : new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            if (land) bp.setMarginStart(Ui.dp(c, 12));
            else bp.topMargin = Ui.dp(c, 8);
            card.addView(b, bp);
        }
        return card;
    }

    @Override
    protected void onMeasure(int w, int h) {
        int max = MeasureSpec.getSize(h);
        float frac = Ui.isLandscape(getContext()) ? 0.62f : 0.5f;
        int cap = max > 0 ? (int) (max * frac) : Integer.MAX_VALUE;
        super.onMeasure(w, MeasureSpec.makeMeasureSpec(Math.min(cap, Integer.MAX_VALUE >> 3), MeasureSpec.AT_MOST));
    }
}
