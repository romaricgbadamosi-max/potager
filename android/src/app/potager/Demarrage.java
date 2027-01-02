package app.potager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
/** Après un redémarrage du téléphone, le chrono en cours reprend ses rappels. */
public class Demarrage extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) { Chrono.applique(c); }
}
