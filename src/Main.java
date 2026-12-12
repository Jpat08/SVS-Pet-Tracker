package app.svs.pettracker;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

public class Main extends Activity {
    final EditText[] names = new EditText[6];
    TextView launch;
    boolean waiting;

    static int dp(Context c, int size) {
        return Math.round(size * c.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable shape(Context c, int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radius));
        return d;
    }

    static TextView label(Context c, String text, int size, int color) {
        TextView v = new TextView(c);
        v.setText(text);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }

    static TextView button(Context c, String text, View.OnClickListener action) {
        TextView b = label(c, text, 14, 0xff95fff1);
        b.setGravity(Gravity.CENTER);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(shape(c, 0xff21464e, 10));
        b.setOnClickListener(action);
        b.setFocusable(true);
        return b;
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xff0e1827);
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets i = insets.getInsets(WindowInsets.Type.systemBars() |
                    WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return insets;
        });
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(this, 22);
        box.setPadding(pad, pad, pad, pad);
        scroll.addView(box);
        box.addView(label(this, "SvS  /  TWO-HOUR TIMERS", 13, 0xff64e4d6));
        TextView title = label(this, "SvS Pet Tracker", 30, Color.WHITE);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(title);
        box.addView(label(this, "Enter up to six enemy names. Changing a name resets its timer.\n", 15, 0xffb3c6dc));
        SharedPreferences prefs = getSharedPreferences("pets", MODE_PRIVATE);
        for (int i=0; i<6; i++) {
            EditText e = names[i] = new EditText(this);
            e.setId(100+i);
            e.setSingleLine();
            e.setHint("Enemy " + (i+1));
            e.setText(prefs.getString("name"+i, ""));
            e.setBackground(shape(this, 0xff1c2b40, 12));
            e.setPadding(pad, 0, pad, 0);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(this,50));
            p.bottomMargin = dp(this,8);
            box.addView(e,p);
        }
        launch = button(this, "Save & show overlay", v -> save());
        launch.setBackground(shape(this, 0xff64e4d6, 12));
        launch.setTextColor(0xff102432);
        box.addView(launch,-1,dp(this,52));
        box.addView(label(this, "\nDrag the title to move. Tap − to collapse and the paw to reopen. Closing the panel keeps your timers.\n", 15, 0xffb3c6dc));
        box.addView(button(this, "Hide overlay", v -> stopService(new Intent(this,Overlay.class))),-1,dp(this,48));
        setContentView(scroll);
        waiting = state != null && state.getBoolean("waiting");
    }

    void save() {
        SharedPreferences prefs = getSharedPreferences("pets", MODE_PRIVATE);
        SharedPreferences.Editor edit = prefs.edit();
        boolean any = false;
        for (int i=0; i<6; i++) {
            String name = names[i].getText().toString().trim();
            any |= !name.isEmpty();
            if (!name.equals(prefs.getString("name"+i,"")))
                edit.putString("name"+i,name).remove("end"+i);
        }
        edit.apply();
        if (!any) {
            stopService(new Intent(this,Overlay.class));
            names[0].setError("Enter at least one name");
        } else if (Settings.canDrawOverlays(this)) {
            startForegroundService(new Intent(this,Overlay.class));
        } else {
            waiting = true;
            Toast.makeText(this,"Enable SvS Pet Tracker under Appear on top, then return here.",Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:"+getPackageName())));
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("waiting", waiting);
        super.onSaveInstanceState(state);
    }

    @Override protected void onResume() {
        super.onResume();
        if (waiting) {
            waiting = false;
            if (Settings.canDrawOverlays(this)) save();
        }
    }
}
