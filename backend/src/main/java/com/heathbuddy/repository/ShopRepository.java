package com.heathbuddy.repository;

import com.heathbuddy.model.ShopModels.Order;
import com.heathbuddy.model.ShopModels.OrderStatus;
import com.heathbuddy.model.ShopModels.Product;
import com.heathbuddy.model.ShopModels.Quote;
import com.heathbuddy.model.ShopModels.QuoteItem;
import com.heathbuddy.model.ShopModels.Wallet;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class ShopRepository {
    private static final RowMapper<CatalogProduct> PRODUCT = (rs, row) -> new CatalogProduct(
            new Product(rs.getString("id"), rs.getString("code"), rs.getString("name"),
                    rs.getString("description"), rs.getInt("price_cents"),
                    rs.getInt("stock") - rs.getInt("reserved_stock"), rs.getBoolean("coin_deductible")),
            "ACTIVE".equals(rs.getString("status")));

    private static final RowMapper<OrderHeader> ORDER = (rs, row) -> new OrderHeader(
            rs.getString("id"), rs.getString("order_no"), OrderStatus.valueOf(rs.getString("status")),
            rs.getLong("subtotal_cents"), rs.getLong("discount_cents"), rs.getLong("total_cents"),
            rs.getInt("coins_used"), rs.getString("delivery_label"), rs.getBoolean("use_coins"),
            rs.getString("quote_key"), rs.getObject("created_at", LocalDateTime.class),
            rs.getObject("expires_at", LocalDateTime.class), rs.getObject("paid_at", LocalDateTime.class),
            rs.getObject("shipped_at", LocalDateTime.class), rs.getObject("completed_at", LocalDateTime.class),
            rs.getObject("canceled_at", LocalDateTime.class));

    private final JdbcTemplate jdbc;

    public ShopRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public LocalDateTime now() {
        return jdbc.queryForObject("SELECT UTC_TIMESTAMP(3)", (rs, row) -> rs.getObject(1, LocalDateTime.class));
    }

    /** 钱包行同时串行化同一账号的购物车、订单和钱包操作。 */
    public Wallet lockWallet(String userId) {
        jdbc.update("INSERT INTO coin_accounts (user_id) VALUES (?) ON DUPLICATE KEY UPDATE user_id = user_id", userId);
        return jdbc.queryForObject("SELECT available, frozen FROM coin_accounts WHERE user_id = ? FOR UPDATE",
                (rs, row) -> new Wallet(rs.getInt("available"), rs.getInt("frozen")), userId);
    }

    public void changeWallet(String userId, int availableChange, int frozenChange) {
        jdbc.update("UPDATE coin_accounts SET available = available + ?, frozen = frozen + ? WHERE user_id = ?",
                availableChange, frozenChange, userId);
    }

    public List<Product> products() {
        return jdbc.query("SELECT * FROM products WHERE status = 'ACTIVE' ORDER BY id", PRODUCT)
                .stream().map(CatalogProduct::product).toList();
    }

    public Optional<CatalogProduct> product(String productId) {
        return jdbc.query("SELECT * FROM products WHERE id = ?", PRODUCT, productId).stream().findFirst();
    }

    public List<CartLine> cart(String userId) {
        return jdbc.query("""
                SELECT p.*, c.quantity FROM cart_items c JOIN products p ON p.id = c.product_id
                WHERE c.user_id = ? ORDER BY c.product_id
                """, (rs, row) -> new CartLine(PRODUCT.mapRow(rs, row), rs.getInt("quantity")), userId);
    }

    public List<CartLine> lockCartProducts(String userId) {
        // 按商品主键顺序加锁，与支付、取消和超时释放库存的顺序一致。
        return cart(userId).stream().map(line -> {
            var product = jdbc.queryForObject("SELECT * FROM products WHERE id = ? FOR UPDATE",
                    PRODUCT, line.catalog().product().id());
            return new CartLine(product, line.quantity());
        }).toList();
    }

    public void setQuantity(String userId, String productId, int quantity) {
        if (quantity == 0) {
            jdbc.update("DELETE FROM cart_items WHERE user_id = ? AND product_id = ?", userId, productId);
            return;
        }
        jdbc.update("""
                INSERT INTO cart_items (user_id, product_id, quantity) VALUES (?, ?, ?)
                ON DUPLICATE KEY UPDATE quantity = ?
                """, userId, productId, quantity, quantity);
    }

    public void clearCart(String userId) {
        jdbc.update("DELETE FROM cart_items WHERE user_id = ?", userId);
    }

    public void changeStock(String productId, int stockChange, int reservedChange) {
        jdbc.update("UPDATE products SET stock = stock + ?, reserved_stock = reserved_stock + ? WHERE id = ?",
                stockChange, reservedChange, productId);
    }

    public Optional<OrderHeader> order(String userId, String orderNo) {
        return jdbc.query("SELECT * FROM orders WHERE user_id = ? AND order_no = ?", ORDER, userId, orderNo)
                .stream().findFirst();
    }

    public Optional<OrderHeader> orderForRequest(String userId, String requestKey) {
        return jdbc.query("SELECT * FROM orders WHERE user_id = ? AND request_key = ?", ORDER, userId, requestKey)
                .stream().findFirst();
    }

    public List<OrderHeader> orders(String userId) {
        return jdbc.query("SELECT * FROM orders WHERE user_id = ? ORDER BY id DESC", ORDER, userId);
    }

    public List<QuoteItem> items(String orderId) {
        return jdbc.query("SELECT * FROM order_items WHERE order_id = ? ORDER BY product_id",
                (rs, row) -> readItem(rs), orderId);
    }

    public Map<String, List<QuoteItem>> itemsForUser(String userId) {
        return jdbc.query("""
                SELECT oi.* FROM order_items oi JOIN orders o ON o.id = oi.order_id
                WHERE o.user_id = ? ORDER BY oi.order_id, oi.product_id
                """, rs -> {
            Map<String, List<QuoteItem>> items = new HashMap<>();
            while (rs.next()) {
                items.computeIfAbsent(rs.getString("order_id"), ignored -> new ArrayList<>()).add(readItem(rs));
            }
            return items;
        }, userId);
    }

    private static QuoteItem readItem(ResultSet rs) throws SQLException {
        return new QuoteItem(rs.getString("product_id"), rs.getString("product_name"),
                rs.getInt("unit_price_cents"), rs.getInt("quantity"));
    }

    public OrderHeader insertOrder(String userId, String orderNo, String requestKey, boolean useCoins, Quote quote,
                                   LocalDateTime createdAt, LocalDateTime expiresAt) {
        jdbc.update("""
                INSERT INTO orders (order_no, user_id, request_key, quote_key, use_coins, status,
                    subtotal_cents, discount_cents, total_cents, coins_used, delivery_label, created_at, expires_at)
                VALUES (?, ?, ?, ?, ?, 'PENDING_PAYMENT', ?, ?, ?, ?, ?, ?, ?)
                """, orderNo, userId, requestKey, quote.quoteKey(), useCoins, quote.subtotalCents(),
                quote.discountCents(), quote.totalCents(), quote.coinsUsed(), quote.deliveryLabel(), createdAt, expiresAt);
        var order = order(userId, orderNo).orElseThrow();
        jdbc.batchUpdate("""
                INSERT INTO order_items (order_id, product_id, product_name, unit_price_cents, quantity)
                VALUES (?, ?, ?, ?, ?)
                """, quote.items().stream().map(item -> new Object[]{order.id(), item.productId(), item.productName(),
                item.unitPriceCents(), item.quantity()}).toList());
        return order;
    }

    public void updateStatus(String userId, String orderId, OrderStatus status, LocalDateTime now) {
        String timestampColumn = switch (status) {
            case PENDING_SHIPMENT -> "paid_at";
            case SHIPPED -> "shipped_at";
            case COMPLETED -> "completed_at";
            case CANCELED -> "canceled_at";
            case PENDING_PAYMENT -> throw new IllegalArgumentException("订单状态无法退回待支付");
        };
        jdbc.update("UPDATE orders SET status = ?, " + timestampColumn + " = ? WHERE user_id = ? AND id = ?",
                status.name(), now, userId, orderId);
    }

    public boolean hasExpiredOrders(String userId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM orders WHERE user_id = ?
                    AND status = 'PENDING_PAYMENT' AND expires_at <= UTC_TIMESTAMP(3))
                """, Boolean.class, userId));
    }

    public List<String> expiredOwners() {
        return jdbc.query("""
                SELECT DISTINCT user_id FROM orders WHERE status = 'PENDING_PAYMENT' AND expires_at <= UTC_TIMESTAMP(3)
                ORDER BY user_id LIMIT 100
                """, (rs, row) -> rs.getString("user_id"));
    }

    public List<StockHold> expiredStock(String userId, LocalDateTime now) {
        return jdbc.query("""
                SELECT oi.product_id, SUM(oi.quantity) AS quantity FROM order_items oi JOIN orders o ON o.id = oi.order_id
                WHERE o.user_id = ? AND o.status = 'PENDING_PAYMENT' AND o.expires_at <= ?
                GROUP BY oi.product_id ORDER BY oi.product_id
                """, (rs, row) -> new StockHold(rs.getString("product_id"), rs.getInt("quantity")), userId, now);
    }

    public int expiredCoins(String userId, LocalDateTime now) {
        return jdbc.queryForObject("""
                SELECT COALESCE(SUM(coins_used), 0) FROM orders
                WHERE user_id = ? AND status = 'PENDING_PAYMENT' AND expires_at <= ?
                """, Integer.class, userId, now);
    }

    public void cancelExpired(String userId, LocalDateTime now) {
        jdbc.update("""
                UPDATE orders SET status = 'CANCELED', canceled_at = ?
                WHERE user_id = ? AND status = 'PENDING_PAYMENT' AND expires_at <= ?
                """, now, userId, now);
    }

    public record CatalogProduct(Product product, boolean active) {
    }

    public record CartLine(CatalogProduct catalog, int quantity) {
    }

    public record StockHold(String productId, int quantity) {
    }

    public record OrderHeader(String id, String orderNo, OrderStatus status, long subtotalCents, long discountCents,
                              long totalCents, int coinsUsed, String deliveryLabel, boolean useCoins, String quoteKey,
                              LocalDateTime createdAt, LocalDateTime expiresAt, LocalDateTime paidAt,
                              LocalDateTime shippedAt, LocalDateTime completedAt, LocalDateTime canceledAt) {
        public Order view(List<QuoteItem> items) {
            return new Order(orderNo, status, items, subtotalCents, discountCents, totalCents, coinsUsed, deliveryLabel,
                    iso(createdAt), iso(expiresAt), iso(paidAt), iso(shippedAt), iso(completedAt), iso(canceledAt));
        }

        private static String iso(LocalDateTime time) {
            return time == null ? null : time.toInstant(ZoneOffset.UTC).toString();
        }
    }
}
