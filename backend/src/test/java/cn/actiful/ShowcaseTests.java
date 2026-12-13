package cn.actiful;

import javax.sql.DataSource;
import java.time.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:showcase;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE")
@ActiveProfiles({"dev","showcase"}) @AutoConfigureMockMvc
class ShowcaseTests {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired DataSource source;
    int count(String sql) {return db.queryForObject(sql,Integer.class);}
    MockHttpSession login(int id) throws Exception {
        return (MockHttpSession)mvc.perform(post("/api/auth/dev-login").with(csrf()).contentType("application/json")
            .content("{\"userId\":"+id+"}")).andExpect(status().isOk()).andReturn().getRequest().getSession();
    }
    @Test void verifyAndMaintain() throws Exception {
        assertEquals(531,count("select count(*) from users"));
        assertEquals(170,count("select count(*) from activities"));
        assertEquals(30,count("select count(distinct created_by) from activities where publish_status='published'"));
        assertEquals(6,count("select count(*) from activities a where capacity=(select count(*) from activity_registrations r where r.activity_id=a.id and registration_status='CONFIRMED')"));
        assertEquals(0,count("select count(*) from activity_registrations r join activities a on a.id=r.activity_id where r.registered_at<a.registration_start or r.registered_at>=a.registration_end or r.cancelled_at>=a.registration_end"));
        mvc.perform(get("/api/activities?campus=普陀校区")).andExpect(jsonPath("$.data.total").value(75));
        mvc.perform(get("/api/activities/hot")).andExpect(jsonPath("$.data.length()").value(6));
        var student=login(1);
        var teacher=login(2);
        for(int alias:new int[]{-1,-503,-515}) login(alias);
        mvc.perform(post("/api/auth/dev-login").with(csrf()).contentType("application/json")
            .content("{\"userId\":531}")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/me/activities").session(student)).andExpect(jsonPath("$.data.joined.length()").value(9));
        int id=db.queryForObject("""
            select min(activity_id) from activity_registrations join activities on activities.id=activity_id
            where user_id=1 and registration_status='CONFIRMED' and registration_end>?
            """,Integer.class,LocalDateTime.now(ZoneId.of("Asia/Shanghai")));
        String path="/api/activities/"+id+"/registrations";
        mvc.perform(delete(path+"/me").session(student).with(csrf())).andExpect(status().isOk()).andExpect(jsonPath("$.data.joined").value(false));
        mvc.perform(post(path).session(student).with(csrf())).andExpect(status().isOk()).andExpect(jsonPath("$.data.joined").value(true));
        mvc.perform(post(path).session(student).with(csrf())).andExpect(status().isOk()).andExpect(jsonPath("$.data.joined").value(true));
        assertEquals(1,count("select count(*) from activity_registrations where user_id=1 and activity_id="+id));
        mvc.perform(post("/api/me/activities").session(teacher).with(csrf()).contentType("application/json")
            .content("{\"title\":\"演示草稿\",\"publishStatus\":\"draft\"}")).andExpect(status().isOk());
        int draft=count("select id from activities where title='演示草稿'");
        mvc.perform(get("/api/me/activities/"+draft).session(student)).andExpect(status().isNotFound());
        var now=LocalDateTime.now(ZoneId.of("Asia/Shanghai"));
        try(var conn=source.getConnection()) {
            DemoData.populate(conn,now);
            assertEquals(171,count("select count(*) from activities"));
            DemoData.populate(conn,now.plusDays(35));
            assertTrue(count("select count(*) from activities")>=261);
            assertEquals(1,count("select count(*) from activities where title='演示草稿'"));
            assertEquals(1,count("select count(*) from activity_registrations where user_id=1 and activity_id="+id+" and registration_status='CONFIRMED'"));
        }
    }
}
