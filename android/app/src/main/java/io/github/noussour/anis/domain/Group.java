package io.github.noussour.anis.domain;

/** A khatma group as one of its people sees it. {@code people} includes the leader. */
public record Group(long id, String name, Role role, int people) {
    public boolean leads() {
        return role == Role.LEADER;
    }
}
