package io.github.noussour.anis.ui.khatma;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ItemKhatmaBinding;
import io.github.noussour.anis.domain.Khatma;
import io.github.noussour.anis.ui.Words;
import java.util.ArrayList;
import java.util.List;

/** The khatmas of a person. Rows are recycled. */
final class KhatmaAdapter extends BaseAdapter {
    private final List<Khatma> khatmas = new ArrayList<>();

    void show(List<Khatma> newKhatmas) {
        khatmas.clear();
        khatmas.addAll(newKhatmas);
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return khatmas.size();
    }

    @Override
    public Khatma getItem(int position) {
        return khatmas.get(position);
    }

    @Override
    public long getItemId(int position) {
        return getItem(position).id();
    }

    @Override
    public View getView(int position, View recycled, ViewGroup parent) {
        ItemKhatmaBinding views;
        if (recycled == null) {
            views =
                    ItemKhatmaBinding.inflate(
                            LayoutInflater.from(parent.getContext()), parent, false);
            views.getRoot().setTag(views);
        } else {
            views = (ItemKhatmaBinding) recycled.getTag();
        }
        Khatma khatma = getItem(position);
        Context context = parent.getContext();
        Words words = new Words(context);
        views.name.setText(khatma.name());
        views.facts.setText(
                context.getString(
                        R.string.two_facts,
                        words.percent(khatma.percent()),
                        words.date(khatma.firstEvening())));
        views.group.setText(khatma.groupName());
        views.group.setVisibility(khatma.isGroup() ? View.VISIBLE : View.GONE);
        showState(views.state, khatma.status());
        views.progress.setProgress(khatma.percent());
        return views.getRoot();
    }

    /** Inside the ring. An active khatma needs no mark. */
    private static void showState(ImageView view, Khatma.Status status) {
        view.setVisibility(status == Khatma.Status.ACTIVE ? View.GONE : View.VISIBLE);
        boolean paused = status == Khatma.Status.PAUSED;
        view.setImageResource(paused ? R.drawable.ic_pause : R.drawable.ic_check);
        view.setContentDescription(
                view.getContext()
                        .getString(paused ? R.string.status_paused : R.string.status_finished));
    }
}
