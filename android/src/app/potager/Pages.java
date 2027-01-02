package app.potager;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.URL;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.util.Iterator;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import org.json.JSONObject;

/** Les écrans de l'appli : embarqués, puis remplacés par une version plus récente quand il y en a une. */
final class Pages {
    static final String SITE = "https://romaricgbadamosi-max.github.io/potager/app/";

    static InputStream ouvre(Context c, String nom) throws Exception {
        int v = version(c);
        if (v > embarquee(c)) { File f = new File(dossier(c, v), nom); if (f.isFile()) return new FileInputStream(f); }
        return c.getAssets().open("www/" + nom);
    }

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("pages", Context.MODE_PRIVATE); }
    private static int version(Context c) { return prefs(c).getInt("v", 0); }
    private static File dossier(Context c, int v) { return new File(c.getFilesDir(), "www-" + v); }

    private static int embarquee(Context c) {
        try { return new JSONObject(new String(lit(c.getAssets().open("www/maj.json"), 1 << 16), "UTF-8")).getInt("v"); } catch (Exception e) { return 0; }
    }

    /** Télécharge une version plus récente, vérifie chaque fichier, et ne la retient que si tout est complet. */
    static boolean metAJour(Context c) {
        try {
            JSONObject m = new JSONObject(new String(charge(c, "maj.json?" + System.currentTimeMillis(), 1 << 16), "UTF-8"));
            int v = m.getInt("v"), avant = version(c);
            if (v <= Math.max(avant, embarquee(c)) || m.optInt("appli", 1) > 1) return false;
            File d = dossier(c, v);
            d.mkdirs();
            JSONObject f = m.getJSONObject("fichiers");
            for (Iterator<String> it = f.keys(); it.hasNext(); ) {
                String nom = it.next();
                if (!nom.matches("[a-z0-9-]+\\.[a-z]+")) return false;
                byte[] b = charge(c, nom + "?" + v, 8 << 20);
                if (!empreinte(b).equals(f.getString(nom))) return false;
                FileOutputStream o = new FileOutputStream(new File(d, nom));
                try { o.write(b); o.getFD().sync(); } finally { o.close(); }
            }
            prefs(c).edit().putInt("v", v).commit();
            if (avant > 0) { File[] l = dossier(c, avant).listFiles(); if (l != null) for (File x : l) x.delete(); dossier(c, avant).delete(); }
            return true;
        } catch (Exception e) { return false; }
    }

    private static byte[] charge(Context c, String nom, int max) throws Exception {
        try { return charge(nom, null, max); } catch (javax.net.ssl.SSLException e) { return charge(nom, racines(c), max); }
    }

    private static byte[] charge(String nom, SSLContext s, int max) throws Exception {
        HttpsURLConnection u = (HttpsURLConnection) new URL(SITE + nom).openConnection();
        if (s != null) u.setSSLSocketFactory(s.getSocketFactory());
        u.setConnectTimeout(15000); u.setReadTimeout(20000); u.setUseCaches(false);
        try {
            if (u.getResponseCode() != 200) throw new java.io.IOException("réponse " + u.getResponseCode());
            return lit(u.getInputStream(), max);
        } finally { u.disconnect(); }
    }

    /** Android 7.0 ne connaît pas toutes les autorités récentes : on les fournit. */
    private static SSLContext racines(Context c) throws Exception {
        KeyStore k = KeyStore.getInstance(KeyStore.getDefaultType());
        k.load(null, null);
        InputStream in = new BufferedInputStream(c.getAssets().open("racines.pem"));
        int n = 0;
        try { for (Certificate x : CertificateFactory.getInstance("X.509").generateCertificates(in)) k.setCertificateEntry("r" + n++, x); } finally { in.close(); }
        TrustManagerFactory t = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        t.init(k);
        SSLContext s = SSLContext.getInstance("TLS");
        s.init(null, t.getTrustManagers(), null);
        return s;
    }

    static byte[] lit(InputStream in, int max) throws java.io.IOException {
        try {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            for (int n; (n = in.read(b)) > 0; ) { o.write(b, 0, n); if (o.size() > max) throw new java.io.IOException("trop gros"); }
            return o.toByteArray();
        } finally { in.close(); }
    }

    static String empreinte(byte[] b) throws Exception {
        StringBuilder s = new StringBuilder();
        for (byte x : MessageDigest.getInstance("SHA-256").digest(b)) s.append(String.format("%02x", x));
        return s.toString();
    }

    private Pages() {}
}
