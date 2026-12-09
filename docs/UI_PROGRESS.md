# Star2D — Editor redesign progress

Living status of the "Unity-inspired professional editor" work. `docs/EDITOR_UI.md` is the design-system
contract; this file says what is **done**, what is **next**, and how each piece was verified.

Legend: ✅ implemented · 🔧 implemented, needs a device pass · ⏳ planned.

---

## Stage 1 — Repository inspection (done)

* Architecture understood: `EditorActivity` hosts a full-screen LibGDX canvas (`R.layout.editor`,
  `com.star4droid.star2d.Items.Editor`) with a **native Android UI** on top: `ui/EditorShell` (top bar, tools
  rail, dock, play/build plumbing), `ui/PanelHost` (tabbed dock), `ui/panels/*` (Elements, Properties, Events,
  Joints, Variables, Timeline, Files, AI, Git, Settings), `Views/ProjectsHomeView` (home screen), plus the
  engine side `editor/LibgdxEditor` + `editor/TestApp` + `editor/ui/ControlLayer` (bridge = `ui/Bridge`,
  GL thread ⇄ UI thread).
* No UI toolkit rewrite was needed: everything is Views + `Ui` helpers, which is what this redesign extends.

## Stage 2 — Design system (done)

✅ `res/values/dimens.xml` — `s2_*` spacing / radius / stroke / touch / type / elevation scale.
✅ `res/values/colors.xml` — `s2_*` palette mirrored from `Ui` tokens; home palette aligned to it.
✅ 11 new `s2_*` drawables (surfaces, input, primary/ghost buttons, chip, toolbar, divider, scrim, selected, section).
✅ `S2.*` component styles in `styles.xml`.
✅ 10 new `ic_s2_*` vectors (zoom out, play arrow, save-as, project, auto-fix, console, drag handle, lock-all, folder-new, visibility frame).

## Stage 3 — Landscape workspace (done)

✅ Manifest: `EditorActivity` → `sensorLandscape`; runtime re-asserts landscape in `setOrienationChanger`
(portrait *games* still run portrait via `LandscapePlayer` / `PortraitPlayer`).
✅ Two landscape workspaces with a switch in the overflow menu (`dock_bottom` pref):
dock **beside** the canvas (default, Inspector on the right) and dock **under** the canvas (wide project browser).
✅ Dock: resize (remembered), minimize, maximize, tabs; portrait fallback kept.

## Stage 4 — Toolbar, hierarchy, viewport, inspector, project browser

✅ Top bar: back/exit, **project ▸ scene** breadcrumb, inline scene tools, undo/redo, save,
**Play / Pause / Stop** cluster (Pause becomes Resume; both appear only while a game runs), overflow menu.
✅ Overflow menu (all real actions): Build & export → `EditorActivity.exportProject`, editor settings,
dock position, reset layout, help, AI assistant, donate, close project.
✅ Scene-view strip over the canvas: zoom out / fit / in, grid toggle, grid **snapping** (real rounding in
`LibgdxEditor`'s move tool, children follow).
✅ Tools rail: add, select/move/scale/rotate, axis lock, duplicate, lock, delete, centre camera, 3D layer/view,
errors, **Panels** (opens the dock menu).
✅ Hierarchy (`ElementsPanel`) — already complete (nesting, search, visibility, lock, rename, duplicate,
reorder, prefabs, 3D parts); unchanged except the shared styling pass.
✅ Inspector (`PropertiesPanel`) — schema-driven collapsible sections from `map.json` / `map3d.json`; unchanged.
✅ Project/asset browser (`FilesPanel`): **Copy / Cut / Paste** (real file copy, unique names), **select all / clear**
in the header, **multi-select** with batch copy / cut / delete, plus the existing create / import / rename /
duplicate / delete / share. Copy and Cut say how many files they took and reveal the Paste button immediately.
✅ Console: one `BuildConsole`, two homes — floating over the work area, or a dock tab (`ConsolePanel`);
the errors button always reaches it (it dims instead of disappearing when nothing failed); build errors still
open the block/Java location on tap. A dock tab with nothing to report says so instead of being blank.
✅ Scene view strip shows the **live zoom percentage** (tap it = fit); it folds to zoom-only on a narrow canvas.
✅ Camera preview is a tools-rail button (3D scenes), next to the other viewport tools.

## Stage 5 — Existing screens

✅ Home (`ProjectsHomeView`): palette + surfaces unified with the editor, restrained radii, chips, buttons.
✅ Project cards: the canvas picture saved on close, else a **preview composed from the project's own first scene**
(one shared `renderScene()` with the template gallery, libGDX colour rules, y-up→y-down flip, 3D mark in the corner).
Verified by rendering the same algorithm with Pillow over six examples (`docs/preview-sheet.png`).
✅ Code editor (`CodeEditorActivity`): bar buttons share the editor's button size / ripple / tooltip, save is a
44dp target, the layout's greys are painted from the tokens, and the "problems" button now opens the analyzer.
✅ Animation editor (`AnimationActivity`): containers on the surface token, file rows as cards, coloured action chips.
✅ Existing editor dialogs (export, colour picker, dialogs, project settings) already use `Ui` tokens.
⏳ Remaining native screens to sweep with `S2.*` / `s2_*`: block creator, world builder panels and a few dialogs
built on the LibGDX VisUI skin (the palette already matches, the components are the old ones).

## Stage 6 — Templates

✅ Template gallery: **real scene previews** composed off the UI thread from each example's first scene
(scene JSON + its pictures on the scene's own background), letter tile as the fallback, 2D/3D badge,
category chip, short description, "Use Template" on the card.
🔧 `useTemplate` still copies the example into a new project (unchanged, working); name/validation dialog unchanged.

## Stage 7 — Touch & responsiveness

✅ 44dp touch targets (icon-size setting still scales them), long-press menus everywhere, pinch zoom / two-finger
pan in the viewport (engine), resizable + minimizable dock, scrollable panels, `Ui.fitDialog` for landscape.
✅ Remembered workspace: open tabs, selected tab, dock size, dock position, grid / snap state.
✅ **Reset layout** restores Elements + Properties.

## Stage 8 — Verdict on "every control works"

Swept every native editor surface for dead controls (a click listener with an empty body, a button with no
listener, a menu item with no action). Found and fixed:
* `R.id.info` in the code editor — had no listener at all; now opens the analyzer's problem list.
* the errors button used to hide itself whenever the last build was clean (looked like a dead control).
* the scene-tools camera-preview button had been moved out of the tool strip and never re-added anywhere.

Remaining empty listeners are `VisualScriptingView`'s canvas/tap surfaces (gesture hosts, by design).

## Stage 9 — Verification status

* Java: all 763 sources parse (`javalang`); every touched call site, resource id and helper checked by script.
* Resources: every XML well-formed; every `@drawable/@color/@dimen/@style/@string` and `R.*` reference from the
  touched files resolves (remaining unresolved ones are `android.R` references, which are valid).
* ❌ **Not compiled**: this sandbox has no JDK and no Android SDK, and the Gradle/Google Maven hosts are blocked.
  `./gradlew :app:assembleDebug` must be run on a machine with the toolchain (JDK 21 + SDK) before release.

## Next

1. Compile + install on a landscape phone/tablet; fix what the compiler/device reports.
2. Device pass on the two dock workspaces, the transport cluster, the scene-view strip and the console dock tab.
3. Sweep the remaining native screens (code editor, block creator, animation editor) onto `S2.*`.
4. Optional: drag-and-drop from the asset browser into the scene viewport; per-scene camera bookmarks.
