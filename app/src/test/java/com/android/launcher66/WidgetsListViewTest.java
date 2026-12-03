package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The drawer's widgets as a list of apps (G1): one row for each app, in the order of their names, with its counts; a tap
 * opens a row and closes the one open; the search keeps the apps and entries that match. The entries are plain strings
 * here ("package/label/w" for a widget, "/s" for a shortcut) and the cells plain views, which is what the host is for.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, qualifiers = "w1080dp-h2340dp-port-mdpi")
public class WidgetsListViewTest {

    private static final class FakeHost implements WidgetsListView.Host {
        /** The sizes the cells' previews had, as the launcher's host remembers them. */
        final java.util.Map<Object, int[]> shown = new java.util.HashMap<>();

        @Override
        public int[] knownPreviewSize(Object rawInfo, int boxWidth, int boxHeight) {
            return shown.get(rawInfo);
        }

        @Override
        public View makeCell(Object rawInfo, ViewGroup parent, int width, int height) {
            TextView cell = new TextView(parent.getContext());
            cell.setText(rawInfo.toString());
            return cell;
        }

        @Override
        public void loadPreview(View cell, Object rawInfo, int width, int height) {
        }

        @Override
        public Drawable appIcon(String packageName) {
            return null;
        }

        @Override
        public String appLabel(String packageName) {
            if (packageName.startsWith("p.a")) {
                return "App " + packageName.substring(3);   // the many apps of anOpenedRowStaysWhereItWasTapped
            }
            return packageName.equals("p.clock") ? "Clock" : packageName.equals("p.music") ? "Music" : "Weather";
        }

        @Override
        public String entryLabel(Object rawInfo) {
            return rawInfo.toString().split("/")[1];
        }

        @Override
        public String packageOf(Object rawInfo) {
            return rawInfo.toString().split("/")[0];
        }

        @Override
        public boolean isShortcut(Object rawInfo) {
            return rawInfo.toString().endsWith("/s");
        }

        @Override
        public int[] entrySpan(Object rawInfo) {
            return isShortcut(rawInfo) ? null : new int[] {4, 2};
        }

        @Override
        public CharSequence entryDescription(Object rawInfo) {
            return rawInfo.toString().startsWith("p.clock") ? "The time, large" : null;
        }
    }

    private static WidgetsListView list() {
        return list(new FakeHost());
    }

    private static WidgetsListView list(FakeHost host) {
        Context context = RuntimeEnvironment.getApplication();
        WidgetsListView view = new WidgetsListView(context);
        view.setHost(host);
        List<Object> raw = new ArrayList<>(Arrays.asList("p.weather/Forecast/w", "p.clock/Alarm/s", "p.clock/Analog/w",
                "p.clock/Digital/w", "p.music/Player/w", "p.music/Playlist/s", "p.music/Radio/s", "p.music/Album/s"));
        view.setWidgets(raw);
        layOut(view);
        return view;
    }

    private static void layOut(WidgetsListView view) {
        view.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2340, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, 1080, 2340);
    }

    /** The two lines of the row at a position: the name and the counts. */
    private static String[] row(WidgetsListView view, int position) {
        RecyclerView list = view.list();
        RecyclerView.Adapter<RecyclerView.ViewHolder> adapter = list.getAdapter();
        RecyclerView.ViewHolder holder = adapter.onCreateViewHolder(list, adapter.getItemViewType(position));
        adapter.onBindViewHolder(holder, position);
        LinearLayout text = (LinearLayout) ((LinearLayout) holder.itemView).getChildAt(1);
        return new String[] {((TextView) text.getChildAt(0)).getText().toString(),
                ((TextView) text.getChildAt(1)).getText().toString()};
    }

    @Test
    public void oneRowForEachAppInTheOrderOfTheirNamesWithTheirCounts() {
        WidgetsListView view = list();
        assertEquals(3, view.groups().size());
        assertEquals("Clock", row(view, 0)[0]);
        assertEquals("2 widgets, 1 shortcut", row(view, 0)[1]);
        assertEquals("Music", row(view, 1)[0]);
        assertEquals("1 widget, 3 shortcuts", row(view, 1)[1]);
        assertEquals("Weather", row(view, 2)[0]);
        assertEquals("a count of none is left out", "1 widget", row(view, 2)[1]);
    }

    @Test
    public void aTapOpensARowAndClosesTheOneOpen() {
        WidgetsListView view = list();
        assertNull(view.expanded());
        assertEquals(3, view.list().getAdapter().getItemCount());
        view.toggle("p.clock");
        assertEquals("p.clock", view.expanded());
        assertEquals("its content is a row of the list", 4, view.list().getAdapter().getItemCount());
        view.toggle("p.music");
        assertEquals("one open at a time", "p.music", view.expanded());
        assertEquals(4, view.list().getAdapter().getItemCount());
        view.toggle("p.music");
        assertNull(view.expanded());
        assertEquals(3, view.list().getAdapter().getItemCount());
    }

    /**
     * Round 35, the item menu's Widgets: the whole list with the app's row open at its top and the search empty; an app
     * the list does not have yet opens when its widgets come, unless the list was reset (the drawer closed) first.
     */
    @Test
    public void theItemMenusWidgetsOpensTheAppsRowAtTheTop() {
        WidgetsListView view = manyApps(40);
        view.setQuery("App 3");
        view.openApp("p.a30");
        assertEquals("p.a30", view.expanded());
        assertEquals("the search is empty again", 40, view.groups().size());
        int group = -1;
        for (int i = 0; i < view.groups().size(); i++) {
            if (view.groups().get(i).packageName.equals("p.a30")) {
                group = i;
            }
        }
        layOut(view);
        ShadowLooper.idleMainLooper();
        RecyclerView.ViewHolder top = view.list().findViewHolderForAdapterPosition(group);
        assertNotNull(top);
        assertEquals("its row at the top of the list", view.list().getPaddingTop(), top.itemView.getTop());
    }

    @Test
    public void anAppNotYetListedOpensWhenItsWidgetsComeUnlessTheListIsReset() {
        Context context = RuntimeEnvironment.getApplication();
        WidgetsListView view = new WidgetsListView(context);
        view.setHost(new FakeHost());
        view.openApp("p.music");
        assertNull(view.expanded());
        view.setWidgets(new ArrayList<>(Arrays.asList("p.clock/Analog/w", "p.music/Player/w")));
        assertEquals("p.music", view.expanded());

        WidgetsListView reset = new WidgetsListView(context);
        reset.setHost(new FakeHost());
        reset.openApp("p.music");
        reset.reset();
        reset.setWidgets(new ArrayList<>(Arrays.asList("p.clock/Analog/w", "p.music/Player/w")));
        assertNull(reset.expanded());
    }

    @Test
    public void aDropClosesTheOpenRow() {
        WidgetsListView view = list();
        view.collapse();
        assertNull("nothing open, nothing to close", view.expanded());
        view.toggle("p.clock");
        view.collapse();
        assertNull(view.expanded());
        assertEquals(3, view.list().getAdapter().getItemCount());
    }

    @Test
    public void theSearchKeepsTheAppsAndTheEntriesThatMatch() {
        WidgetsListView view = list();
        view.setQuery("radio");
        assertEquals(1, view.groups().size());
        assertEquals("Music", view.groups().get(0).appLabel);
        assertEquals("only the entry that matches", 1, view.groups().get(0).shortcutCount());
        view.setQuery("clock");
        assertEquals("the app's name matches: all of its entries", 3,
                view.groups().get(0).widgetCount() + view.groups().get(0).shortcutCount());
        view.setQuery("");
        assertEquals(3, view.groups().size());
    }

    private static void texts(View view, List<TextView> found) {
        if (view instanceof TextView) {
            found.add((TextView) view);
        }
        if (view instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
                texts(((ViewGroup) view).getChildAt(i), found);
            }
        }
    }

    @Test
    public void anOpenRowShowsEachWidgetsNameSizeAndDescriptionAndEachShortcutsLabel() {
        WidgetsListView view = list();
        view.toggle("p.clock");
        view.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(4000, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, 1080, 4000);
        ShadowLooper.idleMainLooper();
        RecyclerView.ViewHolder content = view.list().findViewHolderForAdapterPosition(1);
        assertNotNull(content);
        List<TextView> found = new ArrayList<>();
        texts(content.itemView, found);
        List<String> lines = new ArrayList<>();
        for (TextView text : found) {
            lines.add(text.getText().toString());
        }
        assertTrue(lines.toString(), lines.contains("4 × 2"));
        assertTrue(lines.toString(), lines.contains("The time, large"));
        assertTrue(lines.toString(), lines.contains("Shortcut"));
        for (TextView text : found) {
            if (text.getText().toString().equals("Shortcut")) {
                assertEquals("in the accent colour", ThemeAccent.color(view.getContext()), text.getCurrentTextColor());
            }
        }
    }

    @Test
    public void theRowsAreCentredUnderTheSearchField() {
        WidgetsListView view = list();
        view.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, 1080, 2000);
        ShadowLooper.idleMainLooper();
        RecyclerView list = view.list();
        assertEquals("the same room on both sides", list.getPaddingLeft(), list.getPaddingRight());
        assertTrue("narrower than the field", list.getPaddingLeft() > 0);
    }

    /** A list of {@code apps} apps with two widgets each, laid out at 1080 x 2340. */
    private static WidgetsListView manyApps(int apps) {
        WidgetsListView view = new WidgetsListView(RuntimeEnvironment.getApplication());
        view.setHost(new FakeHost());
        List<Object> raw = new ArrayList<>();
        for (int i = 0; i < apps; i++) {
            String pkg = String.format(java.util.Locale.ROOT, "p.a%02d", i);
            raw.add(pkg + "/Small/w");
            raw.add(pkg + "/Large/w");
        }
        view.setWidgets(raw);
        layOut(view);
        ShadowLooper.idleMainLooper();
        return view;
    }

    /** The top of the item at a position, after the list has been laid out again. */
    private static int topOf(WidgetsListView view, int position) {
        layOut(view);
        ShadowLooper.idleMainLooper();
        RecyclerView.ViewHolder holder = view.list().findViewHolderForAdapterPosition(position);
        assertNotNull("position " + position + " is on the screen", holder);
        return holder.itemView.getTop();
    }

    /**
     * The owner on the A55, 2026-12-02: opening an app moved its row to the top of the screen. The tapped row keeps its
     * place, also when the app open above it closes and its content leaves the list (ListToggle).
     */
    @Test
    public void anOpenedRowStaysWhereItWasTapped() {
        WidgetsListView view = manyApps(40);
        RecyclerView list = view.list();
        list.scrollBy(0, 700);
        LinearLayoutManagerAccess first = new LinearLayoutManagerAccess(list);
        int group = first.firstFullyVisible() + 3;
        int before = topOf(view, group);
        view.toggle(view.groups().get(group).packageName);
        assertEquals("opened in place", before, topOf(view, group));

        // Its content scrolled off above the screen, a row further down is tapped: the content above leaves the list
        list.scrollBy(0, 4000);
        layOut(view);
        int position = first.firstFullyVisible() + 2;
        int tapped = position - 1;   // under the open content: one position lower than its group
        int beforeSwitch = topOf(view, position);
        view.toggle(view.groups().get(tapped).packageName);
        assertEquals(view.groups().get(tapped).packageName, view.expanded());
        assertEquals("opened in place with the content above it gone", beforeSwitch, topOf(view, tapped));

        // Closed in place as well
        view.toggle(view.groups().get(tapped).packageName);
        assertEquals("closed in place", beforeSwitch, topOf(view, tapped));
    }

    /**
     * The rows are not animated (the owner on the A55, 2026-12-03): with the content of an app above leaving the list,
     * the rows above the tapped one were moved down from above the screen and seen flying in. Every row is at its place
     * in the frame after the tap.
     */
    @Test
    public void noRowFliesWhenAnAppBelowAnOpenOneOpens() {
        WidgetsListView view = manyApps(40);
        RecyclerView list = view.list();
        assertNull("no animator", list.getItemAnimator());
        view.toggle(view.groups().get(2).packageName);
        layOut(view);
        list.scrollBy(0, 1500);
        layOut(view);
        LinearLayoutManagerAccess first = new LinearLayoutManagerAccess(list);
        int tapped = first.firstFullyVisible() + 2 - 1;   // a group under the open content
        view.toggle(view.groups().get(tapped).packageName);
        layOut(view);
        for (int i = 0; i < list.getChildCount(); i++) {
            View row = list.getChildAt(i);
            assertEquals("row " + i + " not moved by an animation", 0f, row.getTranslationY(), 0f);
            assertEquals("row " + i + " not faded", 1f, row.getAlpha(), 0f);
        }
    }

    /**
     * The open content bound again for the same app (the list told of a change elsewhere: here a search for nothing)
     * keeps its cells, so their previews stay and its height does not move under the scroll handle.
     */
    @Test
    public void theOpenContentBoundAgainKeepsItsCells() {
        WidgetsListView view = list();
        view.toggle("p.clock");
        view.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(4000, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, 1080, 4000);
        ShadowLooper.idleMainLooper();
        RecyclerView.ViewHolder content = view.list().findViewHolderForAdapterPosition(1);
        assertNotNull(content);
        View firstCell = ((ViewGroup) content.itemView).getChildAt(0);
        view.setQuery("");
        view.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(4000, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, 1080, 4000);
        ShadowLooper.idleMainLooper();
        RecyclerView.ViewHolder again = view.list().findViewHolderForAdapterPosition(1);
        assertNotNull(again);
        org.junit.Assert.assertSame(firstCell, ((ViewGroup) again.itemView).getChildAt(0));
    }

    private static void layOutTall(WidgetsListView view) {
        view.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(4000, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, 1080, 4000);
        ShadowLooper.idleMainLooper();
    }

    /**
     * A cell made again (the app opened again) starts at the size its preview had, not at the box's: the content does
     * not shrink under the scroll handle when the preview arrives (the owner's report from the A55, 2026-12-02).
     */
    @Test
    public void aCellMadeAgainStartsAtTheSizeItsPreviewHad() {
        FakeHost host = new FakeHost();
        host.shown.put("p.clock/Analog/w", new int[] {300, 120});
        WidgetsListView view = list(host);
        view.toggle("p.clock");
        layOutTall(view);
        RecyclerView.ViewHolder content = view.list().findViewHolderForAdapterPosition(1);
        assertNotNull(content);
        ViewGroup cells = (ViewGroup) content.itemView;
        View analog = null;
        View digital = null;
        for (int i = 0; i < cells.getChildCount(); i++) {
            View child = cells.getChildAt(i);
            if (child instanceof TextView && "p.clock/Analog/w".equals(((TextView) child).getText().toString())) {
                analog = child;
            } else if (child instanceof TextView && "p.clock/Digital/w".equals(((TextView) child).getText().toString())) {
                digital = child;
            }
        }
        assertNotNull(analog);
        assertNotNull(digital);
        assertEquals(300, analog.getLayoutParams().width);
        assertEquals(120, analog.getLayoutParams().height);
        // A preview not shown yet: the box
        assertTrue(digital.getLayoutParams().height > 120);
    }

    /**
     * The scroll handle counts an app opened again with its own content's height from the start, not with that of the
     * app opened before it: the range does not jump once the content is laid out (the owner's report from the A55).
     */
    @Test
    public void anAppOpenedAgainCountsWithItsOwnHeight() {
        WidgetsListView view = list();
        view.toggle("p.clock");
        layOutTall(view);
        int clockRange = view.scroll()[1];
        view.toggle("p.music");
        layOutTall(view);
        int musicRange = view.scroll()[1];
        assertTrue("two widgets are taller than one", clockRange != musicRange);
        view.toggle("p.clock");
        assertEquals("before it is laid out", clockRange, view.scroll()[1]);
        layOutTall(view);
        assertEquals("after", clockRange, view.scroll()[1]);
    }

    /** The first item wholly on the screen. */
    private static final class LinearLayoutManagerAccess {
        private final RecyclerView list;

        LinearLayoutManagerAccess(RecyclerView list) {
            this.list = list;
        }

        int firstFullyVisible() {
            return ((androidx.recyclerview.widget.LinearLayoutManager) list.getLayoutManager())
                    .findFirstCompletelyVisibleItemPosition();
        }
    }

    /** The arrow of an app's row after the list is laid out. */
    private static android.widget.ImageView arrow(WidgetsListView view, int position) {
        view.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(4000, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, 1080, 4000);
        ShadowLooper.idleMainLooper();
        RecyclerView.ViewHolder holder = view.list().findViewHolderForAdapterPosition(position);
        assertNotNull(holder);
        return (android.widget.ImageView) ((LinearLayout) holder.itemView).getChildAt(2);
    }

    @Test
    public void theArrowIsOnePictureTurnedWhileTheRowIsOpen() {
        WidgetsListView view = list();
        assertEquals(0f, arrow(view, 0).getRotation(), 0f);
        view.toggle("p.clock");
        assertEquals(180f, arrow(view, 0).getRotation(), 0f);
        assertNotNull(arrow(view, 0).getDrawable());
    }
}
