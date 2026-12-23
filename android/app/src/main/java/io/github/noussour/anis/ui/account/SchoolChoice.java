package io.github.noussour.anis.ui.account;

import android.widget.RadioGroup;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.School;

/** Links the radio buttons of the two account forms to the model. */
final class SchoolChoice {
    private SchoolChoice() {}

    static void select(RadioGroup group, School school) {
        group.check(
                switch (school) {
                    case MALIKI -> R.id.school_maliki;
                    case HANAFI -> R.id.school_hanafi;
                    case SHAFII -> R.id.school_shafii;
                    case HANBALI -> R.id.school_hanbali;
                });
    }

    static School selected(RadioGroup group) {
        int id = group.getCheckedRadioButtonId();
        if (id == R.id.school_hanafi) {
            return School.HANAFI;
        } else if (id == R.id.school_shafii) {
            return School.SHAFII;
        } else if (id == R.id.school_hanbali) {
            return School.HANBALI;
        }
        return School.MALIKI;
    }
}
