package io.github.noussour.anis.ui.group;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ItemPersonBinding;
import io.github.noussour.anis.domain.Role;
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
        views.getRoot().setTag(views);
        return views;
    }

    /** {@code people} is 0 for a person. */
    static void fill(ItemPersonBinding views, String name, Role role, int people) {
        Context context = views.getRoot().getContext();
        views.initial.setText(Words.initial(name));
        views.name.setText(name);
        views.role.setVisibility(role == Role.LEADER ? View.VISIBLE : View.GONE);
        views.people.setVisibility(people == 0 ? View.GONE : View.VISIBLE);
        views.people.setText(new Words(context).number(people));
        views.people.setContentDescription(
                context.getResources().getQuantityString(R.plurals.group_people, people, people));
    }
}
