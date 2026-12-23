package io.github.noussour.anis.ui.group;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Toast;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ActivityGroupsBinding;
import io.github.noussour.anis.databinding.ItemPersonBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.AccountForm;
import io.github.noussour.anis.domain.Group;
import io.github.noussour.anis.domain.Problem;
import io.github.noussour.anis.ui.Ask;
import io.github.noussour.anis.ui.MemberScreen;
import io.github.noussour.anis.ui.Words;
import java.util.List;

/** The groups of a person, as leader or as member. */
public class GroupsActivity extends MemberScreen {
    private ActivityGroupsBinding views;
    private long userId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityGroupsBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        views.groups.setOnItemClickListener(
                (list, row, position, id) -> GroupActivity.open(this, id));
        views.create.setOnClickListener(view ->
                Ask.text(
                        this,
                        R.string.groups_new,
                        0,
                        getString(R.string.group_name),
                        0,
                        "",
                        R.string.group_create,
                        (name, dialog, form) -> {
                            Problem problem = AccountForm.checkName(name);
                            if (problem != null) {
                                form.textLayout.setError(new Words(this).problem(problem));
                                return;
                            }
                            dialog.dismiss();
                            create(name);
                        }));
    }

    @Override
    protected void onAccount(Account account) {
        userId = account.id();
        load(() -> app.groups().all(userId), this::show);
    }

    private void show(List<Group> groups) {
        views.groups.setVisibility(groups.isEmpty() ? View.GONE : View.VISIBLE);
        views.empty.setVisibility(groups.isEmpty() ? View.VISIBLE : View.GONE);
        views.groups.setAdapter(new GroupAdapter(groups));
    }

    private void create(String name) {
        load(
                () -> app.groups().create(userId, name),
                id -> {
                    Toast.makeText(this, R.string.group_created, Toast.LENGTH_SHORT).show();
                    GroupActivity.open(this, id);
                });
    }

    private static final class GroupAdapter extends BaseAdapter {
        private final List<Group> groups;

        GroupAdapter(List<Group> groups) {
            this.groups = groups;
        }

        @Override
        public int getCount() {
            return groups.size();
        }

        @Override
        public Group getItem(int position) {
            return groups.get(position);
        }

        @Override
        public long getItemId(int position) {
            return getItem(position).id();
        }

        @Override
        public View getView(int position, View recycled, ViewGroup parent) {
            ItemPersonBinding views = PersonRow.of(recycled, parent);
            Group group = getItem(position);
            String people = parent.getContext().getString(R.string.group_people, group.people());
            PersonRow.fill(views, group.name(), people, group.role());
            return views.getRoot();
        }
    }
}
