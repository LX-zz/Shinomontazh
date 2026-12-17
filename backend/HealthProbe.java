import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
public class HealthProbe {
    public static void main(String[] args) {
        try {
            HttpURLConnection c=(HttpURLConnection)URI.create("http://127.0.0.1:8080/actuator/health").toURL().openConnection();
            c.setConnectTimeout(2000);c.setReadTimeout(2000);
            if(c.getResponseCode()!=200 || !new String(c.getInputStream().readAllBytes(),StandardCharsets.UTF_8).contains("\"UP\"")) System.exit(1);
        } catch(Exception e){System.exit(1);}
    }
}
