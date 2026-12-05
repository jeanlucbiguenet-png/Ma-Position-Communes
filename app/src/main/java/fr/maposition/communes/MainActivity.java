package fr.maposition.communes;

import android.app.Activity;
import android.os.Bundle;
import android.os.Build;
import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.provider.Settings;
import android.graphics.PixelFormat;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;
import java.io.InputStream;
import java.io.FileOutputStream;
import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {

    private TextView affichage;
    private File base;
    private LocationManager gps;
    private LocationListener ecouteurGPS;

    private static final int CHOIX_BASE = 1;
    private static final int AUTORISATION_GPS = 2;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(25, 40, 25, 25);

        affichage = new TextView(this);
        affichage.setTextSize(24);
        affichage.setText("Ma Position Communes");
        page.addView(affichage);

        Button choisir = new Button(this);
        choisir.setText("Choisir communes.db");
        page.addView(choisir);

        Button demarrer = new Button(this);
        demarrer.setText("Démarrer le GPS");
        page.addView(demarrer);
Button afficher = new Button(this);
afficher.setText("Afficher le bandeau");
page.addView(afficher);

Button masquer = new Button(this);
masquer.setText("Masquer le bandeau");
page.addView(masquer);

afficher.setOnClickListener(v -> {
    Intent service = new Intent(this, LocationOverlayService.class);
    service.setAction("AFFICHER");
    startService(service);
});

masquer.setOnClickListener(v -> {
    Intent service = new Intent(this, LocationOverlayService.class);
    service.setAction("MASQUER");
    startService(service);
});
        setContentView(page);

        base = new File(getFilesDir(), "communes.db");

        choisir.setOnClickListener(v -> choisirBase());
        demarrer.setOnClickListener(v -> demarrerGPS());
    }

    private void choisirBase() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, CHOIX_BASE);
    }

    @Override
    protected void onActivityResult(
            int requestCode, int resultCode, Intent data) {

        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == CHOIX_BASE
                && resultCode == RESULT_OK
                && data != null) {

            try {
                Uri uri = data.getData();

                try (InputStream entree =
                        getContentResolver().openInputStream(uri);
                     FileOutputStream sortie =
                        new FileOutputStream(base)) {

                    if (entree == null) {
                        affichage.setText("Impossible de lire le fichier.");
                        return;
                    }

                    byte[] tampon = new byte[1024 * 1024];
                    int nombre;

                    while ((nombre = entree.read(tampon)) != -1) {
                        sortie.write(tampon, 0, nombre);
                    }
                }

                affichage.setText("Base des communes installée.");

               } catch (Exception e) {
                affichage.setText("Erreur de copie : " + e.getMessage());
            }
        }
    }

    private void demarrerGPS() {

        if (checkSelfPermission(
                Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {

            requestPermissions(
                new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION
                },
                AUTORISATION_GPS);

            return;
        }

        lancerEcouteGPS();
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] results) {

        super.onRequestPermissionsResult(
                requestCode, permissions, results);

        if (requestCode == AUTORISATION_GPS
                && results.length > 0
                && results[0] == PackageManager.PERMISSION_GRANTED) {

            lancerEcouteGPS();
        }
    }

    private void lancerEcouteGPS() {

        if (!base.exists()) {
            affichage.setText("Choisissez d'abord communes.db");
            return;
        }

        try {
            gps = (LocationManager)
                    getSystemService(LOCATION_SERVICE);

            ecouteurGPS = new LocationListener() {

                @Override
                public void onLocationChanged(Location location) {

                    String commune = trouverCommune(
                        location.getLongitude(),
                        location.getLatitude());
affichage.setText("GPS reçu : " + location.getLatitude()
        + " / " + location.getLongitude()
        + " — " + commune);
mettreAJourBandeau(commune);
                   
                }

                @Override
                public void onProviderEnabled(String provider) {}

                @Override
                public void onProviderDisabled(String provider) {}

              
            };

            gps.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
               15000,
                5,
                ecouteurGPS);

            affichage.setText(
                "Recherche de votre position GPS...");

        } catch (SecurityException e) {
            affichage.setText("Autorisation GPS manquante.");
        }
    }

    private String trouverCommune(double lon, double lat) {

        SQLiteDatabase db = null;
        Cursor curseur = null;

        try {
            db = SQLiteDatabase.openDatabase(
                base.getAbsolutePath(),
                null,
                SQLiteDatabase.OPEN_READONLY);
// Lecture de toutes les communes, sans table limites
        curseur = db.rawQuery(
        "SELECT nom, geometrie FROM communes",
        null
);

            while (curseur.moveToNext()) {

                String nom = curseur.getString(0);
                String geometrie = curseur.getString(1);

                if (estDansGeometrie(geometrie, lon, lat)) {
                    return nom;
                }
            }

            return "Commune introuvable";

        } catch (Exception e) {
        return "Erreur : " + e.getMessage();   

        } finally {
            if (curseur != null) curseur.close();
            if (db != null) db.close();
        }
    }

    private boolean estDansGeometrie(
            String texte, double lon, double lat) throws Exception {

        JSONObject objet = new JSONObject(texte);
        String type = objet.getString("type");
        JSONArray coord = objet.getJSONArray("coordinates");

        if (type.equals("Polygon")) {
            return dansPolygone(coord, lon, lat);
        }

        if (type.equals("MultiPolygon")) {

            for (int i = 0; i < coord.length(); i++) {

                if (dansPolygone(
                        coord.getJSONArray(i), lon, lat)) {
                    return true;
                }
            }
        }

        return false;
    }

    private boolean dansPolygone(
            JSONArray anneaux,
            double lon,
            double lat) throws Exception {

        if (!dansAnneau(anneaux.getJSONArray(0), lon, lat)) {
            return false;
        }

        for (int i = 1; i < anneaux.length(); i++) {

            if (dansAnneau(
                    anneaux.getJSONArray(i), lon, lat)) {
                return false;
            }
        }

        return true;
    }

    private boolean dansAnneau(
            JSONArray points,
            double lon,
            double lat) throws Exception {

        boolean dedans = false;
        int j = points.length() - 1;

        for (int i = 0; i < points.length(); i++) {

            JSONArray a = points.getJSONArray(i);
            JSONArray b = points.getJSONArray(j);

            double x1 = a.getDouble(0);
            double y1 = a.getDouble(1);
            double x2 = b.getDouble(0);
            double y2 = b.getDouble(1);

            if ((y1 > lat) != (y2 > lat)
                    && lon < (x2 - x1) * (lat - y1)
                    / (y2 - y1) + x1) {

                dedans = !dedans;
            }

            j = i;
        }

        return dedans;
    }


    private void mettreAJourBandeau(String commune) {

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
            && !Settings.canDrawOverlays(this)) {

        affichage.setText(
                "Autorisez l'affichage du bandeau dans les paramètres.");

        Intent intent = new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName()));

        startActivity(intent);
        return;
    }

    Intent service = new Intent(
            this, LocationOverlayService.class);

    service.putExtra("commune", commune);

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        startForegroundService(service);
    } else {
        startService(service);
    }
}
    protected void onDestroy() {
        super.onDestroy();

        if (gps != null && ecouteurGPS != null) {
            gps.removeUpdates(ecouteurGPS);
        }
    }
}
