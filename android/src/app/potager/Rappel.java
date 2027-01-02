package app.potager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
public class Rappel extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) { Chrono.sonne(c, i.getLongExtra("palier", 0)); Chrono.applique(c); }
}
