package com.star4droid.star2d.ui.panels;

import android.content.Context;
import android.view.View;

import com.star4droid.star2d.evo.R;
import com.star4droid.star2d.ui.BuildConsole;
import com.star4droid.star2d.ui.EditorShell;
import com.star4droid.star2d.ui.PanelHost;
import com.star4droid.star2d.ui.Tr;

/**
 * The build console as a dock tab (Unity's Console panel): the same {@link BuildConsole} the shell shows over the
 * bottom of the work area, so build errors are reachable from the dock too, next to the Elements and Properties.
 */
public class ConsolePanel implements PanelHost.Panel {
    private final EditorShell shell;
    private BuildConsole view;

    public ConsolePanel(EditorShell shell) {
        this.shell = shell;
    }

    @Override public String title() { return Tr.t("console_title", "Console"); }
    @Override public int icon() { return R.drawable.ic_s2_console; }

    @Override
    public View view(Context c) {
        if (view == null) view = shell.buildConsoleView();
        // the same console the shell floats over the work area: from now on the tab owns it
        if (view != null && !view.isDocked()) {
            if (view.getParent() instanceof android.view.ViewGroup) ((android.view.ViewGroup) view.getParent()).removeView(view);
            view.setDocked(true);
            view.rebuild();
        }
        return view;
    }

    @Override
    public void onShown() {
        if (view != null) view.rebuild();
    }
}
