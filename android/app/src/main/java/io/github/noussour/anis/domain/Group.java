package io.github.noussour.anis.domain;

import java.util.List;

/**
 * A khatma group as one of its people sees it. {@code people} includes the leader, and {@code
 * members} holds their names with the leader first.
 */
public record Group(long id, String name, Role role, int people, List<String> members) {
    public boolean leads() {
        return role == Role.LEADER;
    }
}
