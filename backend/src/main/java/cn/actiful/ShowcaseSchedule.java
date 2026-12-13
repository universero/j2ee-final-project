package cn.actiful;

import java.time.*;
import javax.sql.DataSource;
import org.springframework.boot.*;
import org.springframework.context.annotation.*;
import org.springframework.scheduling.annotation.*;

@Configuration
@Profile("dev & showcase")
@EnableScheduling
class ShowcaseSchedule implements ApplicationRunner {
    private final DataSource source;
    ShowcaseSchedule(DataSource source) { this.source=source; }
    public void run(ApplicationArguments args) throws Exception { maintain(); }

    @Scheduled(cron="0 5 0 * * *",zone="Asia/Shanghai")
    synchronized void maintain() throws Exception {
        try(var db=source.getConnection()) {
            if(!db.getMetaData().getURL().startsWith("jdbc:h2:"))
                throw new IllegalStateException("自动维护仅用于 H2 演示库");
            DemoData.populate(db,LocalDateTime.now(ZoneId.of("Asia/Shanghai")).withNano(0));
        }
    }
}
