package app.potager;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import java.io.ByteArrayInputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    // Domaine réservé par Google aux fichiers embarqués : rien n'y est jamais envoyé.
    static final String HOTE = "appassets.androidplatform.net", ACCUEIL = "https://" + HOTE + "/index.html";
    private static final int CHOISIR = 1, ENREGISTRER = 2;
    private WebView web;
    private ValueCallback<Uri[]> attente;
    private String aEcrire;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        web.setBackgroundColor(0xff2a1258);
        web.setOverScrollMode(WebView.OVER_SCROLL_NEVER);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(true);
        s.setTextZoom(100);
        web.addJavascriptInterface(new Pont(), "Telephone");
        web.setWebViewClient(new Client());
        web.setWebChromeClient(new Chrome());
        if (b == null || web.restoreState(b) == null) web.loadUrl(ACCUEIL);
        moteur(s.getUserAgentString());
        final Context app = getApplicationContext();
        new Thread(new Runnable() { @Override public void run() {
            if (Pages.metAJour(app)) runOnUiThread(new Runnable() { @Override public void run() {
                Toast.makeText(app, "Nouvelle version prête. Elle s'ouvrira au prochain lancement.", Toast.LENGTH_LONG).show();
            } });
        } }).start();
    }

    /** Sur Android 7, c'est Chrome qui dessine les pages des applis. S'il est trop ancien, on le dit. */
    private void moteur(String ua) {
        Matcher m = Pattern.compile("Chrome/(\\d+)").matcher(ua == null ? "" : ua);
        if (!m.find() || Integer.parseInt(m.group(1)) >= 90) return;
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Light_Dialog_Alert).setTitle("Une mise à jour est nécessaire")
                .setMessage("Ce téléphone affiche les applis avec un composant trop ancien (version " + m.group(1) + "). Mets à jour Chrome, puis rouvre Le Potager. Si ça ne suffit pas, mets aussi à jour « Android System WebView ».")
                .setPositiveButton("Mettre à jour Chrome", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int w) { dehors(Uri.parse("market://details?id=com.android.chrome")); } })
                .setNegativeButton("Plus tard", null).show();
    }

    private void dehors(Uri u) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (ActivityNotFoundException e) { Toast.makeText(this, "Aucune appli pour ouvrir ce lien.", Toast.LENGTH_LONG).show(); }
    }

    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); web.saveState(b); }
    @Override protected void onResume() { super.onResume(); web.onResume(); }
    @Override protected void onPause() { web.onPause(); super.onPause(); }
    @Override protected void onDestroy() { web.destroy(); super.onDestroy(); }
    @Override public void onBackPressed() { if (web.canGoBack()) web.goBack(); else moveTaskToBack(true); }

    private class Client extends WebViewClient {
        @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
            Uri u = r.getUrl();
            if (!HOTE.equals(u.getHost())) return null;
            String nom = u.getPath() == null || u.getPath().length() < 2 ? "index.html" : u.getPath().substring(1);
            try {
                if (!nom.matches("[a-z0-9-]+\\.[a-z]+")) throw new java.io.FileNotFoundException(nom);
                String type = nom.endsWith(".html") ? "text/html" : nom.endsWith(".png") ? "image/png" : "application/octet-stream";
                WebResourceResponse x = new WebResourceResponse(type, nom.endsWith(".html") ? "utf-8" : null, Pages.ouvre(MainActivity.this, nom));
                return x;
            } catch (Exception e) {
                return new WebResourceResponse("text/plain", "utf-8", 404, "Absent", null, new ByteArrayInputStream(new byte[0]));
            }
        }
        @Override public boolean shouldOverrideUrlLoading(WebView v, String lien) {
            Uri u = Uri.parse(lien);
            if (HOTE.equals(u.getHost())) return false;
            dehors(u);
            return true;
        }
    }

    private class Chrome extends WebChromeClient {
        @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
            if (attente != null) attente.onReceiveValue(null);
            attente = cb;
            ArrayList<String> types = new ArrayList<String>();
            for (String a : p.getAcceptTypes()) for (String x : a.split(",")) { x = x.trim(); if (x.indexOf('/') > 0 && !x.contains("json") && !x.startsWith("text/")) types.add(x); }
            Intent i = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType(types.size() == 1 ? types.get(0) : "*/*");
            if (types.size() > 1) i.putExtra(Intent.EXTRA_MIME_TYPES, types.toArray(new String[0]));
            try { startActivityForResult(Intent.createChooser(i, "Choisir un fichier"), CHOISIR); } catch (ActivityNotFoundException e) { attente.onReceiveValue(null); attente = null; return false; }
            return true;
        }
    }

    @Override protected void onActivityResult(int code, int res, Intent d) {
        Uri u = res == RESULT_OK && d != null ? d.getData() : null;
        if (code == CHOISIR) {
            if (attente != null) attente.onReceiveValue(u == null ? null : new Uri[]{u});
            attente = null;
        } else if (code == ENREGISTRER) {
            String t = aEcrire;
            aEcrire = null;
            if (u == null || t == null) return;
            try {
                OutputStream o = getContentResolver().openOutputStream(u);
                try { o.write(t.getBytes("UTF-8")); } finally { o.close(); }
                Toast.makeText(this, "Sauvegarde enregistrée.", Toast.LENGTH_LONG).show();
            } catch (Exception e) { Toast.makeText(this, "La sauvegarde n'a pas pu être enregistrée.", Toast.LENGTH_LONG).show(); }
        }
    }

    /** Ce que les pages peuvent demander au téléphone. Rien d'autre. */
    private class Pont {
        @JavascriptInterface public void chrono(String json) { Chrono.recoit(getApplicationContext(), json); }
        @JavascriptInterface public void enregistre(final String nom, final String texte) {
            runOnUiThread(new Runnable() { @Override public void run() {
                aEcrire = texte;
                try { startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE, nom), ENREGISTRER); }
                catch (ActivityNotFoundException e) { Toast.makeText(MainActivity.this, "Impossible d'ouvrir l'enregistrement de fichiers.", Toast.LENGTH_LONG).show(); }
            } });
        }
    }
}
