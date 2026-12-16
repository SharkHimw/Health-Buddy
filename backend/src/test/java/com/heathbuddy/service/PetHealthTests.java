package com.heathbuddy.service;

import com.heathbuddy.model.PetHealth;
import com.heathbuddy.model.PetHealth.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class PetHealthTests {
    private final Facts empty = new Facts(List.of(), List.of());
    private final Care care = new Care();
    private final Baseline base = Baseline.initial();

    @Test void missingIsNeutralAndSkippingCanBeUndone() {
        care.windows = List.of(new Span(420,480));
        Report noEntry = PetHealth.evaluate(base,care,empty,1439);
        assertEquals(0,noEntry.change());
        assertTrue(noEntry.hungry());
        PetHealthService.act(care,new PetHealthService.Action("skip","420",null,null,null),noEntry,1110);
        assertEquals(-5,PetHealth.evaluate(base,care,empty,1439).foodPoints());
        PetHealthService.act(care,new PetHealthService.Action("undo","420",null,null,null),noEntry,1110);
        assertEquals(noEntry,PetHealth.evaluate(base,care,empty,1439));
    }

    @Test void sharedMealOnlyFeedsOnceAndSnacksAreIdempotent() {
        care.windows = PetHealth.merge(List.of(new Span(420,480),new Span(460,500)));
        assertEquals(List.of(new Span(420,500)),care.windows);
        var facts = new Facts(List.of(new Meal(440,true),new Meal(455,true)),List.of());
        var one = PetHealth.evaluate(base,care,new Facts(List.of(new Meal(440,true)),List.of()),460);
        assertEquals(one,PetHealth.evaluate(base,care,facts,460));
        var feed = new PetHealthService.Action("feed","pumpkin","snack-1",null,null);
        PetHealthService.act(care,feed,one,460);
        PetHealthService.act(care,feed,one,460);
        assertEquals(1,care.snacks.size());
        var justFed = PetHealth.evaluate(base,care,facts,460);
        assertTrue(justFed.fullness() >= 90);
        assertFalse(justFed.overfull());
        assertFalse(PetHealth.evaluate(base,care,facts,560).overfull());
        PetHealthService.act(care,new PetHealthService.Action("feed","berries","snack-2",null,null),
                justFed,461);
        assertTrue(PetHealth.evaluate(base,care,facts,560).overfull());
        assertEquals(1,justFed.stock().get("pumpkin"));
    }

    @Test void realWorkoutsAndSleepAffectBothScoreAndMood() {
        care.targets = List.of(new Target("walk",false,10));
        care.sleep = "good";
        var exercise = new Facts(List.of(),List.of(new Exercise("walk",600,1)));
        var report = PetHealth.evaluate(base,care,exercise,850);
        assertEquals(90,report.health());
        assertTrue(report.metWorkout());
        care.sleep = "poor";
        var poor = PetHealth.evaluate(base,care,empty,850);
        assertEquals(81,poor.health());
        assertTrue(poor.mood() < report.mood());
    }

    @Test void sickAndRecoveryHaveSeparateThresholds() {
        care.sleep = "poor";
        var first = new Baseline(62,"healthy",0,60,false);
        var second = first.tomorrow(PetHealth.evaluate(first,care,empty,1439));
        assertEquals("healthy",second.status());
        var sick = second.tomorrow(PetHealth.evaluate(second,care,empty,1439));
        assertEquals("sick",sick.status());
        care.sleep = "good";
        for(int i=0;i<4;i++) sick = sick.tomorrow(PetHealth.evaluate(sick,care,empty,1439));
        assertEquals("recovering",sick.status());
        for(int i=0;i<5;i++) sick = sick.tomorrow(PetHealth.evaluate(sick,care,empty,1439));
        assertEquals("recovering",sick.status());
        assertEquals("healthy",sick.tomorrow(PetHealth.evaluate(sick,care,empty,1439)).status());
    }
}
