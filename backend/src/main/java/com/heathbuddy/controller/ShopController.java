package com.heathbuddy.controller;

import com.heathbuddy.common.Result;
import com.heathbuddy.model.ShopModels.Order;
import com.heathbuddy.model.ShopModels.Quote;
import com.heathbuddy.model.ShopModels.ShopState;
import com.heathbuddy.service.ShopService;
import com.heathbuddy.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

/** 当前登录账号的实物商城、购物车及演示订单。 */
@RestController
@RequestMapping("/api/shop")
public class ShopController {
    private final ShopService shop;
    private final UserService users;

    public ShopController(ShopService shop, UserService users) {
        this.shop = shop;
        this.users = users;
    }

    @GetMapping
    public Result<ShopState> state(Authentication authentication) {
        return Result.ok(shop.state(users.requireUserId(authentication)));
    }

    @PutMapping("/cart/{productId}")
    public Result<ShopState> setQuantity(@PathVariable String productId, @RequestBody QuantityRequest request,
                                         Authentication authentication) {
        return Result.ok(shop.setQuantity(users.requireUserId(authentication), productId, request.quantity()));
    }

    @GetMapping("/quote")
    public Result<Quote> quote(@RequestParam(defaultValue = "false") boolean useCoins,
                               Authentication authentication) {
        return Result.ok(shop.quote(users.requireUserId(authentication), useCoins));
    }

    @PostMapping("/orders")
    public Result<Order> checkout(@RequestBody CheckoutRequest request, Authentication authentication) {
        return Result.ok(shop.checkout(users.requireUserId(authentication), request.requestKey(),
                request.useCoins(), request.quoteKey()));
    }

    @GetMapping("/orders")
    public Result<List<Order>> orders(Authentication authentication) {
        return Result.ok(shop.orders(users.requireUserId(authentication)));
    }

    @PostMapping("/orders/{orderNo}/transition")
    public Result<Order> transition(@PathVariable String orderNo, @RequestBody TransitionRequest request,
                                    Authentication authentication) {
        return Result.ok(shop.transition(users.requireUserId(authentication), orderNo, request.action()));
    }

    public record QuantityRequest(BigDecimal quantity) {
    }

    public record CheckoutRequest(String requestKey, Boolean useCoins, String quoteKey) {
    }

    public record TransitionRequest(String action) {
    }
}
