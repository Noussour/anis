package io.github.noussour.anis.ui.khatma;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ItemNightBinding;
import io.github.noussour.anis.domain.Schedule;
import io.github.noussour.anis.domain.Schedule.State;
import io.github.noussour.anis.ui.Words;

/** The nights of a khatma. Rows are recycled. */
final class NightAdapter extends BaseAdapter {
    private final KhatmaState state;
    private final boolean example;

    NightAdapter(KhatmaState state) {
        this.state = state;
        this.example = state.khatma().id() == 0;
    }

    @Override
    public int getCount() {
        return state.schedule().nights().size();
    }

    @Override
    public Schedule.Entry getItem(int position) {
        return state.schedule().nights().get(position);
    }

    @Override
    public long getItemId(int position) {
        return getItem(position).night();
    }

    @Override
    public boolean areAllItemsEnabled() {
        return false;
    }

    @Override
    public boolean isEnabled(int position) {
        return !example && getItem(position).state() != State.FREE;
    }

    @Override
    public View getView(int position, View recycled, ViewGroup parent) {
        ItemNightBinding views;
        if (recycled == null) {
            views =
                    ItemNightBinding.inflate(
                            LayoutInflater.from(parent.getContext()), parent, false);
            views.getRoot().setTag(views);
        } else {
            views = (ItemNightBinding) recycled.getTag();
        }
        Schedule.Entry entry = getItem(position);
        Words words = new Words(parent.getContext());
        views.number.setText(words.number(entry.night()));
        views.number.setContentDescription(
                parent.getContext().getString(R.string.night, entry.night()));
        String date = words.day(state.dateOf(entry.night()));
        if (entry.verses() == null) {
            views.stop.setText(
                    entry.state() == State.MISSED ? R.string.night_missed : R.string.night_nothing);
            views.page.setText(date);
        } else if (entry.verses().start() == entry.verses().end()) {
            views.stop.setText(R.string.night_nothing);
            views.page.setText(date);
        } else {
            views.stop.setText(words.placeTo(state.index(), entry.verses().end()));
            String page =
                    parent.getContext()
                            .getString(
                                    R.string.page, state.index().lastPageOf(entry.verses().end()));
            views.page.setText(
                    example ? page : parent.getContext().getString(R.string.two_facts, date, page));
        }
        boolean quiet = entry.verses() == null;
        views.stop.setTextColor(
                parent.getContext().getColor(quiet ? R.color.anis_text_muted : R.color.anis_text));
        showState(views, entry);
        return views.getRoot();
    }

    private void showState(ItemNightBinding views, Schedule.Entry entry) {
        int label = 0;
        if (entry.state() == State.RECITED) {
            label = R.string.night_state_recited;
        } else if (entry.state() == State.NEXT && !example) {
            label =
                    entry.night() == state.today()
                            ? R.string.night_state_tonight
                            : R.string.night_state_next;
        }
        views.state.setVisibility(label == 0 ? View.GONE : View.VISIBLE);
        if (label != 0) {
            views.state.setText(label);
        }
        boolean next = entry.state() == State.NEXT && !example;
        views.card.setStrokeColor(
                views.card
                        .getContext()
                        .getColor(next ? R.color.anis_primary : R.color.anis_outline));
    }
}
