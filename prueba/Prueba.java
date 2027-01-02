import com.nubalia.juego.Consulta;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.*;
import org.json.JSONObject;

public class Prueba {
    static Map<String, String> R = new HashMap<>(); static int estado = 200;
    static void igual(String n, Object a, Object b) { if (!String.valueOf(a).equals(String.valueOf(b))) throw new RuntimeException("FALLA " + n + ": " + a + " != " + b); System.out.println("bien: " + n); }
    static String txt(List<String[]> l) { StringBuilder s = new StringBuilder(); for (String[] a : l) s.append(a[1]).append("=").append(a[2]).append("; "); return s.toString(); }
    public static void main(String[] z) throws Exception {
        HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        s.createContext("/", e -> { String p = e.getRequestURI().getPath(), q = String.valueOf(e.getRequestURI().getQuery()); int k = 200; String r;
            if (p.equals("/token")) { k = estado; r = "{\"id_token\":\"ID\",\"refresh_token\":\"R2\",\"user_id\":\"yo\"}"; } else { r = R.getOrDefault(p, "null"); if (!q.equals("auth=ID")) { k = 401; r = "{\"error\":\"x\"}"; } }
            byte[] b = r.getBytes("UTF-8"); e.sendResponseHeaders(k, b.length); e.getResponseBody().write(b); e.close(); });
        s.start(); String u = "http://127.0.0.1:" + s.getAddress().getPort(); long t = 1800000000000L;
        JSONObject am = new JSONObject("{\"a1\":\"Rosa\",\"a2\":\"Beto\"}"), v = new JSONObject();
        R.put("/un/yo.json", "{\"a1\":{\"n\":\"Rosa<b>\",\"t\":5}}"); R.put("/gifts/yo.json", "{\"a2\":{\"n\":\"Beto\",\"k\":\"prop\",\"t\":6}}"); R.put("/on/a1.json", "{\"r\":\"plaza\",\"t\":" + t + "}");
        Consulta c = new Consulta(u + "/token", u);
        igual("primer aviso", txt(c.novedades("yo", "R1", am, v, t)), "Mensaje nuevo=Rosab te escribió; Te llegó algo=Beto te envió monedas; Amigo conectado=Rosa está en Nubalia; "); igual("renueva", c.testigo, "R2");
        igual("no repite", txt(c.novedades("yo", "R2", am, v, t + 1)), "");
        R.put("/un/yo.json", "{\"a1\":{\"n\":\"Rosa\",\"t\":9}}"); R.remove("/on/a1.json"); igual("mensaje posterior", txt(c.novedades("yo", "R2", am, v, t + 2)), "Mensaje nuevo=Rosa te escribió; ");
        R.put("/on/a1.json", "{\"r\":\"\",\"t\":" + (t + 3) + "}"); igual("amigo sin insistir", txt(c.novedades("yo", "R2", am, v, t + 3)), "");
        R.remove("/on/a1.json"); c.novedades("yo", "R2", am, v, t + 4); R.put("/on/a1.json", "{\"r\":\"\",\"t\":" + (t + 4 * 3600000L) + "}"); igual("amigo 4 horas despues", txt(c.novedades("yo", "R2", am, v, t + 4 * 3600000L)), "Amigo conectado=Rosa está en Nubalia; ");
        estado = 500; igual("servidor caido", txt(c.novedades("yo", "R2", am, v, t)) + c.sesionVencida, "false"); estado = 400; c.novedades("yo", "R2", am, v, t); igual("sesion vencida", c.sesionVencida, "true");
        estado = 200; c = new Consulta(u + "/token", u); c.novedades("otro", "R", am, v, t); igual("cuenta distinta", c.sesionVencida, "true"); s.stop(0); System.out.println("PRUEBA COMPLETA");
    }
}
