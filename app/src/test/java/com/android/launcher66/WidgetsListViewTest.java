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
        Context context = RuntimeEnvironment.getApplication();
        WidgetsListView view = new WidgetsListView(context);
        view.setHost(new FakeHost());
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
