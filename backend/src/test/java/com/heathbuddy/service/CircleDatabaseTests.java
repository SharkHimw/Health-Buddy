package com.heathbuddy.service;

import com.heathbuddy.common.ApiException;
import com.heathbuddy.model.PetGrowth;
import com.heathbuddy.model.WorkoutRequest;
import com.heathbuddy.repository.PetRepository;
import com.heathbuddy.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@EnabledIfEnvironmentVariable(named="HB_CIRCLE_DB_TEST",matches="true")
@Transactional
class CircleDatabaseTests {
    @Autowired CircleService service;
    @Autowired UserRepository users;
    @Autowired PetRepository pets;
    @Autowired WorkoutService workouts;
    @Autowired JdbcTemplate db;

    String account(String name) {
        String user=users.insert(UUID.randomUUID().toString(),"test-only",name).id();
        assertTrue(pets.adopt(user,"GOOSE","团团"));
        return user;
    }

    String create(String owner) {
        return service.create(owner,new CircleService.Settings("晚风散步队","兴趣","晚饭后一起走走","days",7,true));
    }

    @Test void relayIsPrivateDeduplicatedAndReversible() {
        String a=account("甲"),b=account("乙"),c=account("丙");
        String id=create(a);
        assertNull(service.state(b).current());
        var first=service.state(a).current();
        service.join(b,first.invite());
        service.join(b,first.invite());
        var second=service.state(b).current();
        assertNull(second.invite());
        assertEquals(2,second.members().size());
        var now=Instant.now();
        var old=now.minusSeconds(600);
        workouts.save(b,new WorkoutRequest("before","walk",old,old,500d,2d,null));
        var one=new WorkoutRequest("one","walk",now,now,299d,1.5,null);
        workouts.save(b,one);
        workouts.save(b,one);
        assertEquals(0,service.state(b).current().weekly());
        workouts.save(b,new WorkoutRequest("two","run",now,now,70d,.5,null));
        var mine=service.state(b).current();
        assertTrue(mine.today());
        assertEquals(1,mine.mine());
        assertEquals(0,mine.km());
        assertTrue(service.state(a).current().feed().isEmpty());
        assertNull(service.state(a).current().members().getLast().count());
        service.privacy(b,id,new CircleService.Privacy(true,true));
        var shared=service.state(a).current();
        assertEquals(2.0,shared.km());
        assertEquals(1,shared.feed().size());
        service.react(a,id,second.me(),"cheer",true);
        service.react(a,id,second.me(),"cheer",true);
        assertEquals(1,service.state(b).current().notes().size());
        assertTrue(service.state(b).groups().getFirst().unread());
        service.read(b,id);
        assertFalse(service.state(b).groups().getFirst().unread());
        workouts.remove(b,"two");
        assertEquals(0,service.state(a).current().total());
        assertEquals(1.5,service.state(a).current().km());
        assertThrows(ApiException.class,()->service.rotate(b,id));
        assertThrows(ApiException.class,()->service.react(c,id,second.me(),"cheer",true));
        service.remove(a,id,second.me());
        assertThrows(IllegalArgumentException.class,()->service.join(b,first.invite()));
        assertNull(service.state(b).current());
        assertEquals(0,service.state(a).current().km());
    }

    @Test void recruitmentEventsAndOwnership() {
        String a=account("甲"),b=account("乙");
        String id=create(a);
        assertTrue(service.discover(b,"晚风").stream().anyMatch(g->g.id().equals(id)));
        service.apply(b,id,true);
        var request=service.state(a).current().requests().getFirst();
        service.review(a,id,request.id(),true);
        var other=service.state(b).current();
        assertEquals(id,other.id());
        String tomorrow=LocalDate.now(PetGrowth.ZONE).plusDays(1).toString();
        service.host(a,id,new CircleService.Meeting(tomorrow,"09:00","walk",15));
        var event=service.state(b).current().events().getFirst();
        assertEquals("09:15",event.end());
        assertFalse(event.joined());
        service.attend(b,id,event.id(),true);
        assertEquals(2,service.state(b).current().events().getFirst().count());
        db.update("UPDATE circle_events SET starts_at=UTC_TIMESTAMP()-INTERVAL 1 SECOND WHERE id=?",event.id());
        var now=Instant.now();
        workouts.save(b,new WorkoutRequest("walk","walk",now,now,900d,1d,null));
        assertEquals(1,service.state(a).current().events().getFirst().done());
        service.transfer(a,id,other.me());
        assertNotNull(service.state(b).current().invite());
        assertNull(service.state(a).current().invite());
        service.dissolve(b,id);
        assertTrue(service.state(a).groups().isEmpty());
    }
}
