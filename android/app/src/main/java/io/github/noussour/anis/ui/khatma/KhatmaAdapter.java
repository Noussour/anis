package io.github.noussour.anis.ui.khatma;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.RelativeLayout;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ItemKhatmaBinding;
import io.github.noussour.anis.domain.Khatma;
import io.github.noussour.anis.ui.LargeText;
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
            if (LargeText.isOn(parent.getContext())) {
                RelativeLayout.LayoutParams name =
                        (RelativeLayout.LayoutParams) views.name.getLayoutParams();
                name.removeRule(RelativeLayout.START_OF);
                name.addRule(RelativeLayout.BELOW, R.id.status);
            }
            views.getRoot().setTag(views);
        } else {
            views = (ItemKhatmaBinding) recycled.getTag();
        }
        Khatma khatma = getItem(position);
        Context context = parent.getContext();
        Words words = new Words(context);
        views.name.setText(khatma.name());
        views.status.setText(status(khatma.status()));
        views.facts.setText(
                context.getString(
                        R.string.khatma_facts,
                        khatma.isGroup()
                                ? khatma.groupName()
                                : context.getString(R.string.type_alone),
                        words.date(khatma.firstEvening())));
        views.percent.setText(words.percent(khatma.percent()));
        views.progress.setProgress(khatma.percent());
        return views.getRoot();
    }

    static int status(Khatma.Status status) {
        return switch (status) {
            case ACTIVE -> R.string.status_active;
            case PAUSED -> R.string.status_paused;
            case FINISHED -> R.string.status_finished;
        };
    }
}
