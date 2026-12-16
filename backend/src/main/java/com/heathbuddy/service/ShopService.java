package com.heathbuddy.service;

import com.heathbuddy.common.ApiException;
import com.heathbuddy.model.ShopModels.CartItem;
import com.heathbuddy.model.ShopModels.Order;
import com.heathbuddy.model.ShopModels.OrderStatus;
import com.heathbuddy.model.ShopModels.Quote;
import com.heathbuddy.model.ShopModels.QuoteItem;
import com.heathbuddy.model.ShopModels.ShopState;
import com.heathbuddy.model.ShopModels.Wallet;
import com.heathbuddy.repository.ShopRepository;
import com.heathbuddy.repository.ShopRepository.CartLine;
import com.heathbuddy.repository.ShopRepository.OrderHeader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import static com.heathbuddy.model.ShopModels.OrderStatus.*;

@Service
public class ShopService {
    private static final Logger LOGGER = LoggerFactory.getLogger(ShopService.class);
    private static final int MAX_QUANTITY = 99;
    private static final int PAYMENT_WINDOW_MINUTES = 30;
    private static final String DELIVERY_LABEL = "校园运动中心 · 演示自提点";

    private final ShopRepository repository;
    private final ObjectMapper json;
    private final TransactionTemplate transactions;
    private final int maxDiscountCents;
    private final int discountPercent;

    public ShopService(ShopRepository repository, ObjectMapper json, PlatformTransactionManager transactionManager,
                       @Value("${app.shop.max-discount-cents:500}") int maxDiscountCents,
                       @Value("${app.shop.discount-percent:10}") int discountPercent) {
        if (maxDiscountCents < 0 || discountPercent < 0 || discountPercent > 100) {
            throw new IllegalArgumentException("商城抵扣金额和比例配置不正确");
        }
        this.repository = repository;
        this.json = json;
        this.maxDiscountCents = maxDiscountCents;
        this.discountPercent = discountPercent;
        this.transactions = new TransactionTemplate(transactionManager);
        this.transactions.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    public ShopState state(String userId) {
        return withWallet(userId, wallet -> readState(userId, wallet));
    }

    private ShopState readState(String userId, Wallet wallet) {
        var cart = repository.cart(userId).stream()
                .map(line -> new CartItem(line.catalog().product(), line.quantity())).toList();
        return new ShopState(repository.products(), cart, wallet);
    }

    public ShopState setQuantity(String userId, String productId, BigDecimal quantity) {
        if (!productId.matches("[1-9][0-9]{0,19}")) {
            throw new IllegalArgumentException("商品编号不正确");
        }
        int units = quantity(quantity);
        return withWallet(userId, wallet -> {
            if (units > 0) {
                var product = repository.product(productId).filter(ShopRepository.CatalogProduct::active)
                        .orElseThrow(() -> conflict("商品已下架，请移除后继续"));
                if (product.product().stock() < units) {
                    throw conflict("库存不足，请调整商品数量");
                }
            }
            repository.setQuantity(userId, productId, units);
            return readState(userId, wallet);
        });
    }

    public Quote quote(String userId, boolean useCoins) {
        return withWallet(userId, wallet -> price(repository.cart(userId), wallet, useCoins));
    }

    public Order checkout(String userId, String requestKey, Boolean useCoins, String quoteKey) {
        if (requestKey == null || !requestKey.matches("[A-Za-z0-9._:-]{1,100}")) {
            throw new IllegalArgumentException("结算请求编号不正确");
        }
        if (useCoins == null || quoteKey == null || !quoteKey.matches("[a-f0-9]{64}")) {
            throw new IllegalArgumentException("请先确认结算金额和健康币选项");
        }
        return withWallet(userId, wallet -> {
            var previous = repository.orderForRequest(userId, requestKey);
            if (previous.isPresent()) {
                var order = previous.get();
                if (order.useCoins() != useCoins || !order.quoteKey().equals(quoteKey)) {
                    throw conflict("结算请求已使用，请重新确认结算金额");
                }
                return order.view(repository.items(order.id()));
            }

            var quote = price(repository.lockCartProducts(userId), wallet, useCoins);
            if (!quote.quoteKey().equals(quoteKey)) {
                throw conflict("购物车或抵扣金额已变化，请重新确认结算金额");
            }

            var now = repository.now();
            var order = repository.insertOrder(userId, UUID.randomUUID().toString(), requestKey, useCoins, quote,
                    now, now.plusMinutes(PAYMENT_WINDOW_MINUTES));
            for (var item : quote.items()) {
                repository.changeStock(item.productId(), 0, item.quantity());
            }
            changeCoins(userId, -quote.coinsUsed(), quote.coinsUsed());
            repository.clearCart(userId);
            return order.view(quote.items());
        });
    }

    public List<Order> orders(String userId) {
        return withWallet(userId, wallet -> {
            var orders = repository.orders(userId);
            if (orders.isEmpty()) {
                return List.of();
            }
            var items = repository.itemsForUser(userId);
            return orders.stream().map(order -> order.view(items.get(order.id()))).toList();
        });
    }

    public Order transition(String userId, String orderNo, String action) {
        var transition = Transition.parse(action);
        var result = withWallet(userId, wallet -> {
            var order = requireOrder(userId, orderNo);
            var items = repository.items(order.id());
            if (transition.applied.contains(order.status())) {
                return order.view(items);
            }
            if (order.status() != transition.from) {
                throw conflict("当前订单状态无法执行该操作");
            }

            var now = repository.now();
            if (order.status() == PENDING_PAYMENT && !order.expiresAt().isAfter(now)) {
                // 请求可能在等待钱包锁时跨过支付截止时间。
                releaseOrder(userId, order, items, now);
                return requireOrder(userId, orderNo).view(items);
            }
            if (transition == Transition.PAY) {
                for (var item : items) {
                    repository.changeStock(item.productId(), -item.quantity(), -item.quantity());
                }
                changeCoins(userId, 0, -order.coinsUsed());
            }
            if (transition == Transition.CANCEL) {
                releaseOrder(userId, order, items, now);
            } else {
                repository.updateStatus(userId, order.id(), transition.to, now);
            }
            return requireOrder(userId, orderNo).view(items);
        });
        if (result.status() == CANCELED && transition != Transition.CANCEL) {
            throw conflict("订单已超过支付时限，库存和健康币已解除冻结");
        }
        return result;
    }

    private OrderHeader requireOrder(String userId, String orderNo) {
        return repository.order(userId, orderNo)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "订单不存在"));
    }

    private void releaseOrder(String userId, OrderHeader order, List<QuoteItem> items, LocalDateTime now) {
        for (var item : items) {
            repository.changeStock(item.productId(), 0, -item.quantity());
        }
        changeCoins(userId, order.coinsUsed(), -order.coinsUsed());
        repository.updateStatus(userId, order.id(), CANCELED, now);
    }

    private Quote price(List<CartLine> cart, Wallet wallet, boolean useCoins) {
        if (cart.isEmpty()) {
            throw conflict("购物车为空，请先选购商品");
        }
        var items = new ArrayList<QuoteItem>(cart.size());
        var catalogDetails = new ArrayList<List<?>>(cart.size());
        long subtotal = 0;
        long eligibleSubtotal = 0;
        for (var line : cart) {
            var product = line.catalog().product();
            if (!line.catalog().active()) {
                throw conflict("购物车内有商品已下架，请移除后继续");
            }
            if (line.quantity() > product.stock()) {
                throw conflict("库存不足，请调整商品数量");
            }
            items.add(new QuoteItem(product.id(), product.name(), product.priceCents(), line.quantity()));
            catalogDetails.add(List.of(product.code(), product.description(), product.coinDeductible()));
            long lineTotal = (long) product.priceCents() * line.quantity();
            subtotal += lineTotal;
            if (product.coinDeductible()) {
                eligibleSubtotal += lineTotal;
            }
        }
        // 100 健康币抵 1 元，1 健康币恰好抵 1 分。
        long discountLimit = Math.min(maxDiscountCents, eligibleSubtotal * discountPercent / 100);
        int coins = useCoins ? (int) Math.min(wallet.available(), discountLimit) : 0;
        long total = subtotal - coins;
        String quoteKey = sha256(json.writeValueAsBytes(List.of(useCoins, DELIVERY_LABEL, items, catalogDetails,
                subtotal, coins, total)));
        return new Quote(List.copyOf(items), subtotal, coins, total, coins, DELIVERY_LABEL, quoteKey);
    }

    private static String sha256(byte[] input) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by the Java platform", e);
        }
    }

    private <T> T withWallet(String userId, Function<Wallet, T> action) {
        // 超时释放单独提交，后续请求校验失败时也不会恢复冻结状态。
        if (repository.hasExpiredOrders(userId)) {
            expireForOwner(userId);
        }
        return transactions.execute(status -> action.apply(repository.lockWallet(userId)));
    }

    private void expireForOwner(String userId) {
        transactions.executeWithoutResult(status -> {
            repository.lockWallet(userId);
            var now = repository.now();
            for (var hold : repository.expiredStock(userId, now)) {
                repository.changeStock(hold.productId(), 0, -hold.quantity());
            }
            int coins = repository.expiredCoins(userId, now);
            changeCoins(userId, coins, -coins);
            repository.cancelExpired(userId, now);
        });
    }

    @Scheduled(initialDelay = 60_000, fixedDelay = 60_000)
    public void releaseExpiredOrders() {
        List<String> userIds;
        try {
            userIds = repository.expiredOwners();
        } catch (DataAccessException exception) {
            LOGGER.debug("无法查询过期演示订单", exception);
            return;
        }
        for (String userId : userIds) {
            try {
                expireForOwner(userId);
            } catch (DataAccessException exception) {
                LOGGER.warn("账号 {} 的过期演示订单解除冻结失败", userId, exception);
            }
        }
    }

    private void changeCoins(String userId, int availableChange, int frozenChange) {
        if (availableChange != 0 || frozenChange != 0) {
            repository.changeWallet(userId, availableChange, frozenChange);
        }
    }

    private static int quantity(BigDecimal quantity) {
        if (quantity != null && quantity.signum() >= 0 && quantity.compareTo(BigDecimal.valueOf(MAX_QUANTITY)) <= 0) {
            try {
                return quantity.intValueExact();
            } catch (ArithmeticException ignored) {
                // 小数位含有非零数字。
            }
        }
        throw new IllegalArgumentException("商品数量必须是 0 至 99 的整数");
    }

    private static ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, message);
    }

    private enum Transition {
        PAY(PENDING_PAYMENT, PENDING_SHIPMENT, Set.of(PENDING_SHIPMENT, SHIPPED, COMPLETED)),
        SHIP(PENDING_SHIPMENT, SHIPPED, Set.of(SHIPPED, COMPLETED)),
        RECEIVE(SHIPPED, COMPLETED, Set.of(COMPLETED)),
        CANCEL(PENDING_PAYMENT, CANCELED, Set.of(CANCELED));

        private final OrderStatus from;
        private final OrderStatus to;
        private final Set<OrderStatus> applied;

        Transition(OrderStatus from, OrderStatus to, Set<OrderStatus> applied) {
            this.from = from;
            this.to = to;
            this.applied = applied;
        }

        private static Transition parse(String action) {
            return switch (action) {
                case "pay" -> PAY;
                case "ship" -> SHIP;
                case "receive" -> RECEIVE;
                case "cancel" -> CANCEL;
                case null, default -> throw new IllegalArgumentException("订单操作不正确");
            };
        }
    }
}
