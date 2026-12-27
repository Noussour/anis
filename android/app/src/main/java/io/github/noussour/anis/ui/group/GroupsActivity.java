package io.github.noussour.anis.ui.group;

import android.content.Context;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ActivityGroupsBinding;
import io.github.noussour.anis.databinding.ItemGroupBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.AccountForm;
import io.github.noussour.anis.domain.Group;
import io.github.noussour.anis.domain.Problem;
import io.github.noussour.anis.ui.Ask;
import io.github.noussour.anis.ui.LargeText;
import io.github.noussour.anis.ui.MemberScreen;
import io.github.noussour.anis.ui.Words;
import java.util.List;

/** The groups of a person, as leader or as member. */
public class GroupsActivity extends MemberScreen {
    private static final int MAX_BADGES = 3;

    private ActivityGroupsBinding views;
    private long userId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityGroupsBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        if (!views.list.isBeside()) {
            View header = getLayoutInflater().inflate(R.layout.header_groups, views.groups, false);
            views.groups.addHeaderView(header, null, false);
        }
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
        views.emptyInSky.setVisibility(groups.isEmpty() ? View.VISIBLE : View.GONE);
        views.list.showPanel(!groups.isEmpty());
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
            ItemGroupBinding views;
            if (recycled != null) {
                views = (ItemGroupBinding) recycled.getTag();
            } else {
                views =
                        ItemGroupBinding.inflate(
                                LayoutInflater.from(parent.getContext()), parent, false);
                LargeText.stack(views.content);
                views.getRoot().setTag(views);
            }
            Group group = getItem(position);
            Context context = parent.getContext();
            String role =
                    context.getString(
                            group.leads()
                                    ? R.string.group_role_leader
                                    : R.string.group_role_member);
            String count =
                    context.getResources()
                            .getQuantityString(
                                    R.plurals.group_members, group.people(), group.people());
            views.name.setText(group.name());
            views.subtitle.setText(context.getString(R.string.two_facts, role, count));
            fillBadges(views.badges, group);
            return views.getRoot();
        }

        /**
         * Up to three overlapping arch badges, or two initials and "+N" for larger groups
         * (AC-020-2).
         */
        private static void fillBadges(LinearLayout container, Group group) {
            container.removeAllViews();
            Context context = container.getContext();
            List<String> members = group.members();
            int total = group.people();
            boolean overflow = total > MAX_BADGES;
            int shown = Math.min(members.size(), overflow ? MAX_BADGES - 1 : MAX_BADGES);
            int width = context.getResources().getDimensionPixelSize(R.dimen.badge_arch_width);
            int height = context.getResources().getDimensionPixelSize(R.dimen.badge_arch_height);
            int overlap = -context.getResources().getDimensionPixelSize(R.dimen.space_2);
            int padTop = context.getResources().getDimensionPixelSize(R.dimen.space_1);

            for (int i = 0; i < shown; i++) {
                container.addView(
                        badge(
                                context,
                                Words.initial(members.get(i)),
                                width,
                                height,
                                padTop,
                                i > 0 ? overlap : 0));
            }
            if (overflow) {
                String more = context.getString(R.string.group_more_members, total - shown);
                container.addView(
                        badge(context, more, width, height, padTop, shown > 0 ? overlap : 0));
            }
        }

        private static TextView badge(
                Context context, String text, int width, int height, int padTop, int marginStart) {
            TextView view = new TextView(context);
            view.setTextAppearance(R.style.TextAppearance_Anis_Label);
            view.setTextColor(context.getColor(R.color.anis_on_primary));
            view.setBackgroundResource(R.drawable.bg_arch_badge_ring);
            view.setGravity(Gravity.CENTER);
            view.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
            view.setPadding(0, padTop, 0, 0);
            view.setText(text);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(width, height);
            params.setMarginStart(marginStart);
            view.setLayoutParams(params);
            return view;
        }
    }
}
