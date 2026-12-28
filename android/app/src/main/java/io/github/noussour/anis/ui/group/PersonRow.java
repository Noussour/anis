package io.github.noussour.anis.ui.group;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import io.github.noussour.anis.databinding.ItemPersonBinding;
import io.github.noussour.anis.domain.Role;
import io.github.noussour.anis.ui.Words;

/** Fills the row of a person. */
final class PersonRow {
    private PersonRow() {}

    static ItemPersonBinding of(View recycled, ViewGroup parent) {
        if (recycled != null) {
            return (ItemPersonBinding) recycled.getTag();
        }
        ItemPersonBinding views =
                ItemPersonBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        views.getRoot().setTag(views);
        return views;
    }

    static void fill(ItemPersonBinding views, String name, Role role) {
        views.initial.setText(Words.initial(name));
        views.name.setText(name);
        views.role.setVisibility(role == Role.LEADER ? View.VISIBLE : View.GONE);
    }
}
