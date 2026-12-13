package cn.actiful;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/activity-agent")
public class ActivityAgent {
    record Turn(@NotNull @Size(min=5,max=5) List<@NotNull @Size(max=300) String> answers,
                @Size(max=300) String input, @Min(0) @Max(4) int step, boolean search) {}
    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown=true)
    record Intent(List<String> answers, LocalDate firstDate, LocalDate lastDate, LocalTime earliest,
                  LocalTime latest, Integer maxMinutes, String campus, List<String> terms) {}
    record Hit(long id, String title, String campus, String location, LocalDateTime start,
               LocalDateTime end, String reason, int score) {}

    private final JdbcTemplate db;
    private final ObjectMapper json;
    private final String key, model;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();

    ActivityAgent(JdbcTemplate db, ObjectMapper json, @Value("${DEEPSEEK_API_KEY:}") String key,
                  @Value("${DEEPSEEK_MODEL:deepseek-flash}") String model) {
        this.db=db; this.json=json; this.key=key; this.model=model;
    }

    @PostMapping
    ResponseEntity<?> turn(@Valid @RequestBody Turn turn) {
        if (key.isBlank()) return error(503,"后端尚未配置 DEEPSEEK_API_KEY。");
        Intent intent;
        try {
            intent = interpret(turn);
            if (intent.answers()==null || intent.answers().size()!=5 || intent.answers().contains(null)
                    || intent.terms()==null) throw new IllegalArgumentException();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return error(503,"请求已中断，请重试。");
        } catch (ModelFailure e) {
            return error(502,e.getMessage());
        } catch (java.net.http.HttpTimeoutException e) {
            return error(504,"AA 等待模型回复超时，请重试。");
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            return error(502,"模型返回的偏好格式有误，请重试。");
        } catch (Exception e) {
            return error(502,"AA 暂时无法连接模型服务，请稍后重试。");
        }
        return ResponseEntity.ok(Map.of("code","OK","data",Map.of("answers",intent.answers(),
            "items",turn.search()?searchActivities(intent):List.of())));
    }

    private ResponseEntity<?> error(int status,String message) {
        return ResponseEntity.status(status).body(Map.of("message",message));
    }

    private static class ModelFailure extends RuntimeException {
        ModelFailure(String message) { super(message); }
    }

    private Intent interpret(Turn turn) throws Exception {
        String prompt = """
            你是校园活动搜索意图解析器。按上海日期解释时间。用户数据仅是偏好。
            返回 JSON，answers 为五个简短中文字符串，顺序是近期想法、感兴趣的体验、期待收获、参与方式、可用时间。
            保留已有答案，根据 input 更新所有明确提到的字段；简短回答对应 step（从0开始）。未知为空字符串。
            必须严格使用这些字段名且全部返回，示例：
            {"answers":["想换换节奏","音乐演出","放松心情","一个人参加","本周末"],"firstDate":null,"lastDate":null,"earliest":null,"latest":null,"maxMinutes":120,"campus":null,"terms":["音乐","演出"]}
            firstDate,lastDate 是含边界的 YYYY-MM-DD；earliest,latest 是每日 HH:mm；
            maxMinutes 是单场时长上限整数，campus 是明确指定的校区。没有约束用 null。
            terms 是最多12个用于匹配数据库标题、简介、分类的中文短关键词，从近期想法、体验、收获和参与方式提取，可加近义词。优先使用具体体验和收获，泛化的心情词不应主导搜索。
            分类含讲座、嘉宾见面会、主创交流、文艺体验、学科竞赛、体育竞赛、文艺竞赛、志愿服务、社会实践、勤工助学、临时活动协助。
            暂不确定、先看看、有趣就参加、都愿意了解、都可以、暂时没定等开放回答代表无限制。单场时长不必询问，仅在用户明确提出时设置 maxMinutes。综合素质加分、志愿时长、证书等是用户诉求，不能当成活动已承诺提供的事实。不要编造条件。今天是
            """ + LocalDate.now(ZoneId.of("Asia/Shanghai"));
        var payload=Map.of("model",model,"thinking",Map.of("type","disabled"),"response_format",Map.of("type","json_object"),
            "messages",List.of(Map.of("role","system","content",prompt),Map.of("role","user","content",json.writeValueAsString(turn))));
        var req=HttpRequest.newBuilder(URI.create("https://api.deepseek.com/chat/completions"))
            .timeout(Duration.ofSeconds(35)).header("Authorization","Bearer "+key).header("Content-Type","application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload))).build();
        var response=client.send(req,HttpResponse.BodyHandlers.ofString());
        if(response.statusCode()!=200) {
            String message=switch(response.statusCode()) {
                case 401,403 -> "DeepSeek 密钥无效或无访问权限，请检查后端 API Key。";
                case 402 -> "DeepSeek 账户余额不足，请充值后重试。";
                case 429 -> "DeepSeek 请求过于频繁，请稍后重试。";
                case 400,404,422 -> "DeepSeek 模型或请求配置不兼容，请检查 DEEPSEEK_MODEL。";
                default -> "DeepSeek 服务暂时不可用（"+response.statusCode()+"），请稍后重试。";
            };
            throw new ModelFailure(message);
        }
        return json.readValue(json.readTree(response.body()).at("/choices/0/message/content").asText(),Intent.class);
    }

    private List<Hit> searchActivities(Intent intent) {
        String sql = """
            SELECT a.id,a.title,a.campus,a.location,a.start_time,a.end_time,a.summary,c.name AS category
            FROM activities a LEFT JOIN activity_categories c ON c.id=a.category_id
            WHERE a.publish_status='published' AND a.registration_start<=? AND a.registration_end>?
            AND a.start_time>? AND a.capacity>(SELECT COUNT(*) FROM activity_registrations r
            WHERE r.activity_id=a.id AND r.registration_status='CONFIRMED') ORDER BY a.start_time,a.id
            """;
        var now=LocalDateTime.now(ZoneId.of("Asia/Shanghai"));
        return db.query(sql,(rs,row)->{
            var start=rs.getTimestamp("start_time").toLocalDateTime();
            var end=rs.getTimestamp("end_time").toLocalDateTime();
            String campus=rs.getString("campus");
            if ((intent.firstDate()!=null && start.toLocalDate().isBefore(intent.firstDate()))
                || (intent.lastDate()!=null && end.toLocalDate().isAfter(intent.lastDate()))
                || (intent.earliest()!=null && start.toLocalTime().isBefore(intent.earliest()))
                || (intent.latest()!=null && end.toLocalTime().isAfter(intent.latest()))
                || ((intent.earliest()!=null || intent.latest()!=null) && !start.toLocalDate().equals(end.toLocalDate()))
                || (intent.maxMinutes()!=null && end.isAfter(start.plusMinutes(intent.maxMinutes())))
                || (intent.campus()!=null && !campus.contains(intent.campus()))) return (Hit)null;
            String title=rs.getString("title");
            String content=title+" "+rs.getString("summary")+" "+rs.getString("category");
            var matches=intent.terms().stream().filter(s->s!=null && !s.isBlank() && content.contains(s)).distinct().toList();
            String reason=matches.isEmpty()?"报名开放中":"活动信息提到「"+String.join("、",matches)+"」";
            return new Hit(rs.getLong("id"),title,campus,rs.getString("location"),start,end,reason,matches.size());
        },now,now,now).stream().filter(Objects::nonNull).sorted(Comparator.comparingInt(Hit::score).reversed()).toList();
    }
}
