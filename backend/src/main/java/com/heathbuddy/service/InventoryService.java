package com.heathbuddy.service;

import com.heathbuddy.model.PetGrowth;
import com.heathbuddy.model.PetHealth;
import com.heathbuddy.model.PetProfile;
import com.heathbuddy.repository.PetRepository;
import com.heathbuddy.repository.ShopRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

@Service
@Transactional
public class InventoryService {
    private final JdbcTemplate db;
    private final ShopRepository shop;
    private final PetRepository pets;
    private final PetHealthService health;

    public InventoryService(JdbcTemplate db, ShopRepository shop, PetRepository pets, PetHealthService health) {
        this.db = db;
        this.shop = shop;
        this.pets = pets;
        this.health = health;
    }

    public record Command(String key, String action, String item, Integer price) {}
    public record Item(String code, String name, String category, String slot, int price, int gain,
                       int stored, int daily, boolean fresh) {}
    public record Bag(List<Item> items, Map<String,String> equipped, int fullness, int available) {}

    private static void require(boolean valid, String message) {
        if (!valid) throw new IllegalArgumentException(message);
    }

    public Bag read(String user) {
        return execute(user,null);
    }

    // 与实物订单共用钱包行锁，库存、宠物状态、健康币和操作流水在同一事务中提交。
    public Bag execute(String user, Command cmd) {
        int balance = shop.lockWallet(user).available();
        require(!db.queryForList("SELECT id FROM user_pets WHERE active_owner_id=? FOR UPDATE",user).isEmpty(),"请先领养宠物");
        PetProfile pet = pets.current(user).orElseThrow();
        LocalDate day = LocalDate.now(PetGrowth.ZONE);
        Bag before = snapshot(user,pet,day,balance);
        if (cmd == null) return before;

        require(cmd.key()!=null && cmd.key().matches("[a-zA-Z0-9_-]{1,64}") && cmd.action()!=null,"无效的操作编号");
        var item = before.items().stream().filter(i->i.code().equals(cmd.item())).findFirst()
                .orElseThrow(()->new IllegalArgumentException("找不到这件物品"));
        if ("seen".equals(cmd.action())) {
            db.update("UPDATE user_inventory SET is_new=0 WHERE user_id=? AND item=?",user,item.code());
            return snapshot(user,pet,day,balance);
        }
        var existing = db.queryForList("""
                SELECT action,item,pet_id FROM inventory_transactions WHERE user_id=? AND request_key=?
                """,user,cmd.key());
        if (!existing.isEmpty()) {
            var row = existing.getFirst();
            require(cmd.action().equals(row.get("action")) && cmd.item().equals(row.get("item"))
                    && pet.id().equals(row.get("pet_id").toString()),"请重新发起操作");
            return before;
        }
        int cost=0, amount=0, gain=0;
        switch (cmd.action()) {
            case "redeem" -> {
                require(Objects.equals(cmd.price(),item.price()),"价格已变，请刷新集市");
                require(item.slot()==null || item.stored()==0,"这件物品已经拥有");
                require(balance>=item.price(),"健康币不足");
                cost=item.price();
                amount=1;
                shop.changeWallet(user,-cost,0);
                db.update("""
                        INSERT INTO user_inventory(user_id,item,quantity) VALUES(?,?,1)
                        ON DUPLICATE KEY UPDATE quantity=quantity+1,is_new=1
                        """,user,item.code());
            }
            case "wear", "remove" -> {
                require(item.slot()!=null && item.stored()>0,"请先兑换这件物品");
                if ("wear".equals(cmd.action())) {
                    db.update("""
                            INSERT INTO pet_equipment(pet_id,slot_key,item) VALUES(?,?,?)
                            ON DUPLICATE KEY UPDATE item=?
                            """,pet.id(),item.slot(),item.code(),item.code());
                } else {
                    require(db.update("DELETE FROM pet_equipment WHERE pet_id=? AND slot_key=? AND item=?",
                            pet.id(),item.slot(),item.code())==1,"当前没有穿戴这件物品");
                }
            }
            case "feed" -> {
                require("food".equals(item.category()),"请选择宠物食物");
                require(before.fullness()<90,"已经吃撑啦，等一会儿再吃吧");
                gain=item.gain();
                var goose = pet.species().equals("GOOSE");
                if (item.daily()>0) {
                    if (goose) health.update(user,new PetHealthService.Action("feed",item.code(),"bag_"+cmd.key(),null,null));
                } else {
                    require(db.update("""
                            UPDATE user_inventory SET quantity=quantity-1
                            WHERE user_id=? AND item=? AND quantity>0
                            """,user,item.code())==1,"食物已经用完，请先去集市兑换");
                    amount=-1;
                    if (goose) health.feedFromStock(user,gain);
                }
            }
            default -> throw new IllegalArgumentException("暂不支持此操作");
        }
        if (cost==0) db.update("UPDATE user_inventory SET is_new=0 WHERE user_id=? AND item=?",user,item.code());
        db.update("""
                INSERT INTO inventory_transactions(user_id,request_key,pet_id,item,action,care_day,coins_spent,amount,gain)
                VALUES(?,?,?,?,?,?,?,?,?)
                """,user,cmd.key(),pet.id(),item.code(),cmd.action(),day,cost,amount,gain);
        return snapshot(user,pet,day,balance-cost);
    }

    private Bag snapshot(String user, PetProfile pet, LocalDate day, int balance) {
        var daily = new HashMap<>(PetHealth.STOCK);
        int fullness;
        if (pet.species().equals("GOOSE")) {
            var report=health.update(user,null);
            daily.putAll(report.stock());
            fullness=report.fullness();
        } else {
            // 猫兔没有小鹅的健康日记，沿用当日加餐与正餐分享规则。旧账号初始饱食度为 100。
            var start=day.atStartOfDay().minusHours(8);
            int meals=db.queryForObject("""
                    SELECT COUNT(*) FROM diet_records WHERE user_id=? AND shared_with_pet=1 AND deleted_at IS NULL
                    AND eaten_at>=? AND eaten_at<?
                    """,Integer.class,user,start,start.plusDays(1));
            fullness=(pet.fullness()==100 ? 60 : pet.fullness())+8*meals;
            var snacks=db.queryForList("""
                    SELECT item,amount,gain FROM inventory_transactions
                    WHERE pet_id=? AND care_day=? AND action='feed'
                    """,pet.id(),day);
            for (var row:snacks) {
                fullness+=((Number)row.get("gain")).intValue();
                if (((Number)row.get("amount")).intValue()==0) daily.merge(row.get("item").toString(),-1,Integer::sum);
            }
        }
        var equipped = new HashMap<String,String>();
        db.query("SELECT slot_key,item FROM pet_equipment WHERE pet_id=?",rs->{
            equipped.put(rs.getString(1),rs.getString(2));
        },pet.id());
        var items=db.query("""
                SELECT d.*,i.quantity,i.is_new FROM item_definitions d
                LEFT JOIN user_inventory i ON i.item=d.code AND i.user_id=? ORDER BY d.sort_order
                """,(rs,n)->new Item(rs.getString("code"),rs.getString("name"),rs.getString("category"),
                rs.getString("slot_key"),rs.getInt("price"),rs.getInt("gain"),rs.getInt("quantity"),
                Math.max(0,daily.getOrDefault(rs.getString("code"),0)),rs.getBoolean("is_new")),user);
        return new Bag(items,equipped,Math.min(100,fullness),balance);
    }
}
