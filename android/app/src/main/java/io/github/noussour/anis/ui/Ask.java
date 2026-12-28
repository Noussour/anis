package io.github.noussour.anis.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.WindowManager;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.DialogTextBinding;

/** The small dialogs of the app: explain, confirm an action, and ask for one line of text. */
public final class Ask {
    /** What to do with the text. Close the dialog when it is right, or show an error in it. */
    public interface OnText {
        void accept(String text, AlertDialog dialog, DialogTextBinding form);
    }

    private Ask() {}

    public static void tell(Context context, int title, int body) {
        new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setMessage(body)
                .setPositiveButton(R.string.close, null)
                .show();
    }

    /** {@code then} runs when the person closes the message. */
    public static void tell(Context context, int title, int body, Runnable then) {
        new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setMessage(body)
                .setPositiveButton(R.string.close, null)
                .setOnDismissListener(dialog -> then.run())
                .show();
    }

    public static void confirm(
            Context context, String title, int body, int action, Runnable onConfirmed) {
        new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setMessage(body)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(action, (dialog, button) -> onConfirmed.run())
                .show();
    }

    /** {@code body} may be 0. {@code inputType} may be 0 for a name. */
    public static void text(
            Context context,
            int title,
            int body,
            String hint,
            int inputType,
            String initial,
            int action,
            OnText onText) {
        DialogTextBinding form = DialogTextBinding.inflate(LayoutInflater.from(context));
        form.textLayout.setHint(hint);
        if (inputType != 0) {
            form.text.setInputType(inputType);
        }
        form.text.setText(initial);
        form.text.setSelection(initial.length());
        MaterialAlertDialogBuilder builder =
                new MaterialAlertDialogBuilder(context)
                        .setTitle(title)
                        .setView(form.getRoot())
                        .setNegativeButton(R.string.cancel, null)
                        .setPositiveButton(action, null);
        if (body != 0) {
            builder.setMessage(body);
        }
        AlertDialog dialog = builder.show();
        dialog.getWindow()
                .setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        form.text.requestFocus();
        // Replaces the default click, which closes the dialog even with a wrong text.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(
                        button -> onText.accept(Fields.text(form.text).trim(), dialog, form));
    }
}
