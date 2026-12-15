package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Preserve V1's checksum; replace its automatically named CHECK using vendor-specific DDL. */
public class V2__Reviewer_role extends BaseJavaMigration {
    @Override public void migrate(Context context) throws Exception {
        var c=context.getConnection();
        boolean mysql=c.getMetaData().getDatabaseProductName().equalsIgnoreCase("MySQL");
        boolean h2=c.getMetaData().getDatabaseProductName().equalsIgnoreCase("H2");
        if(!mysql&&!h2)throw new IllegalStateException("Unsupported database");
        String schema=mysql?"DATABASE()":"CURRENT_SCHEMA";
        String constraint;
        try(var s=c.createStatement();var rows=s.executeQuery(
            "SELECT constraint_name FROM information_schema.table_constraints WHERE table_schema="+schema+
            " AND LOWER(table_name)='app_users' AND constraint_type='CHECK'")){
            if(!rows.next())throw new IllegalStateException("Expected original role check constraint");
            constraint=rows.getString(1);
            if(rows.next()||!constraint.matches("[A-Za-z0-9_]+"))throw new IllegalStateException("Unexpected role check metadata");
        }
        String quoted=mysql?"`"+constraint+"`":"\""+constraint+"\"";
        try(var s=c.createStatement()){
            // MySQL's ALTER is atomic as one statement; H2 requires two statements.
            String add="ADD CONSTRAINT ck_app_users_role CHECK (role IN ('ADMIN','PHARMACIST','REVIEWER'))";
            if(mysql)s.execute("ALTER TABLE app_users DROP CHECK "+quoted+", "+add);
            else {s.execute("ALTER TABLE app_users DROP CONSTRAINT "+quoted);s.execute("ALTER TABLE app_users "+add);}
        }
    }
}
