package io.github.noussour.anis.domain;

/** What one person really recited on one night. {@code minutes} is null when not given. */
public record NightLog(int night, int start, int end, Integer minutes) {}
