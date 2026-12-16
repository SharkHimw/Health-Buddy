package com.heathbuddy.model;

import java.util.List;

/** 商城接口使用整数分和整数健康币。 */
public final class ShopModels {
    private ShopModels() {
    }

    public record Product(String id, String code, String name, String description,
                          int priceCents, int stock, boolean coinDeductible) {
    }

    public record CartItem(Product product, int quantity) {
    }

    public record Wallet(int available, int frozen) {
    }

    public record ShopState(List<Product> products, List<CartItem> cart, Wallet wallet) {
    }

    public record QuoteItem(String productId, String productName, int unitPriceCents, int quantity) {
    }

    public record Quote(List<QuoteItem> items, long subtotalCents, long discountCents, long totalCents,
                        int coinsUsed, String deliveryLabel, String quoteKey) {
    }

    public enum OrderStatus {
        PENDING_PAYMENT, PENDING_SHIPMENT, SHIPPED, COMPLETED, CANCELED
    }

    public record Order(String orderNo, OrderStatus status, List<QuoteItem> items, long subtotalCents,
                        long discountCents, long totalCents, int coinsUsed, String deliveryLabel,
                        String createdAt, String expiresAt, String paidAt, String shippedAt,
                        String completedAt, String canceledAt) {
    }
}
