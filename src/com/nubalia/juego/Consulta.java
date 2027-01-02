package com.nubalia.juego;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.json.JSONObject;

/** Pregunta al servidor del juego si hay algo nuevo. Solo lee los datos de la propia cuenta, con las mismas reglas de la página. */
public class Consulta {
    public String entrada, base;
    public String testigo;
    public boolean sesionVencida;

    public Consulta(String entrada, String base) { this.entrada = entrada; this.base = base; }

    static String pide(String dir, String cuerpo, int[] codigo) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(dir).openConnection();
        try {
            c.setConnectTimeout(12000); c.setReadTimeout(12000); c.setUseCaches(false);
            if (cuerpo != null) {
                c.setRequestMethod("POST"); c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                c.getOutputStream().write(cuerpo.getBytes("UTF-8"));
            }
            codigo[0] = c.getResponseCode();
            InputStream e = codigo[0] < 400 ? c.getInputStream() : c.getErrorStream();
            if (e == null) return "";
            ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[8192]; int n, t = 0;
            while ((n = e.read(b)) > 0 && (t += n) < 400000) o.write(b, 0, n);
            return o.toString("UTF-8");
        } finally { c.disconnect(); }
    }

    JSONObject lee(String ruta, String id) {
        try {
            int[] k = new int[1];
            String r = pide(base + "/" + ruta + ".json?auth=" + URLEncoder.encode(id, "UTF-8"), null, k);
            return k[0] == 200 && r.startsWith("{") ? new JSONObject(r) : null;
        } catch (Exception e) { return null; }
    }

    static String corto(String t) { t = t == null ? "" : t.replaceAll("[^\\p{L}\\p{N}_ ]", ""); return t.length() > 14 ? t.substring(0, 14) : t; }

    /** Devuelve avisos {clave, título, texto}. "visto" guarda lo ya avisado: clave -> momento. */
    public List<String[]> novedades(String uid, String renueva, JSONObject amigos, JSONObject visto, long ahora) throws Exception {
        List<String[]> l = new ArrayList<>();
        int[] k = new int[1];
        String r = pide(entrada, "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(renueva, "UTF-8"), k);
        if (k[0] == 400 || k[0] == 401 || k[0] == 403) { sesionVencida = true; return l; }
        if (k[0] != 200) return l;
        JSONObject s = new JSONObject(r);
        String id = s.getString("id_token");
        if (!uid.equals(s.optString("user_id"))) { sesionVencida = true; return l; }
        testigo = s.optString("refresh_token", renueva);
        String[][] q = {{"un", "Mensaje nuevo", " te escribió"}, {"freq", "Solicitud de amistad", " quiere ser tu amigo"}, {"gifts", "Te llegó algo", " te envió un regalo"}};
        for (String[] x : q) {
            JSONObject v = lee(x[0] + "/" + uid, id);
            if (v == null) continue;
            for (Iterator<String> i = v.keys(); i.hasNext(); ) {
                String de = i.next(); JSONObject p = v.optJSONObject(de);
                if (p == null) continue;
                long t = p.optLong("t"); String c = x[0] + "/" + de;
                if (t <= visto.optLong(c)) continue;
                visto.put(c, t);
                String que = x[2];
                if (x[0].equals("gifts")) { String g = p.optString("k"); que = g.equals("prop") || g.equals("pago") ? " te envió monedas" : g.equals("camb") ? " quiere cambiar figuritas" : que; }
                l.add(new String[]{c, x[1], corto(p.optString("n")) + que});
            }
        }
        int n = 0;
        for (Iterator<String> i = amigos.keys(); i.hasNext() && n < 15; n++) {
            String de = i.next(); JSONObject p = lee("on/" + de, id);
            String c = "on/" + de; boolean esta = p != null && p.optLong("t") > ahora - 12 * 3600000L, antes = visto.optBoolean(c + "/si");
            visto.put(c + "/si", esta);
            if (esta && !antes && visto.optLong(c) < ahora - 3 * 3600000L) { visto.put(c, ahora); l.add(new String[]{c, "Amigo conectado", corto(amigos.optString(de)) + " está en Nubalia"}); }
        }
        return l;
    }
}
