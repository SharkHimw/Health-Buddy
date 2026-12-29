package com.heathbuddy.service;

import com.heathbuddy.model.PetGrowth;
import com.heathbuddy.model.PetHealth;
import com.heathbuddy.model.WorkoutRequest;
import com.heathbuddy.model.WorkoutRoute;
import com.heathbuddy.model.MealRecord;
import com.heathbuddy.model.TaskPlan;
import com.heathbuddy.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@EnabledIfEnvironmentVariable(named="HB_HEALTH_DB_TEST",matches="true")
@Transactional
class PetHealthDatabaseTests {
    @Autowired UserRepository users;
    @Autowired PetRepository pets;
    @Autowired PetHealthService health;
    @Autowired PetHealthRepository repo;
    @Autowired WorkoutService workouts;
    @Autowired PlanRepository plans;
    @Autowired MealRepository meals;

    @Test void routesBelongToOneAccountAndAreClearedOnRemoval() {
        String user = users.insert(UUID.randomUUID().toString(), "test-only", "测试").id();
        String other = users.insert(UUID.randomUUID().toString(), "test-only", "测试").id();
        assertTrue(pets.adopt(user, "GOOSE", "团团"));
        var now = Instant.now();
        var route = new WorkoutRoute(false, List.of(new WorkoutRoute.Point(30d, 110d, true),
                new WorkoutRoute.Point(30.001, 110d, false), new WorkoutRoute.Point(30.003, 110d, true)));
        for (String type : List.of("walk", "run")) {
            var request = new WorkoutRequest(type, type, now, now, 120d, .11, null, 130d, route);
            assertTrue(workouts.save(user, request).hasRoute());
            assertTrue(workouts.save(user, request).hasRoute());
            assertEquals(1, workouts.list(user, type).size());
            assertTrue(workouts.list(user, type).getFirst().hasRoute());
            assertEquals(route, workouts.route(user, type));
            assertThrows(com.heathbuddy.common.ApiException.class, () -> workouts.route(other, type));
            workouts.remove(user, type);
            assertThrows(com.heathbuddy.common.ApiException.class, () -> workouts.route(user, type));
        }
    }

    @Test void sickActivityRemainsInHistoryAndCannotEarnGrowthAfterRecalculation() {
        String user = users.insert(UUID.randomUUID().toString(), "test-only", "测试").id();
        assertTrue(pets.adopt(user,"GOOSE","团团"));
        String pet = repo.lockGoose(user);
        var date = LocalDate.now(PetGrowth.ZONE);
        var initial = new PetHealth.Baseline(58,"healthy",1,60,false);
        var care = new PetHealth.Care();
        care.sleep = "poor";
        var yesterday = date.minusDays(1);
        repo.save(pet,user,new PetHealthRepository.Day(yesterday,initial,care),
                PetHealth.evaluate(initial,care,repo.facts(user,yesterday),1439));
        var report = health.update(user,new PetHealthService.Action("sleep","good",null,null,null));
        assertEquals("sick", report.status());
        assertEquals("good",health.update(user,null).sleep());
        var history = health.history(user);
        assertEquals(2, history.size());
        assertEquals(yesterday.toString(), history.getFirst().date());
        assertEquals(new PetHealth.StatusDay(date.toString(), "sick"), history.getLast());
        String other = users.insert(UUID.randomUUID().toString(), "test-only", "测试").id();
        assertTrue(pets.adopt(other, "GOOSE", "团团"));
        assertTrue(health.history(other).isEmpty());
        Instant now = date.atStartOfDay().toInstant(PetGrowth.ZONE);
        var earlier = now.minusSeconds(86400);
        var before = workouts.save(user,new WorkoutRequest("earlier","walk",earlier,earlier,300d,null,null));
        assertEquals(15,before.growth().total());
        var during = workouts.save(user,new WorkoutRequest("during","run",now,now,900d,null,null));
        assertTrue(during.growth().paused());
        assertEquals(0,during.growth().activity()+during.growth().bonus());
        assertEquals(15,workouts.growth(user).total());
        assertEquals(2,workouts.list(user,null).size());
        assertEquals(15,health.update(user,null).workoutMinutes());
        workouts.remove(user,"earlier");
        assertEquals(0,workouts.growth(user).total());
    }

    @Test void recoveryAllowsNewGrowthWithoutReplayingSickDays() {
        String user = users.insert(UUID.randomUUID().toString(), "test-only", "测试").id();
        assertTrue(pets.adopt(user, "GOOSE", "团团"));
        String pet = repo.lockGoose(user);
        LocalDate today = LocalDate.now(PetGrowth.ZONE);
        LocalDate yesterday = today.minusDays(1);
        var sick = new PetHealth.Baseline(64, "sick", 0, 60, false);
        var care = new PetHealth.Care();
        care.sleep = "good";
        repo.save(pet, user, new PetHealthRepository.Day(yesterday, sick, care),
                PetHealth.evaluate(sick, care, repo.facts(user, yesterday), 1439));
        assertEquals("recovering", health.update(user, null).status());
        Instant now = today.atStartOfDay().toInstant(PetGrowth.ZONE);
        Instant old = now.minusSeconds(60);
        var prior = workouts.save(user, new WorkoutRequest("offline", "run", old, old, 600d, null, null));
        assertTrue(prior.growth().paused());
        var active = workouts.save(user, new WorkoutRequest("new", "walk", now, now, 60d, null, null));
        assertFalse(active.growth().paused());
        assertEquals(1, workouts.growth(user).total());
    }

    @Test void mealPlanAndSharedFoodFollowRecordDeletionAndSnackRetries() {
        String user = users.insert(UUID.randomUUID().toString(), "test-only", "测试").id();
        assertTrue(pets.adopt(user, "GOOSE", "团团"));
        LocalDate today = LocalDate.now(PetGrowth.ZONE);
        var details = new TaskPlan.Details("meal", 1d, null, List.of(new TaskPlan.Window("00:00","01:00")), 0, null);
        plans.insert(user, new TaskPlan("test","早餐","day",today,null,null,details,1),today,today);
        var start = health.update(user, null);
        assertEquals(1, start.windows().size());
        meals.insert(user, new MealRecord("m", today.atStartOfDay().toInstant(PetGrowth.ZONE),
                List.of(new MealRecord.Food("饭","一份")), null, "手动记录", true));
        var fed = health.update(user, null);
        assertTrue(fed.windows().getFirst().eaten());
        assertTrue(fed.fullness() > start.fullness());
        meals.delete(user,"m");
        assertEquals(start,health.update(user,null));
        var snack = new PetHealthService.Action("feed","berries","test-snack",null,null);
        health.update(user, snack);
        assertEquals(2,health.update(user, snack).stock().get("berries"));
        assertEquals(2,health.update(user, null).stock().get("berries"));
    }

    @Test void otherPetsAreUnaffected() {
        String user = users.insert(UUID.randomUUID().toString(),"test-only","测试").id();
        assertTrue(pets.adopt(user,"CAT","米粒"));
        assertNull(health.update(user,null));
        Instant now = Instant.now();
        assertEquals(15,workouts.save(user,new WorkoutRequest("cat","walk",now,now,300d,null,null)).growth().total());
    }
}
