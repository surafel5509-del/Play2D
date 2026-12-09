# Editor design system (Star2D / Star3D)

This document is the contract for the **landscape-first, Unity-inspired editor UI**. Every native Android
screen (home, editor shell, dock panels, dialogs) is expected to use it instead of ad-hoc styling.

Read this before adding or changing any editor UI.

---

## 1. The one source of truth

| Layer | File | What lives there |
|---|---|---|
| Runtime tokens | `ui/Ui.java` | `BG`, `SURFACE`, `SURFACE_2`, `SURFACE_3`, `BORDER`, `ACCENT`, `ACCENT_SOFT`, `TEXT*`, `DANGER`, `SUCCESS`, `WARNING`, helpers (`dp`, `rounded`, `ripple`, `toggleBg`, `iconButton`, `button`, `input`, `divider`). |
| XML tokens | `res/values/colors.xml` → `s2_*` | The same palette for XML layouts, mirrored from `Ui.java`. |
| Spacing / size scale | `res/values/dimens.xml` → `s2_*` | `s2_space_0..10`, `s2_radius_xs..xl`, `s2_stroke`, `s2_touch_min` (44dp), `s2_icon_btn`, `s2_toolbar_h`, `s2_field_h`, `s2_btn_h`, `s2_panel_w`, `s2_rail_w`, `s2_text_xs..xxl`, `s2_elev_1..3`. |
| Drawables | `res/drawable/s2_*.xml` | `s2_surface`, `s2_surface_raised`, `s2_input`, `s2_btn_primary`, `s2_btn_ghost`, `s2_chip`, `s2_toolbar`, `s2_divider_h`, `s2_scrim`, `s2_selected`, `s2_section`. |
| Component styles | `res/values/styles.xml` → `S2.*` | `S2.Bar`, `S2.Panel`, `S2.Card`, `S2.Section`, `S2.Button.Primary`, `S2.Button.Ghost`, `S2.Chip`, `S2.Title`, `S2.Subtitle`, `S2.Label`, `S2.Divider`, `S2.IconButton`. |
| Icons | `res/drawable/ic_s2_*.xml` (+ `fl_*` Fluent twins) | `EdIcons.map()` swaps `ic_s2_x` for a Fluent `fl_x` when one exists; `EdIcons.button()` / `EdIcons.set()` keep colours consistent. |
| Home screen | `home_*` colours / drawables | Same palette as the editor: `home_bg`/`home_header`/`home_surface` = `#17191D`/`#202328`, borders `#32373F`, accent `#2196F3`. |

**Rule:** Java UI code uses `Ui` + `EdIcons`. XML layouts use `s2_*` / `S2.*`.
Never hard-code a colour, size or corner radius that already has a token.

---

## 2. Layout grammar

Landscape is the editing orientation (manifest `sensorLandscape`, re-asserted at runtime in
`EditorActivity.setOrienationChanger`; a portrait *game* still runs portrait via `PortraitPlayer`).

```
┌─────────────────────────────────────────────────────────────────────────────┐
│ top bar   ← project ▸ scene · scene tools (scroll) · undo/redo · save ·     │
│             play/pause/stop · overflow menu                                 │
├────┬────────────────────────────────────────────────┬───────────────────────┤
│ t  │ scene viewport                                 │  right dock           │
│ o  │   (LibGDX canvas, always full screen under,    │  ┌ tabs ────────────┐ │
│ o  │    NativeUI chrome floats over it)             │  │ Elements │ Props │ │
│ l  │   ┌ scene view strip: − fit + │ grid │ snap ┐  │  ├──────────────────┤ │
│ s  │   └──────────────────────────────────────────┘  │  │ panel content    │ │
│    │                                                │  └──────────────────┘ │
└────┴────────────────────────────────────────────────┴───────────────────────┘
```

* **Top bar** (`EditorShell.buildTopBar`): back/exit, project+scene breadcrumb, inline scene tools
  (landscape), undo/redo, save, Play / Pause / Stop cluster, overflow menu.
  Play is green, Stop is red, Pause turns into Resume while a game is paused.
* **Tools column** (`buildTools(vertical=true)`): add, select/move/scale/rotate, axis lock,
  duplicate, lock, delete, centre camera, 3D layer/view, errors. Docked strip, not a floating card.
* **Viewport** is the canvas; chrome must never cover it for long. `middle` is the FrameLayout that
  tracks the canvas area, `sceneViewBar` is a floating strip at its top edge (zoom out / fit / in, grid,
  snap). The dock is *never* drawn over the canvas: it takes its own space in the work row/column.
* **Console** (Unity's Console panel): the build console is one view (`ui/BuildConsole`) with two homes — a
  floating bar over the bottom of the work area, or the dock tab `ui/panels/ConsolePanel`. The errors button
  (`ic_s2_bug`) reveals it; when its tab is open the dock owns it, otherwise the shell floats it.
* **Dock** (`ui/PanelHost`): tabs + selected panel, resizable (grip), minimizable (icon column in
  landscape), maximizable (takes the work area). Two landscape workspaces:
  * `dock_bottom = false` (default) — dock beside the canvas, Inspector on the right.
  * `dock_bottom = true` — dock under the canvas, a wide project browser, like Unity's Project panel.
* **Portrait** is a fallback: same parts in a column, dock under the tools bar.

---

## 3. Panel contract (`PanelHost.Panel`)

```java
String title();               // tab label
int icon();                   // ic_s2_* resource (Fluent twin used automatically)
View view(Context c);         // build once, cache, return the same view
default View[] headerActions(Context c)  // buttons in the panel's sub-header
default void onShown() / onHidden()
```

* Panels are **cached**: build expensive content once, then refresh on `onShown()`.
* Use `PanelHost.listRow(...)` for list rows, `Ui.sectionLabel` for group titles,
  `Ui.input` for fields, `Ui.toggleBg` for segmented choices.
* Never block the UI thread on file I/O; use an executor and post back (`FilesPanel.io` is the model).
* Editor state lives on the GL thread: read it with `Bridge.query(work, result)` and change it with
  `Bridge.gl(runnable)`. Never touch actors from the UI thread.

---

## 4. Remembered workspace

| Pref key | Meaning |
|---|---|
| `dock_open_tabs` | comma-separated saved panel keys (class names) |
| `dock_current_tab` | selected panel key |
| `dock_size_land`, `dock_size_port` | dock size as a fraction of the screen |
| `dock_bottom` | landscape workspace (side / bottom) |
| `editor_show_grid` | grid visible on the canvas |
| `editor_snap` | grid snapping while dragging (`editor_snap_step` default 50) |

`EditorShell.restoreWorkspace()/rememberWorkspace()` keeps tabs; `PanelHost.saveSizes()` writes the grip size;
**Menu ▸ Reset layout** (`resetWorkspace()`) clears all of it and returns to Elements + Properties.

---

## 5. Strings

Two layers, both keyed by the same name:

* `res/values/strings.xml` — for the few XML layouts that still exist (home cards, editor dialogs).
* `assets/i18n/strings.properties` (+ `strings_en_GB`, `_ar_SD`, `_fr_US`, `_br_US`, `_ru_US`, `_es_US`) — the
  runtime dictionary read by `Tr.t(key)`; Java always passes the English default: `Tr.t("ui_snap", "Snap to grid")`.
  `Tr.t` normalises `"Snap to grid"` → `snapToGrid`-style keys, so prefer an explicit key.

A new string goes into **both** (and into `strings.properties` + `strings_en_GB.properties` at minimum, so a
translator can find it). Never ship a literal in Java.

## 6. Touch rules

* Any tap target ≥ 44dp (`Ui.buttonDp` returns 36/44/52 depending on the icon-size setting).
* Primary tap = select / act. Long press = context menu (`IconMenu` / `IconPopupMenu`).
* Viewport: one finger = the active tool, two fingers = pan + pinch zoom (engine side).
* Dialogs: `Ui.fitDialog(dialog)` so they never exceed the landscape height.
* Text inputs: `Ui.input` already sets the dark theme, accent caret and IME options.

---

## 7. Icons

* Add a new glyph as a 24×24 `ic_s2_<name>.xml` vector (Material/Unity-like geometry, single path).
* If a Fluent icon `fl_<name>` exists it is used automatically; colour icons keep their own tint.
* Use `EdIcons.button(ctx, R.drawable.ic_s2_x, label, listener)` for toolbar/rail buttons so size,
  ripple and content description stay consistent.

---

## 8. Adding a screen (checklist)

1. Background `Ui.BG` (or `@color/s2_bg`), surfaces `Ui.SURFACE` / `@drawable/s2_surface`.
2. Headings with `Ui.sectionLabel` / `S2.Label`, titles with `S2.Title`.
3. Buttons: `Ui.button(..., primary)` or `S2.Button.Primary/Ghost`; no oversized pills.
4. Corner radius 4–8dp, hairline borders, no gradients except the primary accent button.
5. Landscape: everything reachable without scrolling horizontally; panels scroll vertically only.
6. Wire real behaviour — **no placeholder buttons**. If a feature cannot be wired yet, keep the
   existing implementation and document it here.

---

## 9. Engine features referenced by this UI (do not rename)

* `LibgdxEditor.showGrids/isShowingGrids/getGridSizeX/getGridSizeY/setSnapStep/setScale/getZoom/
  getSceneWidth/getSceneHeight/isLandscape`
* `TestApp.isPlaying/getPlayingStage/play(null)` and `StageImp.Pause()/Resume()` (the transport).
* `ControlLayer.actionPlay/actionUndo/actionRedo/actionSetTouchMode/actionSetAxisLock/actionDeleteSelected`.
* `EditorActivity.exportProject(File)` (Build & export in the overflow menu).

---

## 10. Progress

See `docs/UI_PROGRESS.md` for what is implemented, what still needs a device pass and how it was verified.

## 11. Build

`./gradlew :app:assembleDebug` (JDK 21, Android SDK). The repository ships no offline SDK, so a
sandbox without one cannot compile; the UI work in this branch was verified by full-file Java parsing
(`javalang`), resource-reference checks and manual review of every touched call site.
