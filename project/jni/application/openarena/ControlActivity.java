package com.mukocode.arbede;

import android.app.Activity;
import android.os.Bundle;

/** The launcher edits preferences in the same process as the game, without starting SDL. */
public final class ControlActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ControlPanel panel = new ControlPanel(this, this::finish);
        setContentView(panel);
        DimSystemStatusBar.dim(panel, getWindow());
    }
}
