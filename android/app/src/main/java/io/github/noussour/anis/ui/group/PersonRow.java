package io.github.noussour.anis.ui.group;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ItemPersonBinding;
import io.github.noussour.anis.domain.Role;
import io.github.noussour.anis.ui.LargeText;
import io.github.noussour.anis.ui.Words;

/** Fills the row shared by the list of groups and the list of people. */
final class PersonRow {
    private PersonRow() {}

    static ItemPersonBinding of(View recycled, ViewGroup parent) {
        if (recycled != null) {
            return (ItemPersonBinding) recycled.getTag();
        }
        ItemPersonBinding views =
                ItemPersonBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        LargeText.stack(views.row);
        views.getRoot().setTag(views);
        return views;
    }

    static void fill(ItemPersonBinding views, String name, String detail, Role role) {
        views.initial.setText(Words.initial(name));
        views.name.setText(name);
        views.detail.setText(detail);
        views.detail.setVisibility(detail == null ? View.GONE : View.VISIBLE);
        views.role.setText(role == Role.LEADER ? R.string.role_leader : R.string.role_member);
    }
}
