package com.autoclick.idlecannon;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private TextView status;
    private EditText pkgField;
    private EditText intervalField;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(18);
        root.setPadding(pad, pad + dp(12), pad, pad);
        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(text("Idle Cannon Auto", 24, true));
        root.addView(text("Touche automatiquement les power-ups et bonus qui apparaissent "
                + "dans l'aire de jeu.", 14, false));

        status = text("", 15, true);
        status.setPadding(0, dp(14), 0, dp(6));
        root.addView(status);

        Button open = new Button(this);
        open.setText("1. Activer le service (Accessibilité)");
        open.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            }
        });
        root.addView(open);

        root.addView(text("Dans la liste, ouvre « Idle Cannon Auto » (parfois sous « Applications "
                + "installées ») puis active-le. Sur Android 13+, si l'option est grisée : "
                + "Paramètres > Applications > Idle Cannon Auto > ⋮ > « Autoriser les "
                + "paramètres restreints », puis recommence.", 12, false));

        root.addView(section("2. Éléments à toucher"));
        for (final PickupDetector.Target t : PickupDetector.TARGETS) {
            CheckBox cb = new CheckBox(this);
            cb.setText(t.label);
            cb.setChecked(Prefs.isEnabled(this, t.key));
            cb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton b, boolean checked) {
                    Prefs.setEnabled(MainActivity.this, t.key, checked);
                }
            });
            root.addView(cb);
        }

        root.addView(section("3. Réglages"));
        root.addView(text("Paquet du jeu (laisse vide pour agir dans n'importe quelle appli) :", 12, false));
        pkgField = new EditText(this);
        pkgField.setSingleLine(true);
        pkgField.setText(Prefs.pkg(this));
        root.addView(pkgField);

        root.addView(text("Intervalle entre deux analyses (ms, minimum " + Prefs.MIN_INTERVAL + ") :", 12, false));
        intervalField = new EditText(this);
        intervalField.setInputType(InputType.TYPE_CLASS_NUMBER);
        intervalField.setText(String.valueOf(Prefs.interval(this)));
        root.addView(intervalField);

        Button save = new Button(this);
        save.setText("Enregistrer les réglages");
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Prefs.setPkg(MainActivity.this, pkgField.getText().toString());
                try {
                    Prefs.setInterval(MainActivity.this,
                            Integer.parseInt(intervalField.getText().toString().trim()));
                } catch (NumberFormatException ignored) {
                }
                intervalField.setText(String.valueOf(Prefs.interval(MainActivity.this)));
                Toast.makeText(MainActivity.this, "Enregistré", Toast.LENGTH_SHORT).show();
            }
        });
        root.addView(save);

        root.addView(section("4. Jouer"));
        Button launch = new Button(this);
        launch.setText("Ouvrir Idle Cannon");
        launch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String pkg = Prefs.pkg(MainActivity.this);
                Intent i = pkg.isEmpty() ? null : getPackageManager().getLaunchIntentForPackage(pkg);
                if (i == null) {
                    Toast.makeText(MainActivity.this,
                            "Jeu introuvable : ouvre-le toi-même (vérifie le nom du paquet).",
                            Toast.LENGTH_LONG).show();
                } else {
                    startActivity(i);
                }
            }
        });
        root.addView(launch);
        root.addView(text("Un bouton rond flottant apparaît (rouge = OFF). Appuie dessus dans le "
                + "jeu pour le passer en vert (ON) : l'appli touche alors chaque power-up "
                + "visible. Tu peux le déplacer en le faisant glisser. Il passe en jaune « pause » "
                + "quand le jeu n'est pas à l'écran.", 12, false));

        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (serviceEnabled()) {
            status.setText("Service activé ✔  (bouton flottant visible)");
            status.setTextColor(Color.rgb(27, 120, 60));
        } else {
            status.setText("Service désactivé ✖");
            status.setTextColor(Color.rgb(179, 38, 30));
        }
    }

    private boolean serviceEnabled() {
        String enabled = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null) {
            return false;
        }
        ComponentName cn = new ComponentName(this, ClickerService.class);
        return enabled.contains(cn.flattenToString())
                || enabled.contains(cn.flattenToShortString());
    }

    private TextView section(String s) {
        TextView t = text(s, 17, true);
        t.setPadding(0, dp(18), 0, dp(4));
        return t;
    }

    private TextView text(String s, int sp, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(Color.rgb(30, 30, 30));
        if (bold) {
            t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        }
        t.setPadding(0, dp(4), 0, dp(4));
        return t;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
