package com.heathbuddy.service;

import com.heathbuddy.repository.*;
import com.heathbuddy.service.InventoryService.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@EnabledIfEnvironmentVariable(named="HB_INVENTORY_DB_TEST",matches="true")
@Transactional
class InventoryDatabaseTests {
    @Autowired InventoryService inventory;
    @Autowired PetHealthService health;
    @Autowired UserRepository users;
    @Autowired PetRepository pets;
    @Autowired ShopRepository shop;

    String create(String species) {
        var id=users.insert(UUID.randomUUID().toString(),"test-only","背包测试").id();
        assertTrue(pets.adopt(id,species,"团团"));
        return id;
    }

    Item item(Bag bag,String code) {
        return bag.items().stream().filter(i->i.code().equals(code)).findFirst().orElseThrow();
    }
    Bag act(String user,String action,String code) {
        return inventory.execute(user,new Command(UUID.randomUUID().toString(),action,code,null));
    }

    @Test void walletAndWear() {
        var u=create("GOOSE");
        var other=create("CAT");
        var start=inventory.read(u);
        var buy=new Command("req","redeem","scarf",35);
        inventory.execute(u,buy);
        var repeat=inventory.execute(u,buy);
        assertEquals(start.available()-35,repeat.available());
        assertEquals(repeat.available(),shop.lockWallet(u).available());
        assertEquals(1,item(repeat,"scarf").stored());
        assertTrue(item(repeat,"scarf").fresh());
        assertFalse(item(act(u,"seen","scarf"),"scarf").fresh());
        assertEquals(0,item(inventory.read(other),"scarf").stored());
        act(u,"wear","scarf");
        inventory.execute(u,new Command("hat","redeem","hat",28));
        act(u,"wear","hat");
        inventory.execute(u,new Command("bow","redeem","bow",18));
        var worn=act(u,"wear","bow");
        assertEquals("bow",worn.equipped().get("neck"));
        assertEquals("hat",worn.equipped().get("head"));
        assertNull(act(u,"remove","bow").equipped().get("neck"));
        assertThrows(IllegalArgumentException.class,()->act(other,"wear","scarf"));
        assertThrows(IllegalArgumentException.class,()->inventory.execute(u,new Command("req2","redeem","hat",28)));
        assertThrows(IllegalArgumentException.class,()->inventory.execute(u,new Command("req3","redeem","meal",1)));
        shop.changeWallet(u,-worn.available(),0);
        assertThrows(IllegalArgumentException.class,()->inventory.execute(u,new Command("req4","redeem","meal",10)));
        assertEquals(0,item(inventory.read(u),"meal").stored());
    }

    @Test void dailyBeforePermanentAndReplaySafe() {
        for (var species:new String[]{"GOOSE","CAT","RABBIT"}) {
            var u=create(species);
            var before=inventory.execute(u,new Command("buy","redeem","berries",3));
            for(int i=0;i<3;i++) act(u,"feed","berries");
            var daily=item(inventory.read(u),"berries");
            assertEquals(0,daily.daily());
            assertEquals(1,daily.stored());
            var last=new Command("last","feed","berries",null);
            inventory.execute(u,last);
            var after=inventory.execute(u,last);
            assertEquals(0,item(after,"berries").stored());
            assertEquals(before.fullness()+16,after.fullness(),1);
            if ("GOOSE".equals(species)) assertEquals(after.fullness(),health.update(u,null).fullness());
            assertThrows(IllegalArgumentException.class,()->act(u,"feed","berries"));
        }
    }

    @Test void purchasedMealUpdatesGooseWithoutConsumingDailySnacks() {
        var user = create("GOOSE");
        var before = inventory.execute(user, new Command("buy", "redeem", "meal", 10));
        var after = act(user, "feed", "meal");
        assertEquals(0, item(after, "meal").stored());
        assertEquals(before.fullness() + 12, after.fullness(), 1);
        assertEquals(after.fullness(), health.update(user, null).fullness());
        assertEquals(item(before, "oats").daily(), item(after, "oats").daily());
    }

    @Autowired CircleService circles;

    @Test
    @EnabledIfEnvironmentVariable(named="HB_CIRCLE_DB_TEST", matches="true")
    void partnerSeesOnlyEquippedItems() {
        var owner = create("GOOSE");
        var viewer = create("CAT");
        circles.create(owner, new CircleService.Settings("散步队", "兴趣", "一起走走", "days", 7, true));
        circles.join(viewer, circles.state(owner).current().invite());
        inventory.execute(owner, new Command("buy", "redeem", "hat", 28));
        assertTrue(circles.state(viewer).current().members().getFirst().outfit().isEmpty());
        act(owner, "wear", "hat");
        assertEquals(java.util.Map.of("head", "hat"), circles.state(viewer).current().members().getFirst().outfit());
        act(owner, "remove", "hat");
        assertTrue(circles.state(viewer).current().members().getFirst().outfit().isEmpty());
    }

    @Test void paidFoodAndFullnessLimit() {
        var u=create("CAT");
        for(int i=0;i<4;i++) inventory.execute(u,new Command("meal"+i,"redeem","meal",10));
        for(int i=0;i<3;i++) act(u,"feed","meal");
        assertEquals(96,inventory.read(u).fullness());
        assertThrows(IllegalArgumentException.class,()->act(u,"feed","meal"));
        assertEquals(1,item(inventory.read(u),"meal").stored());
    }
}
