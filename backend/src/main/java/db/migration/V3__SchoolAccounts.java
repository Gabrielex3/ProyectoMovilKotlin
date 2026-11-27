package db.migration;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
public class V3__SchoolAccounts extends BaseJavaMigration {
    public void migrate(Context context) throws Exception {
        var encoder = new BCryptPasswordEncoder();
        try (var insert = context.getConnection().prepareStatement("INSERT INTO users(username,password,role) VALUES (?,?,?) ON DUPLICATE KEY UPDATE username=VALUES(username)")) {
            for (String name : new String[]{"alumno1","alumno2","alumno3","profe1","profe2","utp1"}) {
                insert.setString(1,name);
                insert.setString(2,encoder.encode("1234"));
                insert.setString(3,name.startsWith("alumno") ? "ESTUDIANTE" : name.startsWith("profe") ? "DOCENTE" : "UTP");
                insert.executeUpdate();
            }
        }
    }
}
