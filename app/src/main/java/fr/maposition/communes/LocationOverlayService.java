package fr.maposition.communes;

import android.app.Service;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.IBinder;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.TextView;
import android.view.MotionEvent;
public class LocationOverlayService extends Service {

    private WindowManager fenetre;
    private TextView bandeau;
    private boolean bandeauVisible = false;
private WindowManager.LayoutParams parametres;
private int positionInitialeX, positionInitialeY;
private float toucherInitialX, toucherInitialY;
    @Override
    public void onCreate() {
        super.onCreate();

        String canal = "ma_position_communes";
        NotificationManager gestion =
                getSystemService(NotificationManager.class);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel c = new NotificationChannel(
                    canal,
                    "Ma Position Communes",
                    NotificationManager.IMPORTANCE_LOW);
            gestion.createNotificationChannel(c);
        }

        Notification notification =
                new Notification.Builder(this, canal)
                .setContentTitle("Ma Position Communes")
                .setContentText("Affichage de la commune")
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .build();

        startForeground(1, notification);

        fenetre = (WindowManager)
                getSystemService(WINDOW_SERVICE);

        bandeau = new TextView(this);
        bandeau.setTextColor(Color.WHITE);
        bandeau.setTextSize(18);
        bandeau.setPadding(20, 12, 20, 12);
        bandeau.setGravity(Gravity.CENTER);

        GradientDrawable fond = new GradientDrawable();
        fond.setColor(Color.rgb(30, 80, 140));
        fond.setCornerRadius(15);
        bandeau.setBackground(fond);

      parametres =
                new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);

        parametres.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        parametres.y = 40;

        fenetre.addView(bandeau, parametres);
        bandeau.setOnTouchListener((vue, evenement) -> {

    switch (evenement.getAction()) {

        case MotionEvent.ACTION_DOWN:
            positionInitialeX = parametres.x;
            positionInitialeY = parametres.y;
            toucherInitialX = evenement.getRawX();
            toucherInitialY = evenement.getRawY();
            return true;

        case MotionEvent.ACTION_MOVE:
            parametres.x = positionInitialeX
                    + (int)(evenement.getRawX() - toucherInitialX);
            parametres.y = positionInitialeY
                    + (int)(evenement.getRawY() - toucherInitialY);

            fenetre.updateViewLayout(bandeau, parametres);
            return true;
    }

    return true;
});
        bandeau.setText("Recherche de la commune...");
    }

    @Override
  public int onStartCommand(Intent intent, int flags, int id) {

    if (intent != null) {
        String action = intent.getAction();
        String commune = intent.getStringExtra("commune");

        if ("MASQUER".equals(action)) {
            if (bandeauVisible && fenetre != null && bandeau != null) {
                fenetre.removeView(bandeau);
                bandeauVisible = false;
            }
            return START_STICKY;
        }

        if ("AFFICHER".equals(action)) {
            if (!bandeauVisible && fenetre != null && bandeau != null) {
                fenetre.addView(bandeau, parametres);
                bandeauVisible = true;
            }
            return START_STICKY;
        }

        if (commune != null && bandeau != null) {
            bandeau.setText(commune);
        }
    }

    return START_STICKY;
}

@Override
public void onDestroy() {
    super.onDestroy();

    if (bandeauVisible && fenetre != null && bandeau != null) {
        fenetre.removeView(bandeau);
        bandeauVisible = false;
    }
}

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
