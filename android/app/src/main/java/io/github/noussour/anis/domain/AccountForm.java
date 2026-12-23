package io.github.noussour.anis.domain;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Rules of the sign up, login, profile and password forms. Every method returns all problems. */
public final class AccountForm {
    public static final int PASSWORD_MIN = 8;
    public static final int NAME_MAX = 60;
    private static final Pattern EMAIL = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");

    public enum Field {
        NAME,
        EMAIL,
        CURRENT_PASSWORD,
        PASSWORD,
        CONFIRMATION
    }

    private AccountForm() {}

    public static Map<Field, Problem> signUp(
            String name, String email, char[] password, char[] confirmation) {
        Map<Field, Problem> problems = profile(name, email);
        checkNewPassword(problems, password, confirmation);
        return problems;
    }

    public static Map<Field, Problem> logIn(String email, char[] password) {
        Map<Field, Problem> problems = new EnumMap<>(Field.class);
        checkEmail(problems, email);
        if (password.length == 0) {
            problems.put(Field.PASSWORD, Problem.REQUIRED);
        }
        return problems;
    }

    public static Map<Field, Problem> profile(String name, String email) {
        Map<Field, Problem> problems = new EnumMap<>(Field.class);
        Problem badName = checkName(name);
        if (badName != null) {
            problems.put(Field.NAME, badName);
        }
        checkEmail(problems, email);
        return problems;
    }

    public static Map<Field, Problem> password(
            char[] current, char[] password, char[] confirmation) {
        Map<Field, Problem> problems = new EnumMap<>(Field.class);
        if (current.length == 0) {
            problems.put(Field.CURRENT_PASSWORD, Problem.REQUIRED);
        }
        checkNewPassword(problems, password, confirmation);
        return problems;
    }

    /** Shared by people, groups and khatmas: the database has the same limit. */
    public static Problem checkName(String name) {
        if (name.trim().isEmpty()) {
            return Problem.REQUIRED;
        }
        return name.trim().length() > NAME_MAX ? Problem.TOO_LONG : null;
    }

    private static void checkEmail(Map<Field, Problem> problems, String email) {
        if (email.trim().isEmpty()) {
            problems.put(Field.EMAIL, Problem.REQUIRED);
        } else if (!EMAIL.matcher(email.trim()).matches()) {
            problems.put(Field.EMAIL, Problem.BAD_EMAIL);
        }
    }

    private static void checkNewPassword(
            Map<Field, Problem> problems, char[] password, char[] confirmation) {
        if (password.length == 0) {
            problems.put(Field.PASSWORD, Problem.REQUIRED);
        } else if (password.length < PASSWORD_MIN) {
            problems.put(Field.PASSWORD, Problem.SHORT_PASSWORD);
        } else if (!Arrays.equals(password, confirmation)) {
            problems.put(Field.CONFIRMATION, Problem.DIFFERENT_PASSWORDS);
        }
    }
}
