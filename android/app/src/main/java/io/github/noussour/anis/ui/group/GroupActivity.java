package io.github.noussour.anis.ui.group;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.GroupRepository.Addition;
import io.github.noussour.anis.databinding.ActivityGroupBinding;
import io.github.noussour.anis.databinding.DialogTextBinding;
import io.github.noussour.anis.databinding.ItemPersonBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.AccountForm;
import io.github.noussour.anis.domain.Group;
import io.github.noussour.anis.domain.Member;
import io.github.noussour.anis.domain.Problem;
import io.github.noussour.anis.domain.Role;
import io.github.noussour.anis.ui.Ask;
import io.github.noussour.anis.ui.MemberScreen;
import io.github.noussour.anis.ui.Words;
import java.util.List;

/** One group. Only its leader sees the actions that change it, and the repository checks again. */
public class GroupActivity extends MemberScreen {
    private static final String GROUP_ID = "groupId";

    private ActivityGroupBinding views;
    private long groupId;
    private long userId;
    private State state;

    private record State(Group group, List<Member> people) {}

    static void open(Context from, long groupId) {
        from.startActivity(new Intent(from, GroupActivity.class).putExtra(GROUP_ID, groupId));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        groupId = getIntent().getLongExtra(GROUP_ID, 0);
        views = ActivityGroupBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        views.toolbar.setOnMenuItemClickListener(this::onAction);
        views.people.setOnItemClickListener(this::openMember);
        views.add.setOnClickListener(view -> askForMember());
    }

    @Override
    protected void onAccount(Account account) {
        userId = account.id();
        refresh();
    }

    private void refresh() {
        load(
                () -> {
                    Group group = app.groups().find(userId, groupId);
                    return group == null
                            ? null
                            : new State(group, app.groups().people(userId, groupId));
                },
                this::show);
    }

    private void show(State newState) {
        if (newState == null) {
            finish(); // Deleted, or the person left it.
            return;
        }
        state = newState;
        boolean leads = state.group().leads();
        views.toolbar.setTitle(state.group().name());
        views.toolbar.getMenu().findItem(R.id.rename).setVisible(leads);
        views.toolbar.getMenu().findItem(R.id.delete).setVisible(leads);
        views.toolbar.getMenu().findItem(R.id.leave).setVisible(!leads);
        views.add.setVisibility(leads ? View.VISIBLE : View.GONE);
        views.people.setAdapter(new PeopleAdapter(state.people(), userId, leads));
    }

    private boolean onAction(MenuItem item) {
        String name = state.group().name();
        if (item.getItemId() == R.id.rename) {
            Ask.text(
                    this,
                    R.string.group_rename,
                    0,
                    getString(R.string.group_name),
                    0,
                    name,
                    R.string.save,
                    this::rename);
        } else if (item.getItemId() == R.id.delete) {
            Ask.confirm(
                    this,
                    getString(R.string.group_delete_title, name),
                    R.string.group_delete_body,
                    R.string.delete,
                    () ->
                            change(
                                    () -> app.groups().delete(userId, groupId),
                                    R.string.group_deleted));
        } else if (item.getItemId() == R.id.leave) {
            Ask.confirm(
                    this,
                    getString(R.string.group_leave_title, name),
                    R.string.group_leave_body,
                    R.string.group_leave,
                    () -> change(() -> app.groups().remove(userId, groupId, userId), 0));
        }
        return true;
    }

    private void rename(String name, AlertDialog dialog, DialogTextBinding form) {
        Problem problem = AccountForm.checkName(name);
        if (problem != null) {
            form.textLayout.setError(new Words(this).problem(problem));
            return;
        }
        dialog.dismiss();
        change(() -> app.groups().rename(userId, groupId, name), 0);
    }

    private void askForMember() {
        Ask.text(
                this,
                R.string.group_add,
                R.string.group_add_body,
                getString(R.string.field_email),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                "",
                R.string.group_add_action,
                (email, dialog, form) ->
                        load(
                                () -> app.groups().add(userId, groupId, email),
                                result -> onAddition(result, dialog, form)));
    }

    private void onAddition(Addition result, AlertDialog dialog, DialogTextBinding form) {
        switch (result) {
            case UNKNOWN_EMAIL -> form.textLayout.setError(getString(R.string.group_unknown_email));
            case ALREADY_MEMBER ->
                    form.textLayout.setError(getString(R.string.group_already_member));
            case ADDED -> {
                dialog.dismiss();
                Toast.makeText(this, R.string.group_added, Toast.LENGTH_SHORT).show();
                refresh();
            }
        }
    }

    private void openMember(AdapterView<?> list, View row, int position, long memberId) {
        String name = state.people().get(position).name();
        String[] actions = {getString(R.string.group_hand_over), getString(R.string.group_remove)};
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.group_member_actions, name))
                .setItems(
                        actions,
                        (dialog, action) -> {
                            if (action == 0) {
                                Ask.confirm(
                                        this,
                                        getString(R.string.group_hand_over_title, name),
                                        R.string.group_hand_over_body,
                                        R.string.group_hand_over,
                                        () ->
                                                change(
                                                        () ->
                                                                app.groups()
                                                                        .handOver(
                                                                                userId, groupId,
                                                                                memberId),
                                                        0));
                            } else {
                                Ask.confirm(
                                        this,
                                        getString(R.string.group_remove_title, name),
                                        R.string.group_remove_body,
                                        R.string.group_remove,
                                        () ->
                                                change(
                                                        () ->
                                                                app.groups()
                                                                        .remove(
                                                                                userId, groupId,
                                                                                memberId),
                                                        0));
                            }
                        })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /** Runs a change in the background, then shows the group again. {@code message} may be 0. */
    private void change(Runnable change, int message) {
        load(
                () -> {
                    change.run();
                    return true;
                },
                done -> {
                    if (message != 0) {
                        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                    }
                    refresh();
                });
    }

    private static final class PeopleAdapter extends BaseAdapter {
        private final List<Member> people;
        private final long userId;
        private final boolean leads;

        PeopleAdapter(List<Member> people, long userId, boolean leads) {
            this.people = people;
            this.userId = userId;
            this.leads = leads;
        }

        @Override
        public int getCount() {
            return people.size();
        }

        @Override
        public Member getItem(int position) {
            return people.get(position);
        }

        @Override
        public long getItemId(int position) {
            return getItem(position).id();
        }

        @Override
        public boolean areAllItemsEnabled() {
            return false;
        }

        /** The leader acts on members. A member only reads. */
        @Override
        public boolean isEnabled(int position) {
            return leads && getItem(position).role() == Role.MEMBER;
        }

        @Override
        public View getView(int position, View recycled, ViewGroup parent) {
            ItemPersonBinding views = PersonRow.of(recycled, parent);
            Member member = getItem(position);
            String name =
                    member.id() == userId
                            ? parent.getContext().getString(R.string.group_you, member.name())
                            : member.name();
            PersonRow.fill(views, name, null, member.role());
            return views.getRoot();
        }
    }
}
