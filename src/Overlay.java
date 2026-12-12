package app.svs.pettracker;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.Locale;
import static app.svs.pettracker.Main.*;

public class Overlay extends Service {
    final Handler loop = new Handler(Looper.getMainLooper());
    final TextView[] labels = new TextView[6], starts = new TextView[6];
    SharedPreferences prefs;
    WindowManager wm;
    WindowManager.LayoutParams pos;
    LinearLayout panel;
    boolean collapsed, confirming;
    long confirmUntil;
    TextView resetAll;

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("panel","Floating tracker",NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this,0,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE);
        startForeground(1,new Notification.Builder(this,"panel").setSmallIcon(R.drawable.paw)
                .setContentTitle("SvS Pet Tracker").setContentText("Tap to edit names or hide the overlay")
                .setContentIntent(open).setOngoing(true).build());
        prefs = getSharedPreferences("pets", MODE_PRIVATE);
        wm = getSystemService(WindowManager.class);
        if (panel == null) {
            panel = new LinearLayout(this);
            panel.setOrientation(LinearLayout.VERTICAL);
            pos = new WindowManager.LayoutParams(-2,-2,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
            pos.gravity = Gravity.TOP | Gravity.LEFT;
            pos.y = dp(this,50);
            pos.x = dp(this,10);
        }
        show(false);
        return START_STICKY;
    }

    void show(boolean small) {
        loop.removeCallbacksAndMessages(null);
        collapsed = small;
        confirming = false;
        panel.removeAllViews();
        panel.setBackground(shape(this,0xe6112032,small ? 28 : 16));
        int pad = dp(this,6);
        panel.setPadding(pad,pad,pad,pad);
        WindowMetrics metrics = wm.getCurrentWindowMetrics();
        Insets bars = metrics.getWindowInsets().getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
        int width = metrics.getBounds().width()-bars.left-bars.right;
        int height = metrics.getBounds().height()-bars.top-bars.bottom;
        pos.width = Math.min(width,dp(this,small ? 56 : 278));
        int count = 0;
        for (int i=0;i<6;i++) if (!prefs.getString("name"+i,"").isEmpty()) count++;
        pos.height = Math.min(height,dp(this,small ? 56 : 96+count*50));
        maxX = Math.max(0,width-pos.width);
        maxY = Math.max(0,height-pos.height);
        clamp();
        if (small) {
            ImageView paw = new ImageView(this);
            paw.setImageResource(R.drawable.paw);
            paw.setContentDescription("Expand pet timers");
            paw.setOnClickListener(v -> show(false));
            drag(paw);
            panel.addView(paw,-1,-1);
        } else {
            LinearLayout header = new LinearLayout(this);
            TextView title = label(this,"  ⠿  SvS Pets",16,Color.WHITE);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            drag(title);
            header.addView(title,new LinearLayout.LayoutParams(0,-1,1));
            TextView minus = button(this,"−",v -> show(true));
            minus.setContentDescription("Collapse");
            header.addView(minus,dp(this,44),-1);
            TextView close = button(this,"×",v -> stopSelf());
            close.setContentDescription("Close overlay");
            header.addView(close,dp(this,44),-1);
            panel.addView(header,-1,dp(this,42));
            ScrollView scroll = new ScrollView(this);
            LinearLayout rows = new LinearLayout(this);
            rows.setOrientation(LinearLayout.VERTICAL);
            scroll.addView(rows);
            panel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
            for (int i=0;i<6;i++) {
                labels[i] = null;
                String name = prefs.getString("name"+i,"");
                if (!name.isEmpty()) row(rows,i,name);
            }
            resetAll = button(this,"Reset all",v -> {
                if (confirming && SystemClock.elapsedRealtime()<confirmUntil) {
                    SharedPreferences.Editor edit = prefs.edit();
                    for (int i=0;i<6;i++) edit.remove("end"+i);
                    edit.apply();
                    confirming = false;
                } else {
                    confirming = true;
                    confirmUntil = SystemClock.elapsedRealtime()+3000;
                }
                refresh();
            });
            panel.addView(resetAll,-1,dp(this,42));
            refresh();
        }
        try {
            if (panel.getParent()==null) wm.addView(panel,pos);
            else wm.updateViewLayout(panel,pos);
        } catch (WindowManager.BadTokenException | SecurityException denied) {
            stopSelf();
        }
    }

    void row(LinearLayout rows,int i,String name) {
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        TextView text = labels[i] = label(this,"",14,Color.WHITE);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        text.setPadding(dp(this,6),0,0,0);
        text.setTag(name);
        line.addView(text,new LinearLayout.LayoutParams(0,-1,1));
        starts[i] = button(this,"Start",v -> {
            prefs.edit().putLong("end"+i,System.currentTimeMillis()+7200000L).apply();
            refresh();
        });
        line.addView(starts[i],dp(this,58),dp(this,42));
        TextView reset = button(this,"Reset",v -> {
            prefs.edit().remove("end"+i).apply();
            refresh();
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(this,58),dp(this,42));
        p.leftMargin = dp(this,4);
        line.addView(reset,p);
        rows.addView(line,-1,dp(this,50));
    }

    final Runnable tick = this::refresh;
    void refresh() {
        loop.removeCallbacks(tick);
        long now = System.currentTimeMillis();
        boolean active = false;
        for (int i=0;i<6;i++) {
            TextView text = labels[i];
            if (text==null) continue;
            long end = prefs.getLong("end"+i,0);
            boolean running = end>now;
            active |= running;
            long s = Math.max(0,end-now+999)/1000;
            String status = end==0 ? "Ready" : !running ? "Expired" :
                    String.format(Locale.US,"%02d:%02d:%02d",s/3600,s/60%60,s%60);
            String name = (String)text.getTag();
            text.setText(android.text.TextUtils.ellipsize(name,text.getPaint(),
                    Math.max(1,pos.width-dp(this,142)),android.text.TextUtils.TruncateAt.END)+"\n"+status);
            text.setTextColor(end==0 ? 0xff72efa9 : running ? 0xffffda62 : 0xffff797d);
            starts[i].setEnabled(!running);
            starts[i].setAlpha(running ? 0.4f : 1f);
        }
        confirming &= SystemClock.elapsedRealtime()<confirmUntil;
        resetAll.setText(confirming ? "Tap again to reset all" : "Reset all");
        if (active || confirming) loop.postDelayed(tick,500);
    }

    int maxX,maxY;
    void clamp() {
        pos.x = Math.max(0,Math.min(maxX,pos.x));
        pos.y = Math.max(0,Math.min(maxY,pos.y));
    }

    void drag(View handle) {
        handle.setOnTouchListener(new View.OnTouchListener() {
            float x,y;
            int left,top;
            boolean moved;
            public boolean onTouch(View v, MotionEvent e) {
                float dx=e.getRawX()-x, dy=e.getRawY()-y;
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        x=e.getRawX(); y=e.getRawY();
                        left=pos.x; top=pos.y; moved=false;
                        break;
                    case MotionEvent.ACTION_MOVE:
                        moved |= Math.hypot(dx,dy)>dp(Overlay.this,4);
                        if (moved) {
                            pos.x=left+Math.round(dx);
                            pos.y=top+Math.round(dy);
                            clamp();
                            wm.updateViewLayout(panel,pos);
                        }
                        break;
                    case MotionEvent.ACTION_UP:
                        if (!moved) v.performClick();
                        break;
                }
                return true;
            }
        });
    }

    @Override public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        if (panel!=null) show(collapsed);
    }

    @Override public void onDestroy() {
        loop.removeCallbacksAndMessages(null);
        if (panel!=null && panel.getParent()!=null) wm.removeView(panel);
        super.onDestroy();
    }
}
