package app.potager;
/** Quand sonner ? Calcul pur, sans Android, pour pouvoir le tester. */
final class Horaire {
    static final long MIN = 60000L;
    /** Prochain rendez-vous, en temps de chrono, strictement après "ecoule". */
    static long prochain(long ecoule, long objectif, long rappel) {
        long best = Long.MAX_VALUE;
        long[] c = objectif > 0 ? new long[]{objectif, objectif + 15 * MIN, objectif + 60 * MIN, objectif + 180 * MIN}
                                : new long[]{90 * MIN, 180 * MIN, 360 * MIN};
        for (long x : c) if (x > ecoule && x < best) best = x;
        if (rappel > 0) { long r = (ecoule / rappel + 1) * rappel; if (r < best && r <= 12 * 60 * MIN) best = r; }
        return best == Long.MAX_VALUE ? -1 : best;
    }
    static String texte(long m, long objectif) {
        long min = m / MIN;
        String d = min < 60 ? min + " min" : (min / 60) + " h" + (min % 60 == 0 ? "" : " " + (min % 60 < 10 ? "0" : "") + min % 60);
        if (objectif > 0 && m == objectif) return "Objectif atteint : " + d + ". Tu peux t'arrêter ou continuer.";
        if (objectif > 0 && m > objectif || objectif <= 0 && m >= 90 * MIN) return "Déjà " + d + ". Toujours dessus ? Sinon, arrête le chrono.";
        return d + " de faites. Continue si tu en as envie.";
    }
    private Horaire() {}
}
