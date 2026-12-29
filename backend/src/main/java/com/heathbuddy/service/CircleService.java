package com.heathbuddy.service;

import com.heathbuddy.common.ApiException;
import com.heathbuddy.model.PetGrowth;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

/** 圈内只使用成员编号。运动统计由未删除的原始记录聚合，无需另存运动详情或处理同步重试。 */
@Service
@Transactional
public class CircleService {
    private final JdbcTemplate db;
    private static final Set<String> TYPES = Set.of("好友", "家庭", "校园", "职场", "兴趣", "公益");
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    public CircleService(JdbcTemplate db) { this.db = db; }

    public record Settings(String name, String kind, String intro, String metric, int goal, boolean listed) {}
    public record Privacy(boolean days, boolean km) {}
    public record Meeting(String day, String start, String workout, int minutes) {}
    public record Group(String id, String name, String kind, boolean unread) {}
    public record Candidate(String id, String name, String kind, String intro, int count, boolean pending) {}
    public record Request(String id, String name) {}
    public record Member(String id, String name, boolean owner, String pet, String species, int level,
                         Integer count, boolean cheered, boolean patted, Map<String,String> outfit) {}
    public record Activity(String id, String day, Double km) {}
    public record Note(String name, String kind, String day, boolean unread) {}
    public record Event(String id, String host, String day, String start, String end, String workout, int minutes,
                        boolean open, boolean joined, int count, int done, boolean completed) {}
    public record Detail(String id, String me, Settings settings, String invite, Privacy privacy,
                         int total, int weekly, int mine, int active, double km, double myKm, boolean today,
                         List<Member> members, List<Activity> feed, List<Note> notes, List<Request> requests,
                         List<Event> events) {}
    public record State(String today, List<Group> groups, Detail current) {}
    private record Access(String member, boolean owner) {}
    private record Day(String id, LocalDate date, boolean visible, boolean distance, double km, boolean counted) {}

    private static String key() { return UUID.randomUUID().toString(); }
    private static String code() {
        var s = new StringBuilder();
        for (int i = 0; i < 10; i++) s.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        return s.toString();
    }

    private static LocalDateTime now() { return LocalDateTime.now(ZoneOffset.UTC); }
    private static LocalDate day(LocalDateTime utc) { return utc.atOffset(ZoneOffset.UTC).withOffsetSameInstant(PetGrowth.ZONE).toLocalDate(); }
    private static double rounded(double km) { return Math.round(km * 100) / 100d; }

    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalArgumentException(message);
    }

    // Serialise roster, invitation and participation changes within the same circle.
    private void lock(String id) {
        if (db.queryForList("SELECT id FROM buddy_circles WHERE id=? FOR UPDATE", id).isEmpty())
            throw new ApiException(HttpStatus.NOT_FOUND, "圈子不存在或已解散，请刷新");
    }

    private Access access(String user, String id, boolean owner) {
        lock(id);
        var a = db.query("""
                SELECT m.id,c.owner_id=m.user_id FROM buddy_circles c JOIN circle_members m ON m.circle_id=c.id
                WHERE c.id=? AND m.user_id=? FOR UPDATE
                """, (r,i) -> new Access(r.getString(1),r.getBoolean(2)),id,user).stream().findFirst();
        if (a.isEmpty() || owner && !a.get().owner())
            throw new ApiException(HttpStatus.FORBIDDEN, "你没有此圈子的操作权限，请刷新");
        return a.get();
    }

    private static Settings valid(Settings s) {
        var name = Objects.toString(s.name(), "").strip();
        var intro = Objects.toString(s.intro(), "").strip();
        check(!name.isBlank() && name.length() <= 24 && intro.length() <= 80, "圈名限 1～24 字，简介最多 80 字");
        check(s.kind()!=null && TYPES.contains(s.kind()), "请选择圈子类型");
        check("days".equals(s.metric()) || "km".equals(s.metric()), "请选择人次或里程");
        check(s.goal() > 0 && s.goal() <= 9999, "每周目标需为 1～9999 的整数");
        check(!s.listed() || "兴趣".equals(s.kind()) || "公益".equals(s.kind()), "只有兴趣圈和公益圈支持公开招募");
        return new Settings(name,s.kind(),intro,s.metric(),s.goal(),s.listed());
    }

    public String create(String user, Settings draft) {
        var s = valid(draft);
        var id = key();
        db.update("""
                INSERT INTO buddy_circles(id,owner_id,name,kind,intro,goal,metric,listed,invite,created_at)
                VALUES(?,?,?,?,?,?,?,?,?,?)
                """, id,user,s.name(),s.kind(),s.intro(),s.goal(),s.metric(),s.listed(),code(),now());
        add(id,user,true);
        return id;
    }

    private void add(String id, String user, boolean select) {
        var time = now();
        db.update("""
                INSERT INTO circle_members(id,circle_id,user_id,joined_at,selected_at,seen_at) VALUES (?,?,?,?,?,?)
                ON DUPLICATE KEY UPDATE selected_at=?
                """,key(),id,user,time,select ? time : LocalDateTime.of(1970,1,1,0,0),time,time);
        db.update("DELETE FROM circle_requests WHERE circle_id=? AND user_id=?",id,user);
    }

    public void update(String user, String id, Settings draft) {
        access(user,id,true);
        var s = valid(draft);
        db.update("UPDATE buddy_circles SET name=?,kind=?,intro=?,metric=?,goal=?,listed=? WHERE id=?",
                s.name(),s.kind(),s.intro(),s.metric(),s.goal(),s.listed(),id);
        if (!s.listed()) db.update("DELETE FROM circle_requests WHERE circle_id=?",id);
    }

    public void rotate(String user, String id) {
        access(user,id,true);
        db.update("UPDATE buddy_circles SET invite=? WHERE id=?",code(),id);
    }

    public String join(String user, String invite) {
        var value = Objects.toString(invite,"").strip().toUpperCase(Locale.ROOT);
        check(value.matches("[A-Z2-9]{10}"), "请输入 10 位邀请码");
        var id = db.query("SELECT id FROM buddy_circles WHERE invite=? FOR UPDATE",
                (r,i) -> r.getString(1),value).stream().findFirst()
                .orElseThrow(() -> new IllegalArgumentException("邀请码无效，请向圈主索取新码"));
        add(id,user,true);
        return id;
    }

    @Transactional(readOnly = true)
    public List<Candidate> discover(String user, String search) {
        check(search.length() <= 24, "搜索最多 24 字");
        return db.query("""
                SELECT c.id,c.name,c.kind,c.intro,(SELECT COUNT(*) FROM circle_members WHERE circle_id=c.id),
                       EXISTS(SELECT 1 FROM circle_requests WHERE circle_id=c.id AND user_id=?)
                FROM buddy_circles c WHERE c.listed=1 AND LOCATE(?,c.name)>0
                AND NOT EXISTS (SELECT 1 FROM circle_members WHERE circle_id=c.id AND user_id=?)
                ORDER BY c.created_at DESC LIMIT 40
                """,(r,i) -> new Candidate(r.getString(1),r.getString(2),r.getString(3),r.getString(4),
                r.getInt(5),r.getBoolean(6)),user,search.strip(),user);
    }

    public void apply(String user, String id, boolean submit) {
        lock(id);
        if (!submit) {
            db.update("DELETE FROM circle_requests WHERE user_id=? AND circle_id=?",user,id);
            return;
        }
        check(db.update("""
                INSERT INTO circle_requests(id,circle_id,user_id,sent_at)
                SELECT ?,c.id,?,? FROM buddy_circles c WHERE c.id=? AND c.listed=1
                AND NOT EXISTS(SELECT 1 FROM circle_members WHERE circle_id=c.id AND user_id=?)
                ON DUPLICATE KEY UPDATE sent_at=sent_at
                """,key(),user,now(),id,user)>0,"招募状态已变，请刷新");
    }

    public void review(String user, String id, String request, boolean approve) {
        access(user,id,true);
        var applicant = db.query("SELECT user_id FROM circle_requests WHERE circle_id=? AND id=? FOR UPDATE",
                (r,i) -> r.getString(1),id,request).stream().findFirst()
                .orElseThrow(() -> new IllegalArgumentException("申请已撤回或已处理"));
        if (approve) add(id,applicant,false);
        else db.update("DELETE FROM circle_requests WHERE id=?",request);
    }

    public void select(String user, String id) {
        var a = access(user,id,false);
        db.update("UPDATE circle_members SET selected_at=? WHERE id=?",now(),a.member());
    }

    public void privacy(String user, String id, Privacy privacy) {
        var a = access(user,id,false);
        db.update("UPDATE circle_members SET share_days=?,share_km=? WHERE id=?",privacy.days(),privacy.km(),a.member());
    }

    public void remove(String user, String id, String member) {
        var a = access(user,id,false);
        boolean self = a.member().equalsIgnoreCase(member);
        check(self || a.owner(), "仅圈主可以移除伙伴");
        check(!self || !a.owner(),"圈主需先转让圈子或解散");
        check(db.update("DELETE FROM circle_members WHERE circle_id=? AND id=?",id,member)>0,"伙伴已经离开");
        if (!self) rotate(user,id);
    }

    public void transfer(String user, String id, String member) {
        access(user,id,true);
        check(db.update("""
                UPDATE buddy_circles c JOIN circle_members m ON m.circle_id=c.id
                SET c.owner_id=m.user_id,c.invite=? WHERE c.id=? AND m.id=?
                """,code(),id,member)>0,"伙伴已经离开");
    }

    public void dissolve(String user, String id) {
        access(user,id,true);
        db.update("DELETE FROM buddy_circles WHERE id=?",id);
    }

    public void react(String user,String id,String member,String kind,boolean on) {
        var me = access(user,id,false).member();
        check("cheer".equals(kind) || "pat".equals(kind),"不支持此互动");
        check(!me.equalsIgnoreCase(member) && !db.queryForList(
                "SELECT id FROM circle_members WHERE circle_id=? AND id=?",id,member).isEmpty(),"请选择圈内其他伙伴");
        var time = now();
        if (on) db.update("""
                INSERT INTO circle_reactions(sender,recipient,kind,day_key,sent_at) VALUES(?,?,?,?,?)
                ON DUPLICATE KEY UPDATE sent_at=sent_at
                """,me,member,kind,day(time),time);
        else db.update("DELETE FROM circle_reactions WHERE sender=? AND recipient=? AND kind=? AND day_key=?",
                me,member,kind,day(time));
    }

    public void read(String user, String id) {
        var a = access(user,id,false);
        db.update("UPDATE circle_members SET seen_at=? WHERE id=?",now(),a.member());
    }

    public void host(String user, String id, Meeting meeting) {
        var me = access(user,id,false).member();
        check(meeting.minutes()>=5 && meeting.minutes()<=180, "运动时长为 5～180 分钟");
        check("walk".equals(meeting.workout()) || "run".equals(meeting.workout()), "请选择步行或跑步");
        var time = now();
        LocalDateTime start;
        try {
            check(Objects.toString(meeting.start(),"").matches("[0-2][0-9]:[0-5][0-9]"),"请填写活动时间");
            start = LocalDateTime.parse(meeting.day()+"T"+meeting.start());
        } catch (DateTimeException e) { throw new IllegalArgumentException("请填写活动日期与时间"); }
        var utc = LocalDateTime.ofInstant(start.toInstant(PetGrowth.ZONE),ZoneOffset.UTC);
        check(utc.isAfter(time) && !start.toLocalDate().isAfter(day(time).plusDays(6)), "请选择未来 7 天内未开始的时段");
        check(start.plusMinutes(meeting.minutes()).toLocalDate().equals(start.toLocalDate()),"请在当天 24 点前结束");
        check(db.queryForList("SELECT id FROM circle_events WHERE host=? AND starts_at=?",me,utc).isEmpty(),"你已发起这个时段的活动");
        var event = key();
        db.update("INSERT INTO circle_events(id,host,starts_at,workout,minutes) VALUES(?,?,?,?,?)",
                event,me,utc,meeting.workout(),meeting.minutes());
        db.update("INSERT INTO circle_signups VALUES(?,?,?)",event,me,time);
    }

    public void attend(String user,String id,String event,boolean join) {
        var me = access(user,id,false).member();
        var time = now();
        var host = db.query("""
                SELECT e.host FROM circle_events e JOIN circle_members m ON m.id=e.host
                WHERE e.id=? AND m.circle_id=? AND e.starts_at>?
                """,(r,i)->r.getString(1),event,id,time).stream().findFirst()
                .orElseThrow(()->new IllegalArgumentException("活动已开始或已取消，请刷新"));
        if (join) db.update("INSERT INTO circle_signups VALUES(?,?,?) ON DUPLICATE KEY UPDATE signed_at=signed_at",event,me,time);
        else if (host.equals(me)) db.update("DELETE FROM circle_events WHERE id=?",event);
        else db.update("DELETE FROM circle_signups WHERE event_id=? AND member_id=?",event,me);
    }

    // An appointment sets a start, not a shared location. Count that sport from start until local midnight.
    private List<Event> events(String id,String me,LocalDateTime time) {
        return db.query("""
                SELECT e.id,e.host,e.starts_at,e.workout,e.minutes,COUNT(*) participants,
                       MAX(s.member_id=?) joined,SUM(s.finished) done,MAX(s.member_id=? AND s.finished) completed
                FROM circle_events e JOIN (
                    SELECT ev.id, a.member_id, COALESCE(SUM(w.duration_seconds),0)>=ev.minutes*60 finished
                    FROM circle_members m JOIN circle_signups a ON a.member_id=m.id
                    JOIN circle_events ev ON ev.id=a.event_id
                    LEFT JOIN exercise_records w ON w.user_id=m.user_id AND w.deleted_at IS NULL
                      AND w.exercise_type=UPPER(ev.workout) AND w.started_at>=ev.starts_at
                      AND w.started_at<DATE(ev.starts_at + INTERVAL 8 HOUR) + INTERVAL 16 HOUR AND w.started_at<=?
                    WHERE m.circle_id=? AND ev.starts_at>=?
                    GROUP BY ev.id,a.member_id
                ) s ON s.id=e.id GROUP BY e.id ORDER BY e.starts_at
                """,(r,i)->{
            var utc = r.getObject("starts_at",LocalDateTime.class);
            var at = LocalDateTime.ofInstant(utc.toInstant(ZoneOffset.UTC),PetGrowth.ZONE);
            var minutes = r.getInt("minutes");
            return new Event(r.getString("id"),r.getString("host"),at.toLocalDate().toString(),
                    at.toLocalTime().toString(),at.plusMinutes(minutes).toLocalTime().toString(),
                    r.getString("workout"),minutes,utc.isAfter(time),r.getBoolean("joined"),
                    r.getInt("participants"),r.getInt("done"),r.getBoolean("completed"));
        },me,me,time,id,LocalDateTime.ofInstant(day(time).minusDays(6).atStartOfDay().toInstant(PetGrowth.ZONE),ZoneOffset.UTC));
    }

    @Transactional(readOnly = true)
    public State state(String user) {
        var time = now();
        var groups = db.query("""
                SELECT c.id,c.name,c.kind,
                    EXISTS(SELECT 1 FROM circle_reactions WHERE recipient=m.id AND sent_at>m.seen_at)
                    OR (c.owner_id=m.user_id AND EXISTS(SELECT 1 FROM circle_requests WHERE circle_id=c.id))
                FROM buddy_circles c JOIN circle_members m ON m.circle_id=c.id
                WHERE m.user_id=? ORDER BY m.selected_at DESC,m.id
                """,(r,i)->new Group(r.getString(1),r.getString(2),r.getString(3),r.getBoolean(4)),user);
        return new State(day(time).toString(),groups,groups.isEmpty()? null : detail(user,groups.getFirst().id(),time));
    }

    private Detail detail(String user, String id, LocalDateTime time) {
        var today = day(time);
        var monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        var info = db.queryForMap("""
                SELECT c.*,m.id me,m.share_days,m.share_km FROM buddy_circles c
                JOIN circle_members m ON m.circle_id=c.id WHERE c.id=? AND m.user_id=?
                """,id,user);
        String me = info.get("me").toString();
        boolean owner = user.equals(info.get("owner_id").toString());
        var settings = new Settings((String)info.get("name"),(String)info.get("kind"),(String)info.get("intro"),
                (String)info.get("metric"),((Number)info.get("goal")).intValue(),flag(info.get("listed")));
        var privacy = new Privacy(flag(info.get("share_days")),flag(info.get("share_km")));
        var days = db.query("""
                SELECT m.id, DATE(w.started_at + INTERVAL 8 HOUR) activity_day, m.share_days,m.share_km,
                       SUM(w.distance_km) km, SUM(w.duration_seconds)>=300 counted
                FROM circle_members m JOIN exercise_records w ON w.user_id=m.user_id
                WHERE m.circle_id=? AND w.deleted_at IS NULL AND w.started_at>=m.joined_at AND w.started_at<=?
                GROUP BY m.id,activity_day ORDER BY activity_day DESC, MAX(w.started_at) DESC
                """,(r,i) -> new Day(r.getString(1),r.getObject(2,LocalDate.class),r.getBoolean(3),
                r.getBoolean(4),r.getDouble(5),r.getBoolean(6)),id,time);
        var counts = new HashMap<String,Integer>();
        var feed = new ArrayList<Activity>();
        int total=0,weekly=0;
        double km=0,mine=0;
        boolean done=false;
        for (var d : days) {
            if (d.counted()) total++;
            if (d.date().isBefore(monday)) continue;
            if (d.distance()) {
                km += d.km();
                if (d.id().equals(me)) mine += d.km();
            }
            if (!d.counted()) continue;
            weekly++;
            counts.merge(d.id(),1,Integer::sum);
            if (d.id().equals(me) && d.date().equals(today)) done=true;
            if (d.visible() && feed.size()<100) feed.add(new Activity(d.id(),d.date().toString(),d.distance() && d.km()>0 ? rounded(d.km()) : null));
        }
        var outfits = new HashMap<String,Map<String,String>>();
        db.query("""
                SELECT m.id,e.slot_key,e.item FROM circle_members m
                JOIN user_pets p ON p.active_owner_id=m.user_id JOIN pet_equipment e ON e.pet_id=p.id
                WHERE m.circle_id=?
                """,rs -> {
            outfits.computeIfAbsent(rs.getString(1),k -> new HashMap<>()).put(rs.getString(2),rs.getString(3));
        },id);
        var members = db.query("""
                SELECT m.id,u.nickname,c.owner_id=m.user_id,p.nickname,s.code,p.level,m.share_days,
                    EXISTS(SELECT 1 FROM circle_reactions WHERE sender=? AND recipient=m.id AND kind='cheer' AND day_key=?),
                    EXISTS(SELECT 1 FROM circle_reactions WHERE sender=? AND recipient=m.id AND kind='pat' AND day_key=?)
                FROM circle_members m JOIN buddy_circles c ON c.id=m.circle_id JOIN users u ON u.id=m.user_id
                LEFT JOIN user_pets p ON p.user_id=m.user_id AND p.state IN ('ACTIVE','AWAY')
                LEFT JOIN pet_species s ON s.id=p.species_id
                WHERE m.circle_id=? ORDER BY c.owner_id=m.user_id DESC,m.joined_at
                """,(r,i) -> new Member(r.getString(1),r.getString(2),r.getBoolean(3),r.getString(4),
                r.getString(5),r.getInt(6),r.getBoolean(7)||me.equals(r.getString(1))?counts.getOrDefault(r.getString(1),0):null,
                r.getBoolean(8),r.getBoolean(9),outfits.getOrDefault(r.getString(1),Map.of())),me,today,me,today,id);
        var notes = db.query("""
                SELECT u.nickname,x.kind,x.day_key,x.sent_at>b.seen_at FROM circle_reactions x
                JOIN circle_members a ON a.id=x.sender JOIN users u ON u.id=a.user_id
                JOIN circle_members b ON b.id=x.recipient WHERE b.id=? ORDER BY x.sent_at DESC LIMIT 50
                """,(r,i) -> new Note(r.getString(1),r.getString(2),r.getString(3),r.getBoolean(4)),me);
        List<Request> requests = owner ? db.query("""
                SELECT a.id,u.nickname FROM circle_requests a JOIN users u ON u.id=a.user_id
                WHERE a.circle_id=? ORDER BY a.sent_at
                """,(r,i)->new Request(r.getString(1),r.getString(2)),id) : List.of();
        return new Detail(id,me,settings,owner?(String)info.get("invite"):null,privacy,total,weekly,counts.getOrDefault(me,0),
                counts.size(),rounded(km),rounded(mine),done,members,feed,notes,requests,events(id,me,time));
    }

    private static boolean flag(Object value) {
        return Boolean.TRUE.equals(value) || value instanceof Number n && n.intValue()!=0;
    }
}
